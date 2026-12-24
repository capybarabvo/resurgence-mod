package com.resurgence.client.sky;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One sky*.properties file of a resource pack, in the format of MCPatcher and OptiFine. Which keys there are
 * and what they do was checked against Skyboxify (https://modrinth.com/mod/skyboxify), used with the
 * permission of its author; the code is our own.
 */
final class SkyLayer {
    enum Blend { ALPHA, ADD, SUBTRACT, MULTIPLY, DODGE, BURN, SCREEN, REPLACE, OVERLAY }

    private static final int DAY = 24000;

    /** Path of the picture inside the minecraft namespace. */
    final String source;
    final Blend blend;
    final boolean rotate;
    final float speed;
    final float[] axis;
    /** Fading, in ticks of the day; startIn is -1 when the layer is always there. */
    private final int startIn;
    private final int endIn;
    private final int startOut;
    private final int endOut;
    private final Set<String> weather;
    private final Set<String> biomes = new HashSet<>();
    private final boolean notBiomes;
    private final List<int[]> heights;
    private final List<int[]> days;
    private final int daysLoop;
    /** Seconds in which it comes and goes when the biome or the height changes. */
    final float transition;

    /** @param file path of the properties file, such as "optifine/sky/world0/sky1.properties" */
    SkyLayer(String file, Properties p) {
        String folder = file.substring(0, file.lastIndexOf('/') + 1);
        source = path(p.getProperty("source"), folder, file);
        blend = blend(p.getProperty("blend"));
        rotate = !"false".equalsIgnoreCase(p.getProperty("rotate", "true").strip());
        speed = number(p.getProperty("speed"), 1f);
        axis = axis(p.getProperty("axis"));
        int in = time(p.getProperty("startFadeIn"));
        int full = time(p.getProperty("endFadeIn"));
        int end = time(p.getProperty("endFadeOut"));
        int out = time(p.getProperty("startFadeOut"));
        if (in < 0 || full < 0 || end < 0) {
            in = -1; // without these three there is no fading at all
        } else if (out < 0) {
            out = Math.floorMod(end - Math.floorMod(full - in, DAY), DAY);
        }
        startIn = in;
        endIn = full;
        startOut = out;
        endOut = end;
        weather = new HashSet<>(words(p.getProperty("weather", "clear")));
        List<String> names = words(p.getProperty("biomes", ""));
        notBiomes = !names.isEmpty() && names.get(0).startsWith("!");
        for (String n : names) {
            biomes.add(biome(n.startsWith("!") ? n.substring(1) : n));
        }
        heights = ranges(p.getProperty("heights"));
        days = ranges(p.getProperty("days"));
        daysLoop = Math.max(1, Math.round(number(p.getProperty("daysLoop"), 8f)));
        transition = Math.max(0.05f, number(p.getProperty("transition"), 1f));
    }

    // ------------------------------------------------------------------ what it does

    /** How much of it the time of the day lets through, 0..1. */
    float fade(int timeOfDay) {
        if (startIn < 0) {
            return 1f;
        }
        int t = Math.floorMod(timeOfDay, DAY);
        if (between(t, endIn, startOut)) {
            return 1f;
        }
        if (between(t, startIn, endIn)) {
            return share(t, startIn, endIn);
        }
        if (between(t, startOut, endOut)) {
            return 1f - share(t, startOut, endOut);
        }
        return 0f;
    }

    private static boolean between(int t, int from, int to) {
        return from <= to ? t >= from && t <= to : t >= from || t <= to;
    }

    private static float share(int t, int from, int to) {
        int length = Math.floorMod(to - from, DAY);
        return length == 0 ? 1f : Math.floorMod(t - from, DAY) / (float) length;
    }

    float weather(float rain, float thunder) {
        float v = 0f;
        if (weather.contains("clear")) {
            v += 1f - rain;
        }
        if (weather.contains("rain")) {
            v += rain - thunder;
        }
        if (weather.contains("thunder")) {
            v += thunder;
        }
        return Math.max(0f, Math.min(1f, v));
    }

    /** Whether it belongs here, whatever the time. */
    boolean fits(String biome, int y, long dayTime) {
        return (biomes.isEmpty() || biomes.contains(biome(biome)) != notBiomes)
                && in(heights, y)
                && in(days, (int) Math.floorMod(Math.floorDiv(dayTime, (long) DAY), (long) daysLoop));
    }

    /** @param turn how far the sun is on its way around, 0 = noon, 1 = the next noon */
    float degrees(float turn, long dayTime) {
        if (!rotate) {
            return 0f;
        }
        float a = turn * speed;
        if (speed != Math.round(speed)) { // the sky has to go on where it was the day before
            a += (float) (Math.floorDiv(dayTime + 18000L, (long) DAY) * (double) (speed % 1f) % 1.0);
        }
        return 360f * a;
    }

    private static boolean in(List<int[]> ranges, int v) {
        return ranges.isEmpty() || ranges.stream().anyMatch(r -> v >= r[0] && v <= r[1]);
    }

    // ------------------------------------------------------------------ reading

    static String path(String s, String folder, String file) {
        if (s == null || s.isBlank()) {
            return file.substring(0, file.length() - ".properties".length()) + ".png";
        }
        String p = s.strip().replace('\\', '/');
        if (p.startsWith("assets/minecraft/")) {
            p = p.substring("assets/minecraft/".length());
        } else if (p.startsWith("minecraft:")) {
            p = p.substring("minecraft:".length());
        } else if (p.startsWith("~/")) {
            p = folder.substring(0, folder.indexOf('/') + 1) + p.substring(2);
        } else if (p.startsWith("./")) {
            p = folder + p.substring(2);
        } else if (p.startsWith("/")) {
            p = p.substring(1);
        } else if (p.indexOf('/') < 0) {
            p = folder + p;
        }
        while (p.contains("/../")) {
            p = p.replaceFirst("[^/]+/\\.\\./", "");
        }
        return (p.endsWith(".png") ? p : p + ".png").toLowerCase(Locale.ROOT);
    }

    private static Blend blend(String s) {
        if (s != null) {
            try {
                return Blend.valueOf(s.strip().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                // unknown ones count as the default, like everywhere
            }
        }
        return Blend.ADD;
    }

    /** "hh:mm" to ticks: the day of the game starts at six. -1 if it is missing or wrong. */
    static int time(String s) {
        String[] p = s == null ? new String[0] : s.strip().split(":");
        if (p.length != 2) {
            return -1;
        }
        try {
            int h = Integer.parseInt(p[0].strip());
            int m = Integer.parseInt(p[1].strip());
            return h < 0 || h > 24 || m < 0 || m > 59 ? -1 : Math.floorMod((h - 6) * 1000 + Math.round(m / 60f * 1000f), DAY);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static float number(String s, float normal) {
        try {
            float v = s == null ? normal : Float.parseFloat(s.strip());
            return Float.isFinite(v) ? v : normal;
        } catch (NumberFormatException e) {
            return normal;
        }
    }

    private static float[] axis(String s) {
        float[] normal = {0f, 0f, 1f};
        List<String> p = words(s == null ? "" : s);
        if (p.size() != 3) {
            return normal;
        }
        float[] a = {number(p.get(0), 0f), number(p.get(1), 0f), number(p.get(2), 0f)};
        float l = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        return l < 1e-5f ? normal : new float[] {a[0] / l, a[1] / l, a[2] / l};
    }

    private static List<String> words(String s) {
        return Arrays.stream(s.strip().toLowerCase(Locale.ROOT).split("[\\s,]+")).filter(w -> !w.isEmpty()).toList();
    }

    private static String biome(String s) {
        return s.startsWith("minecraft:") ? s.substring("minecraft:".length()) : s;
    }

    private static final Pattern RANGE = Pattern.compile("\\(?(-?\\d+)\\)?(?:-\\(?(-?\\d+)\\)?)?");

    static List<int[]> ranges(String s) {
        List<int[]> l = new ArrayList<>();
        for (String w : words(s == null ? "" : s)) {
            Matcher m = RANGE.matcher(w);
            if (m.matches()) {
                try {
                    int a = Integer.parseInt(m.group(1));
                    int b = m.group(2) == null ? a : Integer.parseInt(m.group(2));
                    l.add(new int[] {Math.min(a, b), Math.max(a, b)});
                } catch (NumberFormatException e) {
                    // too big to be a height
                }
            }
        }
        return l;
    }
}
