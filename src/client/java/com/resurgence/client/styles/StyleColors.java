package com.resurgence.client.styles;

/* The twelve color styles of Awerial's Pack Editor by Awerial, MIT License. See THIRD_PARTY_NOTICES.txt. */

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** Turns the pixels (ARGB) of a texture into another color and keeps its shading. */
final class StyleColors {
    private StyleColors() {}

    record Color(String name, IntUnaryOperator change) {}

    static final Map<String, Color> ALL = new LinkedHashMap<>();

    static {
        ALL.put("crimson", new Color("Crimson", tint(0f, 0.75f, 1.05f)));
        ALL.put("frost", new Color("Frost", tint(195f, 0.55f, 1.25f)));
        ALL.put("toxic", new Color("Toxic", tint(105f, 0.85f, 1.1f)));
        ALL.put("royal", new Color("Royal", tint(275f, 0.7f, 1.1f)));
        ALL.put("gilded", new Color("Gilded", tint(45f, 0.8f, 1.2f)));
        ALL.put("sakura", new Color("Sakura", tint(330f, 0.5f, 1.3f)));
        ALL.put("ocean", new Color("Ocean", tint(220f, 0.8f, 1f)));
        ALL.put("midnight", new Color("Midnight", tint(240f, 0.35f, 0.6f)));
        ALL.put("neon", new Color("Neon", p -> {
            float[] c = hsv(p);
            return rgb(p, c[0], Math.min(1f, c[1] * 1.8f + 0.3f), Math.min(1f, c[2] * 1.35f + 0.1f));
        }));
        ALL.put("pastel", new Color("Pastel", p -> {
            float[] c = hsv(p);
            return rgb(p, c[0], c[1] * 0.4f, Math.min(1f, c[2] * 0.6f + 0.4f));
        }));
        ALL.put("mono", new Color("Monochrome", p -> {
            int l = (int) ((p >> 16 & 255) * 0.299 + (p >> 8 & 255) * 0.587 + (p & 255) * 0.114);
            return p & 0xFF000000 | l << 16 | l << 8 | l;
        }));
        ALL.put("inverted", new Color("Inverted", p -> p ^ 0xFFFFFF));
    }

    /** A ready-made one, #rrggbb for one of your own, or null. */
    static Color get(String id) {
        return id.matches("#[0-9a-f]{6}") ? new Color("Your color", own(Integer.parseInt(id.substring(1), 16))) : ALL.get(id);
    }

    /** Awerial's: pale parts stay paler than the others, and a dark color makes it darker. */
    private static IntUnaryOperator own(int rgb) {
        float[] to = hsv(rgb);
        return p -> {
            float[] c = hsv(p);
            return rgb(p, to[0], to[1] * (0.35f + 0.65f * c[1]), Math.min(1f, c[2] * (to[2] >= 0.5f ? 0.55f + 0.45f * to[2] : 0.1f + 1.35f * to[2])));
        };
    }

    private static IntUnaryOperator tint(float hue, float saturation, float brightness) {
        return p -> {
            float[] c = hsv(p);
            return rgb(p, hue / 360f, Math.min(1f, c[1] * 0.4f + saturation * 0.6f), Math.min(1f, c[2] * brightness));
        };
    }

    private static float[] hsv(int p) {
        return java.awt.Color.RGBtoHSB(p >> 16 & 255, p >> 8 & 255, p & 255, null);
    }

    private static int rgb(int alphaFrom, float h, float s, float v) {
        return alphaFrom & 0xFF000000 | java.awt.Color.HSBtoRGB(h, s, v) & 0xFFFFFF;
    }
}
