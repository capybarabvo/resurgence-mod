package com.resurgence.client.hud;

import com.resurgence.ResurgenceClient;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/**
 * What is playing on the PC (Spotify, browser, anything that shows up in the system media overlay).
 * Everything slow happens on one daemon thread; the render thread only reads one volatile reference.
 * The thread only exists while the Media Player module is enabled.
 *
 *  - Windows: one hidden PowerShell process that talks to the system media session API and prints one line
 *    per second. Commands (play/pause, next, previous) go to it through a small temp file.
 *  - Linux: `playerctl` (MPRIS) polled once per second.
 *  - macOS and others: not supported, the module simply shows nothing.
 */
public final class MediaPlayer {
    private MediaPlayer() {}

    public record Track(String title, String artist, boolean playing, double pos, double len, long stamp) {}

    private static final char SEP = '\u001f';
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");
    private static final boolean LINUX = System.getProperty("os.name", "").toLowerCase().contains("linux");

    private static volatile Track track;
    private static volatile boolean wanted;
    private static volatile boolean gaveUp;
    private static volatile Process proc;
    private static volatile Path cmdFile;
    private static Thread worker;

    // ------------------------------------------------------------------ used by the HUD

    /** Cheap to call every frame: only does something when the state changes. */
    public static void setActive(boolean on) {
        if (on == wanted) {
            return;
        }
        wanted = on;
        if (on) {
            gaveUp = false;
            worker = new Thread(MediaPlayer::run, "resurgence-media");
            worker.setDaemon(true);
            worker.start();
        } else {
            track = null;
            Process p = proc;
            if (p != null) {
                p.destroy();
            }
            Thread w = worker;
            if (w != null) {
                w.interrupt();
            }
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
        return (float) Math.min(1.0, position(t) / t.len());
    }

    /** Seconds played right now (moves on between two readings). */
    public static double position(Track t) {
        double p = t.pos();
        if (t.playing()) {
            p += (System.currentTimeMillis() - t.stamp()) / 1000.0;
        }
        if (t.len() > 0.5) {
            p = Math.min(p, t.len());
        }
        return Math.max(0.0, p);
    }

    /** "m:ss", or "h:mm:ss" from one hour on. */
    public static String time(double seconds) {
        long s = (long) Math.max(0, seconds);
        String ss = (s % 60 < 10 ? "0" : "") + s % 60;
        if (s < 3600) {
            return s / 60 + ":" + ss;
        }
        long m = s / 60 % 60;
        return s / 3600 + ":" + (m < 10 ? "0" : "") + m + ":" + ss;
    }

    /** Jumps to a fraction (0..1) of the track. Players that do not allow seeking ignore it. */
    public static void seek(double fraction) {
        Track t = track;
        if (t == null || t.len() <= 0.5) {
            return;
        }
        double target = Math.max(0.0, Math.min(1.0, fraction)) * t.len();
        String s = String.format(java.util.Locale.ROOT, "%.1f", target);
        command("seek:" + s, "position", s);
        // show the new place at once, the next reading confirms or corrects it
        track = new Track(t.title(), t.artist(), t.playing(), target, t.len(), System.currentTimeMillis());
    }

    public static void playPause() { command("playpause", "play-pause"); }

    public static void next() { command("next", "next"); }

    public static void previous() { command("prev", "previous"); }

    private static void command(String win, String... linux) {
        if (!wanted) {
            return;
        }
        Thread t = new Thread(() -> {
            try {
                if (WINDOWS) {
                    Path f = cmdFile;
                    if (f != null) {
                        Files.writeString(f, win);
                    }
                } else if (LINUX) {
                    java.util.List<String> args = new java.util.ArrayList<>();
                    args.add("playerctl");
                    java.util.Collections.addAll(args, linux);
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

    private static void run() {
        int failures = 0;
        while (wanted) {
            long started = System.currentTimeMillis();
            try {
                if (WINDOWS) {
                    runWindows();
                } else if (LINUX) {
                    runLinux();
                } else {
                    Thread.sleep(5000);
                    continue;
                }
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                if (failures == 0) {
                    ResurgenceClient.LOGGER.warn("Media player backend failed: {}", e.toString());
                }
            }
            if (!wanted) {
                return;
            }
            failures = System.currentTimeMillis() - started > 30_000L ? 1 : failures + 1;
            if (failures >= 5) {
                ResurgenceClient.LOGGER.warn("Media player backend keeps failing, giving up until it is toggled again");
                gaveUp = true;
                track = null;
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
            while ($true) {
              try {
                if (Test-Path -LiteralPath $cmdPath) {
                  $c = ((Get-Content -LiteralPath $cmdPath -Raw) + '').Trim()
                  Remove-Item -LiteralPath $cmdPath -Force -ErrorAction SilentlyContinue
                  $s = $mgr.GetCurrentSession()
                  if ($s) {
                    if ($c -eq 'playpause') { [void](Await ($s.TryTogglePlayPauseAsync()) ([bool])) }
                    elseif ($c -eq 'next') { [void](Await ($s.TrySkipNextAsync()) ([bool])) }
                    elseif ($c -eq 'prev') { [void](Await ($s.TrySkipPreviousAsync()) ([bool])) }
                    elseif ($c.StartsWith('seek:')) {
                      $sec = [double]::Parse($c.Substring(5), [Globalization.CultureInfo]::InvariantCulture)
                      [void](Await ($s.TryChangePlaybackPositionAsync([long]($sec * 10000000))) ([bool]))
                    }
                    $tick = 0
                  }
                }
                if ($tick -le 0) {
                  $tick = 4
                  $s = $mgr.GetCurrentSession()
                  if ($null -eq $s) {
                    [Console]::Out.WriteLine('N')
                  } else {
                    $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
                    $st = [int]$s.GetPlaybackInfo().PlaybackStatus
                    $tl = $s.GetTimelineProperties()
                    $pos = $tl.Position.TotalSeconds
                    if ($st -eq 4) { $pos += ([DateTimeOffset]::UtcNow - $tl.LastUpdatedTime).TotalSeconds }
                    $end = $tl.EndTime.TotalSeconds
                    if ($end -gt 0 -and $pos -gt $end) { $pos = $end }
                    if ($pos -lt 0) { $pos = 0 }
                    $title = ('' + $p.Title).Replace($sep, ' ').Replace("`r", ' ').Replace("`n", ' ')
                    $artist = ('' + $p.Artist).Replace($sep, ' ').Replace("`r", ' ').Replace("`n", ' ')
                    [Console]::Out.WriteLine('T' + $sep + $title + $sep + $artist + $sep + $st + $sep + [Math]::Round($pos, 1) + $sep + [Math]::Round($end, 1))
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

    private static void runWindows() throws Exception {
        Path cmd = Files.createTempFile("resurgence-media", ".cmd");
        Files.deleteIfExists(cmd);
        cmdFile = cmd;
        String script = WIN_SCRIPT.replace("%CMD%", cmd.toString().replace("'", "''"));
        String enc = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive",
                "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass", "-EncodedCommand", enc);
        pb.redirectError(ProcessBuilder.Redirect.DISCARD);
        Process p = pb.start();
        proc = p;
        try {
            p.getOutputStream().close();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while (wanted && (line = r.readLine()) != null) {
                    track = parseWindows(line);
                }
            }
        } finally {
            p.destroy();
            proc = null;
            cmdFile = null;
            Files.deleteIfExists(cmd);
        }
    }

    private static void runLinux() throws Exception {
        String fmt = "{{title}}" + SEP + "{{artist}}" + SEP + "{{status}}" + SEP + "{{position}}" + SEP + "{{mpris:length}}";
        while (wanted) {
            Process p = new ProcessBuilder("playerctl", "metadata", "--format", fmt)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            proc = p;
            String line;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                line = r.readLine();
            }
            p.waitFor(2, TimeUnit.SECONDS);
            track = line == null ? null : parsePlayerctl(line);
            Thread.sleep(1000);
        }
    }

    // ------------------------------------------------------------------ parsing (public for the tests)

    /** "T<sep>title<sep>artist<sep>status<sep>pos<sep>end" or "N". Status 4 = playing. */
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
        return new Track(f[1], f[2], "4".equals(f[3]), num(f[4]), num(f[5]), System.currentTimeMillis());
    }

    /** playerctl: title, artist, status, position (microseconds), length (microseconds). */
    public static Track parsePlayerctl(String line) {
        String[] f = line.split(String.valueOf(SEP), -1);
        if (f.length < 5 || (f[0].isBlank() && f[1].isBlank())) {
            return null;
        }
        return new Track(f[0], f[1], "Playing".equals(f[2]), num(f[3]) / 1_000_000.0, num(f[4]) / 1_000_000.0,
                System.currentTimeMillis());
    }

    private static double num(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
