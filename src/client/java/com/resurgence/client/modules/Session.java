package com.resurgence.client.modules;

import java.util.Locale;

/** How long you have been playing: since the game was started, or since you joined this world or server. */
public final class Session {
    private Session() {}

    public static final String[] SINCE = {"Game start", "World join"};

    private static final long STARTED = System.nanoTime();
    private static long joined = STARTED;

    static void join() {
        joined = System.nanoTime();
    }

    public static String text(int since) {
        return format((System.nanoTime() - (since == 0 ? STARTED : joined)) / 1_000_000_000L);
    }

    static String format(long seconds) {
        return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
