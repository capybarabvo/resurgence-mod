package com.resurgence.client.hud;

import com.resurgence.client.Config;
import com.resurgence.client.ui.QuadBatch;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Geometry of the custom crosshair. No game classes except GuiGraphics.fill, so the shapes can be tested
 * on their own (perf-harness/driver/.../NewModules.java prints every style).
 *
 * The shape is built ONCE per setting change on a small pixel grid and stored as a few merged rectangles
 * (coordinates in real screen pixels, relative to the centre pixel). Drawing it costs only those fills:
 * a cross is 4 + 4 for the outline, a circle about 20. Nothing is allocated per frame.
 */
public final class CrosshairShape {
    private CrosshairShape() {}

    public static final String[] STYLES = {"Cross", "T", "Dot", "Circle", "Diamond", "X", "Drawing"};
    /** Index in STYLES: not a shape, but the 32 x 32 pixels of the editor. */
    public static final int DRAWING = 6;
    public static final String[] COLOR_NAMES = {
            "White", "Green", "Red", "Cyan", "Yellow", "Magenta", "Orange", "Blue", "Black"};
    public static final int[] COLORS = {
            0xFFFFFFFF, 0xFF4ADE80, 0xFFFF4D4D, 0xFF22D3EE, 0xFFFACC15, 0xFFE879F9, 0xFFFB923C, 0xFF3B82F6, 0xFF000000};

    /** Merged rectangles {x0, y0, x1, y1} (x1/y1 exclusive), relative to the centre pixel. */
    public record Shape(int[] body, int[] outline) {}

    private static Shape cached;
    private static long cachedKey = Long.MIN_VALUE;

    /** The shape for the current settings (rebuilt only when a setting changed). */
    public static Shape of(Config c) {
        long key = c.crosshairStyle
                | ((long) c.crosshairSize << 8)
                | ((long) c.crosshairThickness << 16)
                | ((long) c.crosshairGap << 24)
                | ((c.crosshairOutline ? 1L : 0L) << 32)
                | ((c.crosshairCenterDot ? 1L : 0L) << 33);
        if (cached == null || key != cachedKey) {
            cached = build(c.crosshairStyle, c.crosshairSize, c.crosshairThickness, c.crosshairGap,
                    c.crosshairOutline, c.crosshairCenterDot);
            cachedKey = key;
        }
        return cached;
    }

