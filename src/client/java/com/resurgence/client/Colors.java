package com.resurgence.client;

import com.resurgence.client.hud.CrosshairShape;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * A color in the settings is one number: 0 and up are the ready-made ones (as in older versions of the config file), the one
 * after them changes all the time, and anything below 0 is a color of your own, 0xFFRRGGBB.
 */
public final class Colors {
    private Colors() {}

    public static final int RAINBOW = CrosshairShape.COLORS.length;
    /** Never a color. */
    public static final int NONE = Integer.MIN_VALUE;

    /** What is stored for a color: a ready-made one keeps its name. */
    public static int of(int rgb) {
        int argb = rgb | 0xFF000000;
        for (int i = 0; i < CrosshairShape.COLORS.length; i++) {
            if (CrosshairShape.COLORS[i] == argb) {
                return i;
            }
        }
        return argb;
    }

    /** How it looks now, 0xFFRRGGBB. */
    public static int argb(int value) {
        if (value < 0) {
            return value | 0xFF000000;
        }
        return value < RAINBOW ? CrosshairShape.COLORS[value] : rainbow(System.currentTimeMillis(), Config.get().rainbowSeconds);
    }

    static int rainbow(long now, int seconds) {
        long turn = Math.max(1, seconds) * 1000L;
        return Mth.hsvToRgb(now % turn / (float) turn, 0.8f, 1f) | 0xFF000000;
    }

    public static String name(int value) {
        return value == RAINBOW ? "Rainbow" : value >= 0 && value < RAINBOW ? CrosshairShape.COLOR_NAMES[value] : hex(value);
    }

    public static String hex(int argb) {
        return String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
    }

    /** #RRGGBB, RRGGBB, #RGB, or three numbers like "255, 0, 128"; NONE if it is something else. */
    public static int parse(String text) {
        String s = text.strip();
        if (s.matches("\\d{1,3}\\s*[, ]\\s*\\d{1,3}\\s*[, ]\\s*\\d{1,3}")) {
            int rgb = 0;
            for (String part : s.split("[, ]+")) {
                int v = Integer.parseInt(part);
                if (v > 255) {
                    return NONE;
                }
                rgb = rgb << 8 | v;
            }
            return rgb | 0xFF000000;
        }
        s = s.startsWith("#") ? s.substring(1) : s;
        if (s.matches("[0-9a-fA-F]{3}")) {
            s = s.replaceAll("(.)", "$1$1");
        }
        return s.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(s, 16) | 0xFF000000 : NONE;
    }

    /** Repairs values edited by hand in the config file. */
    public static int repaired(int value) {
        return value < 0 ? value | 0xFF000000 : Math.min(value, RAINBOW);
    }
}
