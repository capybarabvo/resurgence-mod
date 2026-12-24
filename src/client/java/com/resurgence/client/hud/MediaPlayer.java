package com.resurgence.client.hud;

import com.resurgence.ResurgenceClient;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * What is playing on the PC (Spotify, browser, anything that shows up in the system media overlay).
 * Everything slow happens on one daemon thread; the render thread only reads one volatile reference.
 * The thread only exists while the Media Player module is enabled. Everything that belongs to one run of it
 * is in its Session, so switching the module off and on again quickly never mixes two of them up.
 *
 *  - Windows: one hidden PowerShell process that talks to the system media session API and prints one line
 *    per second. Commands (play/pause, next, previous) go to it through a small temp file.
 *  - Linux: `playerctl` (MPRIS) polled once per second.
 *  - macOS and others: not supported, the module simply shows nothing.
 */
public final class MediaPlayer {
    private MediaPlayer() {}

    /** What the player says it accepts (bits of Track.controls). */
    public static final int CAN_TOGGLE = 1, CAN_NEXT = 2, CAN_PREVIOUS = 4, CAN_SEEK = 8, CAN_ALL = 15;

    public record Track(String title, String artist, boolean playing, double pos, double len, long stamp,
                        int controls) {
        public boolean can(int control) {
            return (controls & control) != 0;
        }

        /** Seeking needs a player that allows it and a known length (not a live stream). */
        public boolean seekable() {
            return can(CAN_SEEK) && len > 0.5;
        }

        /** Current position in seconds, moved forward since the last report while playing. */
        public double position() {
            double p = playing ? pos + (System.currentTimeMillis() - stamp) / 1000.0 : pos;
            return Math.max(0.0, len > 0.5 ? Math.min(len, p) : p);
        }
    }

    private static final char SEP = '\u001f';
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");
    private static final boolean LINUX = System.getProperty("os.name", "").toLowerCase().contains("linux");

    private static volatile Track track;
    /** The running reader, or null while the module is off. */
    private static volatile Session session;

    private static final class Session {
        volatile boolean running = true;
        volatile Process proc;
        volatile Path cmdFile;
        Thread thread;

        /** Ignored once the session was stopped, so an old reader can't bring a song back. */
        void publish(Track t) {
            synchronized (MediaPlayer.class) {
                if (running) {
                    track = t;
                }
            }
        }
    }

    // ------------------------------------------------------------------ used by the HUD

    /** Called every tick: only does something when the state changes. */
    public static synchronized void setActive(boolean on) {
        Session s = session;
        if (on == (s != null)) {
            return;
        }
        if (on) {
            Session fresh = new Session();
            session = fresh;
            fresh.thread = new Thread(() -> run(fresh), "resurgence-media");
            fresh.thread.setDaemon(true);
            fresh.thread.start();
        } else {
            session = null;
            s.running = false;
            track = null;
            Process p = s.proc;
            if (p != null) {
                p.destroy();
            }
            s.thread.interrupt();
        }
    }

    public static Track current() {
        return track;
    }

    /** 0..1, or -1 when the player gives no length (live streams, some browsers). */
    public static float progress(Track t) {
        if (t.len() <= 0.5) {
            return -1f;
        }
        return (float) (t.position() / t.len());
    }

    public static void playPause() { command("playpause", "play-pause"); }

    /** Jumps to a position (seconds) in the current song or video. */
    public static void seek(double seconds) {
        Track t = track;
        if (t == null || !t.seekable()) {
            return;
        }
        double s = Math.max(0.0, Math.min(t.len(), seconds));
        // Show the new position at once; the next report from the player confirms or corrects it.
        track = new Track(t.title(), t.artist(), t.playing(), s, t.len(), System.currentTimeMillis(), t.controls());
        String value = String.format(Locale.ROOT, "%.3f", s);
        command("seek " + value, "position", value);
    }

    public static void next() { command("next", "next"); }

    public static void previous() { command("prev", "previous"); }

