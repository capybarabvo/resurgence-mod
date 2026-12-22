package com.resurgence.client.ui;

import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/*
 * Smooth rendering: every shape is drawn in PHYSICAL screen pixels with anti-aliased edges instead of
 * GUI-scale pixels, so nothing looks blocky at GUI scale 2, 3 or 4. The glass look (soft shadow, lit rim
 * that follows a top-left light, fresnel glow) is a Java-side take on the ReGlass shader:
 * https://github.com/RedxAx/ReGlass  -  MIT License, Copyright (c) 2025 ReStudio By RedxAx.
 * See THIRD_PARTY_NOTICES.txt.
 */

/** Shared drawing helpers (smooth rounded shapes, vector icons) with a global fade used by the open animation. */
public final class Draw {
    private Draw() {}

    /** 0..1 multiplier applied to every color drawn through this class. Reset to 1 after use. */
    public static float alpha = 1f;

    /** When true, text is not drawn (used for the faint trailing copies of the open animation). */
    public static boolean skipText = false;

    public static int a(int argb) {
        if (alpha >= 1f) {
            return argb;
        }
        int al = Math.round((argb >>> 24) * Math.max(0f, alpha));
        return (al << 24) | (argb & 0x00FFFFFF);
    }

    /**
     * An icon is a shape in an 11x11 box (continuous coordinates, y down). It is rasterized with
     * supersampling at the real screen resolution, so it is smooth at every GUI scale.
     */
    public interface Icon {
        boolean at(double x, double y);
    }

    private static double seg(double px, double py, double ax, double ay, double bx, double by) {
        double vx = bx - ax;
        double vy = by - ay;
        double wx = px - ax;
        double wy = py - ay;
        double t = Math.max(0, Math.min(1, (wx * vx + wy * vy) / (vx * vx + vy * vy)));
        double dx = wx - t * vx;
        double dy = wy - t * vy;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** Inside test of a rounded rectangle with corner radius r. */
    private static boolean rr(double px, double py, double x0, double y0, double x1, double y1, double r) {
        double qx = Math.abs(px - (x0 + x1) / 2) - ((x1 - x0) / 2 - r);
        double qy = Math.abs(py - (y0 + y1) / 2) - ((y1 - y0) / 2 - r);
        double ox = Math.max(qx, 0);
        double oy = Math.max(qy, 0);
        return Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0) - r <= 0;
    }

    public static final Icon BARS = (x, y) ->
            rr(x, y, 1, 6, 3, 10, 1) || rr(x, y, 4, 3, 6, 10, 1) || rr(x, y, 7, 1, 9, 10, 1);

    public static final Icon MOUSE = (x, y) -> {
        boolean outer = rr(x, y, 2, 0, 9, 11, 3.5);
        boolean inner = rr(x, y, 3, 1, 8, 10, 2.5);
        boolean divider = (y >= 4 && y < 5) || (x >= 5 && x < 6 && y < 5);
        return outer && (!inner || divider);
    };

