package com.resurgence.client.modules;

import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.cosmetics.Looks;
import com.resurgence.client.account.Accounts;
import com.resurgence.client.hosting.Hosting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Hides what should not be seen on a stream. Names and addresses are replaced where the game draws its text, so it
 * does not matter if they are in the chat, over a head, in the scoreboard or on a sign. Nothing is changed for others.
 */
public final class StreamerMode {
    private StreamerMode() {}

    private static final int CHECK_TICKS = 100;
    private static final String HIDDEN = "hidden address";

    private static volatile boolean recording;
    private static boolean checking;
    private static int ticks;

    /** Null while there is nothing to replace: the text then goes through untouched. */
    private static volatile Words words;
    /** Numbers of the other players stay the same until the next server. */
    private static final Map<UUID, Integer> numbers = new HashMap<>();

    public static boolean active() {
        Config c = Config.get();
        return c.streamerEnabled || c.streamerAuto && recording || c.tournamentEnabled && c.tournamentStreamer;
    }

    /** True while OBS or something like it runs (only known while "with OBS" is on). */
    public static boolean recording() {
        return recording;
    }

    public static boolean hideCoords() {
        return active() && Config.get().streamerCoords;
    }

    public static boolean hideSkins() {
        return active() && Config.get().streamerSkins;
    }

    public static boolean hideChat() {
        return active() && Config.get().streamerChat;
    }

    public static boolean hideAddress() {
        return active() && Config.get().streamerServer;
    }