    private static void command(String win, String... linux) {
        Session s = session;
        if (s == null) {
            return;
        }
        Thread t = new Thread(() -> {
            try {
                if (WINDOWS) {
                    Path f = s.cmdFile;
                    if (f != null) {
                        // Written aside and moved, so the script never reads half a command.
                        Path part = Files.createTempFile("resurgence-media", ".part");
                        try {
                            Files.writeString(part, win);
                            Files.move(part, f, StandardCopyOption.REPLACE_EXISTING);
                        } finally {
                            Files.deleteIfExists(part);
                        }
                    }
                } else if (LINUX) {
                    List<String> args = new ArrayList<>(List.of("playerctl"));
                    args.addAll(List.of(linux));
                    new ProcessBuilder(args).start().waitFor(2, TimeUnit.SECONDS);
                }
            } catch (Exception ignored) {
                // a missed media key is not worth an error
            }
        }, "resurgence-media-cmd");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ worker

    private static void run(Session s) {
        int failures = 0;
        while (s.running) {
            long started = System.currentTimeMillis();
            try {
                if (WINDOWS) {
                    runWindows(s);
                } else if (LINUX) {
                    runLinux(s);
                } else {
                    return; // no backend for this system
                }
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                if (failures == 0) {
                    ResurgenceClient.LOGGER.warn("Media player backend failed: {}", e.toString());
                }
            }
            if (!s.running) {
                return;
            }
            failures = System.currentTimeMillis() - started > 30_000L ? 1 : failures + 1;
            if (failures >= 5) {
                ResurgenceClient.LOGGER.warn("Media player backend keeps failing, giving up until it is toggled again");
                s.publish(null);
                return;
            }
            try {
                Thread.sleep(3000L * failures);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static final String WIN_SCRIPT = """
            $ErrorActionPreference = 'Stop'
            [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            $asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
            function Await($op, $type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $t.Wait(-1) | Out-Null; $t.Result }
            [void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]
            [void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType=WindowsRuntime]
            $mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
            $cmdPath = '%CMD%'
            $sep = [string][char]31
            $tick = 0
            $game = $null
            try { $game = [Diagnostics.Process]::GetProcessById(%PID%); [void]$game.HasExited } catch { exit }
            while (-not $game.HasExited) {
              try {
                if (Test-Path -LiteralPath $cmdPath) {
                  $c = ((Get-Content -LiteralPath $cmdPath -Raw) + '').Trim()
                  Remove-Item -LiteralPath $cmdPath -Force -ErrorAction SilentlyContinue
                  $s = $mgr.GetCurrentSession()
                  if ($s) {
                    if ($c -eq 'playpause') { [void](Await ($s.TryTogglePlayPauseAsync()) ([bool])) }
                    elseif ($c -eq 'next') { [void](Await ($s.TrySkipNextAsync()) ([bool])) }
                    elseif ($c -eq 'prev') { [void](Await ($s.TrySkipPreviousAsync()) ([bool])) }
                    elseif ($c.StartsWith('seek ')) {
                      $sec = [double]::Parse($c.Substring(5), [Globalization.CultureInfo]::InvariantCulture)
                      [void](Await ($s.TryChangePlaybackPositionAsync([long]($sec * 10000000))) ([bool]))
                    }
                    $tick = 2
                  }
                }
                if ($tick -le 0) {
                  $tick = 4
                  $s = $mgr.GetCurrentSession()
                  if ($null -eq $s) {
                    [Console]::Out.WriteLine('N')
                  } else {
                    $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
                    $info = $s.GetPlaybackInfo()
                    $st = [int]$info.PlaybackStatus
                    $ct = $info.Controls
                    $can = 0
                    if ($ct.IsPlayPauseToggleEnabled -or $ct.IsPlayEnabled -or $ct.IsPauseEnabled) { $can += 1 }
                    if ($ct.IsNextEnabled) { $can += 2 }
                    if ($ct.IsPreviousEnabled) { $can += 4 }
                    if ($ct.IsPlaybackPositionEnabled) { $can += 8 }
                    $tl = $s.GetTimelineProperties()
                    $pos = $tl.Position.TotalSeconds
                    if ($st -eq 4) { $pos += ([DateTimeOffset]::UtcNow - $tl.LastUpdatedTime).TotalSeconds }
                    $end = $tl.EndTime.TotalSeconds
                    if ($end -gt 0 -and $pos -gt $end) { $pos = $end }
                    if ($pos -lt 0) { $pos = 0 }
                    $title = ('' + $p.Title).Replace($sep, ' ').Replace("`r", ' ').Replace("`n", ' ')
                    $artist = ('' + $p.Artist).Replace($sep, ' ').Replace("`r", ' ').Replace("`n", ' ')
                    [Console]::Out.WriteLine('T' + $sep + $title + $sep + $artist + $sep + $st + $sep + [Math]::Round($pos, 1) + $sep + [Math]::Round($end, 1) + $sep + $can)
                  }
                  [Console]::Out.Flush()
                }
              } catch {
                $tick = 4
                [Console]::Out.WriteLine('N')
                [Console]::Out.Flush()
              }
              $tick--
              Start-Sleep -Milliseconds 250
            }
            """;

    private static void runWindows(Session s) throws Exception {
        Path cmd = Files.createTempFile("resurgence-media", ".cmd");
        Files.deleteIfExists(cmd);
        s.cmdFile = cmd;
        String script = WIN_SCRIPT.replace("%CMD%", cmd.toString().replace("'", "''"))
                // The script ends with the game, even after a crash: a closed output pipe alone does not stop it.
                .replace("%PID%", Long.toString(ProcessHandle.current().pid()));
        String enc = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive",
                "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass", "-EncodedCommand", enc);
        pb.redirectError(ProcessBuilder.Redirect.DISCARD);
        Process p = pb.start();
        s.proc = p;
        try {
            p.getOutputStream().close();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while (s.running && (line = r.readLine()) != null) {
                    s.publish(parseWindows(line));
                }
            }
        } finally {
            p.destroy();
            s.proc = null;
            s.cmdFile = null;
            Files.deleteIfExists(cmd);
        }
    }

    private static void runLinux(Session s) throws Exception {
        String fmt = "{{title}}" + SEP + "{{artist}}" + SEP + "{{status}}" + SEP + "{{position}}" + SEP + "{{mpris:length}}";
        while (s.running) {
            Process p = new ProcessBuilder("playerctl", "metadata", "--format", fmt)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            s.proc = p;
            String line;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                line = r.readLine();
            }
            p.waitFor(2, TimeUnit.SECONDS);
            s.publish(line == null ? null : parsePlayerctl(line));
            Thread.sleep(1000);
        }
    }

    // ------------------------------------------------------------------ parsing (public for the tests)

    /** "T<sep>title<sep>artist<sep>status<sep>pos<sep>end<sep>controls" or "N". Status 4 = playing. */
    public static Track parseWindows(String line) {
        if (line == null) {
            return null;
        }
        line = line.replace("\uFEFF", "");
        String[] f = line.split(String.valueOf(SEP), -1);
        if (f.length < 6 || !f[0].equals("T")) {
            return null;
        }
        if (f[1].isBlank() && f[2].isBlank()) {
            return null;
        }
        return new Track(f[1], f[2], "4".equals(f[3]), num(f[4]), num(f[5]), System.currentTimeMillis(),
                f.length > 6 ? (int) num(f[6]) : CAN_ALL);
    }

    /** playerctl: title, artist, status, position (microseconds), length (microseconds). */
    public static Track parsePlayerctl(String line) {
        String[] f = line.split(String.valueOf(SEP), -1);
        if (f.length < 5 || (f[0].isBlank() && f[1].isBlank())) {
            return null;
        }
        return new Track(f[0], f[1], "Playing".equals(f[2]), num(f[3]) / 1_000_000.0, num(f[4]) / 1_000_000.0,
                System.currentTimeMillis(), CAN_ALL);
    }

    private static double num(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