    /** Multiplies the alpha of a color by percent / 100. */
    public static int withOpacity(int argb, int percent) {
        int a = Math.round((argb >>> 24) * Math.max(0, Math.min(100, percent)) / 100f);
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    // ------------------------------------------------------------------ drawing

    /**
     * Draws the shape with its centre pixel at (cx, cy) in REAL screen pixels. The pose is scaled by
     * 1 / guiScale around the call, so one shape pixel is exactly one screen pixel.
     */
    public static void draw(GuiGraphics g, Shape sh, int cx, int cy, float guiScale, int bodyColor, int outlineColor) {
        g.pose().pushMatrix();
        g.pose().scale(1f / guiScale, 1f / guiScale);
        fillAll(sh.outline(), cx, cy, outlineColor);
        fillAll(sh.body(), cx, cy, bodyColor);
        BATCH.flush(g);
        g.pose().popMatrix();
    }

    private static final QuadBatch BATCH = new QuadBatch();

    private static void fillAll(int[] r, int cx, int cy, int color) {
        if ((color >>> 24) == 0) {
            return; // alpha 0 would be drawn as opaque by the game
        }
        for (int i = 0; i < r.length; i += 4) {
            BATCH.fill(cx + r[i], cy + r[i + 1], cx + r[i + 2], cy + r[i + 3], color);
        }
    }

    // ------------------------------------------------------------------ building

    static Shape build(int style, int len, int thick, int gap, boolean outline, boolean centerDot) {
        len = Math.max(1, len);
        thick = Math.max(1, thick);
        gap = Math.max(0, gap);
        int rad = gap + len + thick + 3;
        int n = rad * 2 + 1;
        boolean[][] b = new boolean[n][n]; // [y][x], centre pixel at (rad, rad)

        int t0 = -((thick - 1) / 2);   // first row/column of a bar of this thickness
        int t1 = t0 + thick - 1;
        switch (style) {
            case 1 -> { // T: left, right and bottom arms
                bar(b, rad, 1 + gap, 1 + gap + len - 1, t0, t1);
                bar(b, rad, -(gap + len), -(gap + 1), t0, t1);
                barV(b, rad, t0, t1, 1 + gap, 1 + gap + len - 1);
            }
            case 2 -> { // dot: filled disc, len = radius
                for (int y = -len; y <= len; y++) {
                    for (int x = -len; x <= len; x++) {
                        if (x * x + y * y <= len * len + len / 2) {
                            set(b, rad, x, y);
                        }
                    }
                }
            }
            case 3 -> { // circle: ring of radius len
                double outer = len + 0.5;
                double inner = Math.max(0, outer - thick);
                for (int y = -len - 1; y <= len + 1; y++) {
                    for (int x = -len - 1; x <= len + 1; x++) {
                        double d = Math.sqrt((double) x * x + (double) y * y);
                        if (d <= outer && d > inner) {
                            set(b, rad, x, y);
                        }
                    }
                }
            }
            case 4 -> { // diamond: |x| + |y| = len, thickness measured along the axes
                for (int y = -len; y <= len; y++) {
                    for (int x = -len; x <= len; x++) {
                        int d = Math.abs(x) + Math.abs(y);
                        if (d <= len && d > len - thick) {
                            set(b, rad, x, y);
                        }
                    }
                }
            }
            case 5 -> { // X: four diagonal arms
                for (int k = 0; k < len; k++) {
                    int o = 1 + gap + k;
                    for (int sx = -1; sx <= 1; sx += 2) {
                        for (int sy = -1; sy <= 1; sy += 2) {
                            for (int a = t0; a <= t1; a++) {
                                for (int c = t0; c <= t1; c++) {
                                    set(b, rad, sx * o + a, sy * o + c);
                                }
                            }
                        }
                    }
                }
            }
            default -> { // cross: four arms
                bar(b, rad, 1 + gap, 1 + gap + len - 1, t0, t1);
                bar(b, rad, -(gap + len), -(gap + 1), t0, t1);
                barV(b, rad, t0, t1, 1 + gap, 1 + gap + len - 1);
                barV(b, rad, t0, t1, -(gap + len), -(gap + 1));
            }
        }
        if (centerDot) {
            for (int y = t0; y <= t1; y++) {
                for (int x = t0; x <= t1; x++) {
                    set(b, rad, x, y);
                }
            }
        }

        boolean[][] ol = new boolean[n][n];
        if (outline) {
            for (int y = 1; y < n - 1; y++) {
                for (int x = 1; x < n - 1; x++) {
                    if (b[y][x]) {
                        continue;
                    }
                    boolean near = false;
                    for (int dy = -1; dy <= 1 && !near; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            if (b[y + dy][x + dx]) {
                                near = true;
                                break;
                            }
                        }
                    }
                    ol[y][x] = near;
                }
            }
        }
        return new Shape(rects(b, rad), rects(ol, rad));
    }

    /** Horizontal bar: columns x0..x1, rows y0..y1. */
    private static void bar(boolean[][] b, int rad, int x0, int x1, int y0, int y1) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                set(b, rad, x, y);
            }
        }
    }

    /** Vertical bar: columns x0..x1, rows y0..y1 (same call shape as bar, kept for readability). */
    private static void barV(boolean[][] b, int rad, int x0, int x1, int y0, int y1) {
        bar(b, rad, x0, x1, y0, y1);
    }

    private static void set(boolean[][] b, int rad, int x, int y) {
        int ix = x + rad;
        int iy = y + rad;
        if (ix >= 0 && iy >= 0 && iy < b.length && ix < b.length) {
            b[iy][ix] = true;
        }
    }

    /** Horizontal runs, then rows with identical runs joined into one rectangle. */
    private static int[] rects(boolean[][] g, int rad) {
        int[] out = new int[64];
        int cnt = 0;
        int n = g.length;
        for (int y = 0; y < n; y++) {
            int x = 0;
            while (x < n) {
                if (!g[y][x]) {
                    x++;
                    continue;
                }
                int x0 = x;
                while (x < n && g[y][x]) {
                    x++;
                }
                boolean joined = false;
                for (int j = cnt - 4; j >= 0; j -= 4) {
                    if (out[j + 3] == y - rad && out[j] == x0 - rad && out[j + 2] == x - rad) {
                        out[j + 3] = y - rad + 1;
                        joined = true;
                        break;
                    }
                }
                if (!joined) {
                    if (cnt + 4 > out.length) {
                        out = java.util.Arrays.copyOf(out, out.length * 2);
                    }
                    out[cnt++] = x0 - rad;
                    out[cnt++] = y - rad;
                    out[cnt++] = x - rad;
                    out[cnt++] = y - rad + 1;
                }
            }
        }
        return java.util.Arrays.copyOf(out, cnt);
    }
}