    public static boolean hideToasts() {
        Config c = Config.get();
        return c.streamerToasts && active() || c.tournamentToasts && c.tournamentEnabled;
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(Minecraft mc) {
        Config c = Config.get();
        if (!c.streamerAuto) {
            recording = false;
        } else if (!checking && ticks % CHECK_TICKS == 0) {
            checking = true;
            CompletableFuture.supplyAsync(StreamerMode::recorderRuns).whenComplete((yes, error) -> {
                recording = yes != null && yes;
                checking = false;
            });
        }
        if (mc.level == null) {
            numbers.clear();
        }
        if (ticks++ % 10 == 0) {
            words = active() || Looks.name() != null ? collect(mc, c) : null;
        }
    }

    /** At once, for a switch in the menu. */
    public static void refresh() {
        words = active() || Looks.name() != null ? collect(Minecraft.getInstance(), Config.get()) : null;
    }

    private static boolean recorderRuns() {
        return ProcessHandle.allProcesses().map(p -> p.info().command().orElse("").replace('\\', '/').toLowerCase(Locale.ROOT))
                .map(p -> p.substring(p.lastIndexOf('/') + 1))
                .anyMatch(p -> p.startsWith("obs64") || p.startsWith("obs32") || p.equals("obs") || p.equals("obs.exe")
                        || p.startsWith("streamlabs") || p.startsWith("xsplit"));
    }

    private static Words collect(Minecraft mc, Config c) {
        Map<String, String> names = new HashMap<>();
        String user = mc.getUser().getName().toLowerCase(Locale.ROOT);
        String own = Looks.name(); // the name you gave yourself: chosen on purpose, so it goes before the one of this mode
        if (!active()) {
            names.put(user, own);
            return names.containsKey("") ? null : new Words(names, List.of(), user);
        }
        if (c.streamerOthers && mc.getConnection() != null) {
            for (PlayerInfo p : mc.getConnection().getOnlinePlayers()) {
                int n = numbers.computeIfAbsent(p.getProfile().id(), k -> numbers.size() + 1);
                names.put(p.getProfile().name().toLowerCase(Locale.ROOT), "Player" + n);
            }
        }
        if (c.streamerName) { // last: your own name must not become a number
            int n = 1;
            for (String name : Accounts.names()) {
                names.put(name.toLowerCase(Locale.ROOT), c.streamerAlias + (++n));
            }
            names.put(user, c.streamerAlias);
        }
        if (own != null) {
            names.remove(own.toLowerCase(Locale.ROOT)); // text can come by twice: what was put in must not be replaced again
            names.put(user, own);
        }
        names.remove("");
        ServerData server = c.streamerServer ? mc.getCurrentServer() : null;
        List<String> addresses = addresses(server == null || server.isLan() ? "" : server.ip);
        if (c.streamerServer) { // e4mc may have written it into the chat before this mode was on
            addresses.addAll(addresses(Hosting.outside()));
        }
        return names.isEmpty() && addresses.isEmpty() ? null : new Words(names, addresses, own == null ? "" : user);
    }

    /** The address without its port, and the part of it that belongs to the server: "play.example.net" gives "example.net" too. */
    static List<String> addresses(String ip) {
        List<String> l = new ArrayList<>();
        String host = ip.toLowerCase(Locale.ROOT).strip();
        int port = host.lastIndexOf(':');
        if (port > 0 && host.indexOf(':') == port) {
            host = host.substring(0, port);
        }
        if (host.length() < 4) {
            return l;
        }
        l.add(host);
        String[] parts = host.split("\\.");
        if (parts.length > 2 && !parts[parts.length - 1].chars().allMatch(Character::isDigit)) {
            l.add(parts[parts.length - 2] + "." + parts[parts.length - 1]);
        }
        return l;
    }

    static final int MAX_ALIAS = 16;

    /** Letters, digits and underscores, like a real name. */
    public static String cleanAlias(String s) {
        String t = s == null ? "" : s.replaceAll("[^A-Za-z0-9_]", "");
        t = t.length() > MAX_ALIAS ? t.substring(0, MAX_ALIAS) : t;
        return t.isEmpty() ? "Player" : t;
    }

    // ------------------------------------------------------------------ the text

    public static String replace(String s) {
        Words w = words;
        if (w == null || s == null || s.length() < 3) {
            return s;
        }
        List<int[]> found = w.find(s);
        if (found.isEmpty()) {
            return s;
        }
        StringBuilder out = new StringBuilder();
        int at = 0;
        for (int[] f : found) {
            out.append(s, at, f[0]).append(w.instead(s, f));
            at = f[1];
        }
        return out.append(s, at, s.length()).toString();
    }

    /** The same for text with styles: what stands in for a name looks like its first letter. */
    public static FormattedCharSequence replace(FormattedCharSequence text) {
        Words w = words;
        if (w == null || text == null) {
            return text;
        }
        StringBuilder s = new StringBuilder();
        List<Style> styles = new ArrayList<>(); // one for each char
        text.accept((index, style, code) -> {
            s.appendCodePoint(code);
            for (int i = Character.charCount(code); i > 0; i--) {
                styles.add(style);
            }
            return true;
        });
        String plain = s.toString();
        List<int[]> found = plain.length() < 3 ? List.of() : w.find(plain);
        if (found.isEmpty()) {
            return text;
        }
        List<FormattedCharSequence> out = new ArrayList<>();
        int at = 0;
        for (int[] f : found) {
            copy(out, plain, styles, at, f[0]);
            Style style = styles.get(f[0]);
            if (Config.get().selfNameColored && f[2] == 0 && !w.own().isEmpty() && plain.substring(f[0], f[1]).equalsIgnoreCase(w.own())) {
                style = style.withColor(Colors.argb(Config.get().selfNameColor) & 0xFFFFFF);
            }
            out.add(FormattedCharSequence.forward(w.instead(plain, f), style));
            at = f[1];
        }
        copy(out, plain, styles, at, plain.length());
        return FormattedCharSequence.fromList(out);
    }

    private static void copy(List<FormattedCharSequence> out, String s, List<Style> styles, int from, int to) {
        while (from < to) {
            int end = from + 1;
            while (end < to && styles.get(end).equals(styles.get(from))) {
                end++;
            }
            Style style = styles.get(from);
            String part = s.substring(from, end);
            out.add(sink -> { // not forward(): a section sign in the text is only a letter here
                for (int i = 0; i < part.length(); ) {
                    int code = part.codePointAt(i);
                    if (!sink.accept(i, style, code)) {
                        return false;
                    }
                    i += Character.charCount(code);
                }
                return true;
            });
            from = end;
        }
    }

    /** What to look for. Names are whole words, whatever their case; addresses also inside longer ones. */
    record Words(Map<String, String> names, List<String> addresses, String own) {
        Words(Map<String, String> names, List<String> addresses) {
            this(names, addresses, "");
        }

        /** Places as {from, to, 1 for an address}, in order and without overlaps. */
        List<int[]> find(String s) {
            List<int[]> l = new ArrayList<>();
            String low = addresses.isEmpty() ? s : s.toLowerCase(Locale.ROOT);
            boolean same = low.length() == s.length(); // a few letters get longer in lower case
            int n = s.length();
            for (int i = 0; i < n; ) {
                char c = s.charAt(i);
                if (c == '\u00a7') { // a color code: its letter does not belong to the name behind it
                    i += 2;
                    continue;
                }
                if (!word(c)) {
                    i++;
                    continue;
                }
                int end = i;
                int far = i; // over dots and dashes too: a whole address
                while (end < n && word(s.charAt(end))) {
                    end++;
                }
                if (same && !addresses.isEmpty()) {
                    far = end;
                    while (far < n && (word(s.charAt(far)) || (s.charAt(far) == '.' || s.charAt(far) == '-' || s.charAt(far) == ':')
                            && far + 1 < n && word(s.charAt(far + 1)))) {
                        far++;
                    }
                    if (address(low.substring(i, far))) {
                        l.add(new int[] {i, far, 1});
                        i = far;
                        continue;
                    }
                }
                if (names.containsKey(s.substring(i, end).toLowerCase(Locale.ROOT))) {
                    l.add(new int[] {i, end, 0});
                }
                i = end;
            }
            return l;
        }

        private boolean address(String word) {
            for (String a : addresses) {
                int at = word.indexOf(a);
                if (at >= 0 && (at == 0 || !word(word.charAt(at - 1))) && (at + a.length() == word.length() || !word(word.charAt(at + a.length())))) {
                    return true;
                }
            }
            return false;
        }

        String instead(String s, int[] f) {
            return f[2] == 1 ? HIDDEN : names.get(s.substring(f[0], f[1]).toLowerCase(Locale.ROOT));
        }

        private static boolean word(char c) {
            return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
        }
    }
}