    public static final Icon HALF_CIRCLE = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 5.5);
        return (d >= 3.9 && d <= 5.4) || (d < 3.9 && x >= 5.5);
    };

    public static final Icon MOON = (x, y) ->
            Math.hypot(x - 5.5, y - 5.5) <= 5.2 && Math.hypot(x - 8.3, y - 3.4) > 4.4;

    public static final Icon WINDOW = (x, y) -> {
        boolean outer = rr(x, y, 0, 1, 11, 10, 1.8);
        boolean inner = rr(x, y, 1, 2, 10, 9, 0.8);
        return outer && (!inner || (y >= 3 && y < 4));
    };

    public static final Icon SEARCH = (x, y) -> {
        double d = Math.hypot(x - 4.5, y - 4.5);
        return (d >= 2.9 && d <= 4.6) || seg(x, y, 7.6, 7.6, 10.0, 10.0) <= 0.85;
    };

    public static final Icon GEAR = (x, y) -> {
        double dx = x - 5.5;
        double dy = y - 5.5;
        double d = Math.hypot(dx, dy);
        if (d >= 2.3 && d <= 3.9) {
            return true;
        }
        for (int k = 0; k < 8; k++) {
            double ang = k * Math.PI / 4;
            double c = Math.cos(ang);
            double sn = Math.sin(ang);
            double u = dx * c + dy * sn;
            double v = -dx * sn + dy * c;
            boolean cardinal = (k % 2) == 0;
            if (u >= 3.4 && u <= (cardinal ? 5.4 : 5.0) && Math.abs(v) <= (cardinal ? 1.3 : 1.0)) {
                return true;
            }
        }
        return false;
    };

    public static final Icon ARROW_LEFT = (x, y) ->
            seg(x, y, 1.5, 5.5, 9.8, 5.5) <= 0.95
                    || seg(x, y, 1.5, 5.5, 5.3, 1.7) <= 0.95
                    || seg(x, y, 1.5, 5.5, 5.3, 9.3) <= 0.95;

    public static final Icon MOVE = (x, y) ->
            seg(x, y, 5.5, 0.9, 5.5, 10.1) <= 0.8 || seg(x, y, 0.9, 5.5, 10.1, 5.5) <= 0.8
                    || seg(x, y, 5.5, 0.9, 3.7, 2.7) <= 0.8 || seg(x, y, 5.5, 0.9, 7.3, 2.7) <= 0.8
                    || seg(x, y, 5.5, 10.1, 3.7, 8.3) <= 0.8 || seg(x, y, 5.5, 10.1, 7.3, 8.3) <= 0.8
                    || seg(x, y, 0.9, 5.5, 2.7, 3.7) <= 0.8 || seg(x, y, 0.9, 5.5, 2.7, 7.3) <= 0.8
                    || seg(x, y, 10.1, 5.5, 8.3, 3.7) <= 0.8 || seg(x, y, 10.1, 5.5, 8.3, 7.3) <= 0.8;

    public static final Icon CROSSHAIR = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 5.5);
        return (d >= 3.0 && d <= 4.2)
                || seg(x, y, 5.5, 0.4, 5.5, 3.0) <= 0.7 || seg(x, y, 5.5, 8.0, 5.5, 10.6) <= 0.7
                || seg(x, y, 0.4, 5.5, 3.0, 5.5) <= 0.7 || seg(x, y, 8.0, 5.5, 10.6, 5.5) <= 0.7;
    };

    public static final Icon NOTE = (x, y) -> {
        double dx = (x - 3.8) / 2.6;
        double dy = (y - 8.2) / 2.0;
        return dx * dx + dy * dy <= 1.0
                || seg(x, y, 6.3, 8.0, 6.3, 1.2) <= 0.7
                || seg(x, y, 6.3, 1.4, 9.8, 3.4) <= 0.75;
    };

    public static final Icon PAUSE = (x, y) -> rr(x, y, 2.5, 1.5, 4.6, 9.5, 0.8) || rr(x, y, 6.4, 1.5, 8.5, 9.5, 0.8);

    public static final Icon SUN = (x, y) -> {
        double dx = x - 5.5, dy = y - 5.5;
        return dx * dx + dy * dy <= 5.3
                || seg(x, y, 5.5, 0.6, 5.5, 1.8) <= 0.6 || seg(x, y, 5.5, 9.2, 5.5, 10.4) <= 0.6
                || seg(x, y, 0.6, 5.5, 1.8, 5.5) <= 0.6 || seg(x, y, 9.2, 5.5, 10.4, 5.5) <= 0.6
                || seg(x, y, 2.0, 2.0, 2.8, 2.8) <= 0.6 || seg(x, y, 8.2, 8.2, 9.0, 9.0) <= 0.6
                || seg(x, y, 2.0, 9.0, 2.8, 8.2) <= 0.6 || seg(x, y, 8.2, 2.8, 9.0, 2.0) <= 0.6;
    };

    public static final Icon PLAY = (x, y) -> x >= 3.0 && x <= 9.0 && Math.abs(y - 5.5) <= (9.0 - x) * 0.67;

    public static final Icon NEXT = (x, y) -> (x >= 2.0 && x <= 7.5 && Math.abs(y - 5.5) <= (7.5 - x) * 0.65)
            || rr(x, y, 7.6, 1.9, 9.2, 9.1, 0.6);

    public static final Icon PREVIOUS = (x, y) -> (x >= 3.5 && x <= 9.0 && Math.abs(y - 5.5) <= (x - 3.5) * 0.65)
            || rr(x, y, 1.8, 1.9, 3.4, 9.1, 0.6);
    public static final Icon MINUS = (x, y) -> seg(x, y, 3.5, 5.5, 7.5, 5.5) <= 1.0;

    public static final Icon PLUS = (x, y) ->
            seg(x, y, 3.5, 5.5, 7.5, 5.5) <= 1.0 || seg(x, y, 5.5, 3.5, 5.5, 7.5) <= 1.0;

    public static final Icon GRID = (x, y) -> {
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (rr(x, y, 0.5 + i * 3.5, 0.5 + j * 3.5, 3.5 + i * 3.5, 3.5 + j * 3.5, 0.8)) {
                    return true;
                }
            }
        }
        return false;
    };

    public static final Icon FLASK = (x, y) ->
            seg(x, y, 3.6, 1.0, 7.4, 1.0) <= 0.7
                    || seg(x, y, 4.4, 1.0, 4.4, 4.2) <= 0.6 || seg(x, y, 6.6, 1.0, 6.6, 4.2) <= 0.6
                    || seg(x, y, 4.4, 4.2, 2.0, 9.6) <= 0.7 || seg(x, y, 6.6, 4.2, 9.0, 9.6) <= 0.7
                    || seg(x, y, 2.0, 9.6, 9.0, 9.6) <= 0.7
                    || (y >= 7.0 && y <= 9.6 && Math.abs(x - 5.5) <= (y - 4.2) * 0.44);

    public static final Icon SHIELD = (x, y) -> {
        boolean outer = y >= 0.6 && y <= 10.6 && Math.abs(x - 5.5) <= (y <= 5.0 ? 4.5 : 4.5 * (10.6 - y) / 5.6);
        boolean inner = y >= 1.8 && y <= 9.0 && Math.abs(x - 5.5) <= (y <= 5.0 ? 3.3 : 3.3 * (9.0 - y) / 4.0);
        return outer && (!inner || x >= 5.5);
    };

    // ------------------------------------------------------------------ faded primitives

    public static void fill(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1, y1, x2, y2, a(color));
    }

    public static void gradient(GuiGraphics g, int x1, int y1, int x2, int y2, int from, int to) {
        g.fillGradient(x1, y1, x2, y2, a(from), a(to));
    }

    // ------------------------------------------------------------------ text caches
    // The menu draws and measures the same labels every frame. Building a styled Component for each one
    // (copy + style) 60+ times per second was pure garbage, so styled text and widths are cached.

    private static final Map<String, Component> STYLED = new HashMap<>();
    private static final Map<String, Integer> WIDTHS = new HashMap<>();
    private static final Map<String, String> FITS = new HashMap<>();
    private static boolean cachedSmooth;
    private static Font cachedFont;

    private static void syncCaches(Font font) {
        boolean smooth = UiFont.enabled();
        if (smooth != cachedSmooth || font != cachedFont) {
            clearTextCache();
            cachedSmooth = smooth;
            cachedFont = font;
        }
    }

    /** Forget cached text and widths (menu opened, resources reloaded, font setting changed). */
    public static void clearTextCache() {
        STYLED.clear();
        WIDTHS.clear();
        FITS.clear();
    }

    private static Component styled(String s) {
        Component c = STYLED.get(s);
        if (c == null) {
            if (STYLED.size() > 2048) {
                STYLED.clear();
            }
            c = UiFont.apply(Component.literal(s));
            STYLED.put(s, c);
        }
        return c;
    }

    public static void string(GuiGraphics g, Font font, String s, int x, int y, int color) {
        if (skipText) {
            return;
        }
        int c = a(color);
        if ((c >>> 24) < 4) {
            return; // Minecraft treats very low alpha as opaque, so skip instead
        }
        syncCaches(font);
        g.drawString(font, styled(s), x, y, c, false);
    }

    /**
     * Shortens a string with "..." so it is at most maxW wide (as really drawn). The text of a long label
     * used to run out of its card or over the toggle next to it.
     */
    public static String fit(Font font, String s, int maxW) {
        if (maxW <= 0) {
            return "";
        }
        if (width(font, s) <= maxW) {
            return s;
        }
        String key = maxW + "\u0000" + s;
        String hit = FITS.get(key);
        if (hit != null) {
            return hit;
        }
        int lo = 0;
        int hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            String t = s.substring(0, mid).stripTrailing() + "...";
            if (font.width(UiFont.apply(Component.literal(t))) <= maxW) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        String out = lo == 0 ? "" : s.substring(0, lo).stripTrailing() + "...";
        if (FITS.size() > 512) {
            FITS.clear();
        }
        FITS.put(key, out);
        return out;
    }

    public static void string(GuiGraphics g, Font font, Component s, int x, int y, int color) {
        if (skipText) {
            return;
        }
        int c = a(color);
        if ((c >>> 24) < 4) {
            return; // Minecraft treats very low alpha as opaque, so skip instead
        }
        g.drawString(font, UiFont.apply(s), x, y, c, false);
    }

    /** Width of a menu string as it is really drawn (smooth font or vanilla font). */
    public static int width(Font font, String s) {
        syncCaches(font);
        Integer w = WIDTHS.get(s);
        if (w == null) {
            if (WIDTHS.size() > 4096) {
                WIDTHS.clear();
            }
            w = font.width(styled(s));
            WIDTHS.put(s, w);
        }
        return w;
    }

    public static int width(Font font, Component c) {
        return font.width(UiFont.apply(c));
    }

    public static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------ smooth shapes

    /** Thickness of the default outline, in GUI pixels (thin on purpose, like the ReGlass rim). */
    private static final float OUTLINE = 0.75f;

    private static final class GSink implements Raster.Sink {
        GuiGraphics g;

        @Override
        public void fill(int x0, int y0, int x1, int y1, int argb) {
            g.fill(x0, y0, x1, y1, argb);
        }
    }

    private static final GSink SINK = new GSink();

    /** Light from the top left, like RIM_LIGHT_VEC of ReGlass, plus a weaker glare on the opposite side. */
    private static final Raster.Light RIM = (nx, ny) -> {
        float d = -0.7071f * nx - 0.7071f * ny;
        float spec = d > 0 ? d * d : 0;
        float opp = d < 0 ? d * d : 0;
        return 0.28f + 0.72f * spec + 0.30f * opp;
    };

    /** Liquid Glass quality from the config: 0 low, 1 balanced, 2 high. */
    public static int quality() {
        return Math.max(0, Math.min(2, Config.get().glassQuality));
    }

    /** Rings of at least 2 physical pixels do not need an anti-aliased inner edge (outside the high quality). */
    private static int ringMode(float t) {
        return (quality() < 2 && t >= 2f) ? Raster.HARD_INNER : 0;
    }

    /** Real pixels per GUI pixel (used to draw things in physical pixels). */
    public static float guiScale() {
        return scale();
    }

    private static float scale() {
        return Math.max(1f, (float) Minecraft.getInstance().getWindow().getGuiScale());
    }

    private static void begin(GuiGraphics g, float s) {
        SINK.g = g;
        g.pose().pushMatrix();
        g.pose().scale(1f / s, 1f / s);
    }

    private static void end(GuiGraphics g) {
        g.pose().popMatrix();
        SINK.g = null;
    }

    private static int px(float v, float s) {
        return Math.round(v * s);
    }

    /** Filled rounded rectangle with smooth corners. */
    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        color = a(color);
        if ((color >>> 24) == 0) {
            return;
        }
        float s = scale();
        begin(g, s);
        Raster.fillRound(SINK, px(x, s), px(y, s), px(w, s), px(h, s), px(r, s), color);
        end(g);
    }

    /** Thin smooth outline (works with translucent colors). */
    public static void roundOutline(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        roundOutline(g, x, y, w, h, r, color, OUTLINE);
    }

    public static void roundOutline(GuiGraphics g, int x, int y, int w, int h, int r, int color, float thickness) {
        color = a(color);
        if ((color >>> 24) == 0) {
            return;
        }
        float s = scale();
        float t = Math.max(1f, thickness * s);
        begin(g, s);
        Raster.ring(SINK, px(x, s), px(y, s), px(w, s), px(h, s), px(r, s), t, color, null, ringMode(t));
        end(g);
    }

    /** Glass edge: brighter toward the top left, softer toward the bottom right. */
    public static void rim(GuiGraphics g, int x, int y, int w, int h, int r, int color, float thickness) {
        color = a(color);
        if ((color >>> 24) == 0) {
            return;
        }
        float s = scale();
        float t = Math.max(1f, thickness * s);
        begin(g, s);
        Raster.ring(SINK, px(x, s), px(y, s), px(w, s), px(h, s), px(r, s), t, color, RIM, ringMode(t));
        end(g);
    }

    /** Soft shadow around a shape (nothing is drawn under the shape itself). */
    public static void shadow(GuiGraphics g, int x, int y, int w, int h, int r,
                              float spread, float strength, float offsetY) {
        if (skipText || alpha <= 0f || quality() == 0) {
            return; // the faint trailing copies of the open animation (and the low quality) have no shadow
        }
        float s = scale();
        begin(g, s);
        Raster.shadow(SINK, px(x, s), px(y + offsetY, s), px(w, s), px(h, s), px(r, s),
                px(spread, s), strength * Math.min(1f, alpha), 0x000000, quality() >= 1);
        end(g);
    }

    // ------------------------------------------------------------------ icons

    private static final Map<Icon, Map<Integer, int[]>> ICONS = new IdentityHashMap<>();

    /** Runs {row0, row1, x0, x1, alpha} of an icon at the given integer pixel scale (computed once). */
    private static int[] runsOf(Icon icon, int is) {
        Map<Integer, int[]> byScale = ICONS.computeIfAbsent(icon, k -> new HashMap<>());
        int[] cached = byScale.get(is);
        if (cached != null) {
            return cached;
        }
        final int ss = 6;
        int size = 11 * is;
        int[] out = new int[256];
        int n = 0;
        for (int py = 0; py < size; py++) {
            int start = 0;
            int cur = 0;
            for (int pxl = 0; pxl <= size; pxl++) {
                int al = 0;
                if (pxl < size) {
                    int hit = 0;
                    for (int j = 0; j < ss; j++) {
                        for (int i = 0; i < ss; i++) {
                            if (icon.at((pxl + (i + 0.5) / ss) / is, (py + (j + 0.5) / ss) / is)) {
                                hit++;
                            }
                        }
                    }
                    // Edge coverage is snapped to 6 levels: the eye can't tell, and equal neighbours merge into fewer fills.
                    al = Math.round(hit * 5f / (ss * ss)) * 51;
                }
                if (al != cur) {
                    if (cur > 0) {
                        if (n + 4 > out.length) {
                            out = Arrays.copyOf(out, out.length * 2);
                        }
                        out[n++] = py;
                        out[n++] = start;
                        out[n++] = pxl;
                        out[n++] = cur;
                    }
                    start = pxl;
                    cur = al;
                }
            }
        }
        int[] runs = Raster.mergeRows(Arrays.copyOf(out, n)); // {row0, row1, x0, x1, alpha}
        byScale.put(is, runs);
        return runs;
    }

    /** Draws an 11x11 icon whose top left corner is at (x, y) in GUI pixels. */
    public static void icon(GuiGraphics g, float x, float y, int color, Icon icon) {
        color = a(color);
        if ((color >>> 24) == 0) {
            return;
        }
        float s = scale();
        int is = Math.max(1, Math.round(s));
        int[] runs = runsOf(icon, is);
        int ox = px(x, s);
        int oy = px(y, s);
        begin(g, s);
        for (int i = 0; i < runs.length; i += 5) {
            int c = runs[i + 4] == 255 ? color : Raster.scaleAlpha(color, runs[i + 4] / 255f);
            if ((c >>> 24) != 0) {
                g.fill(ox + runs[i + 2], oy + runs[i], ox + runs[i + 3], oy + runs[i + 1], c);
            }
        }
        end(g);
    }
}
