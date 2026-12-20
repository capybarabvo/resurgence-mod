package com.resurgence.client.ui;

import java.util.HashMap;
import java.util.Map;

/**
 * Anti-aliased rounded shapes made only of rectangular fills, in PHYSICAL pixels.
 * No Minecraft dependency on purpose, so the maths can be tested on its own.
 *
 * Each corner is rasterized once per radius (8x8 supersampling) into horizontal runs
 * {row, x0, x1, alpha}; the four corners are mirrored copies of the same runs, so the
 * edge pixels get a real partial alpha instead of the old stair-step.
 * Shapes never overlap themselves, so translucent colors blend exactly once.
 */
final class Raster {
    private Raster() {}

    interface Sink {
        void fill(int x0, int y0, int x1, int y1, int argb);
    }

    /** Brightness factor (0..1+) for an outward edge normal in screen space (y points down). */
    interface Light {
        float at(float nx, float ny);
    }

    private static final int SS = 8;
    private static final Map<Long, int[]> FILL = new HashMap<>();
    private static final Map<Long, int[]> RING = new HashMap<>();

    static int scaleAlpha(int argb, float k) {
        int a = Math.round((argb >>> 24) * k);
        if (a <= 0) {
            return 0;
        }
        if (a > 255) {
            a = 255;
        }
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    // ------------------------------------------------------------------ corner coverage

    private static boolean inOuter(double sx, double sy, int r) {
        if (sx >= r || sy >= r) {
            return true;
        }
        double dx = sx - r;
        double dy = sy - r;
        return dx * dx + dy * dy <= (double) r * r;
    }

    private static boolean inInner(double sx, double sy, int r, double t) {
        if (sx < t || sy < t) {
            return false;
        }
        if (sx >= r || sy >= r) {
            return true;
        }
        double ri = Math.max(r - t, 0);
        double dx = sx - r;
        double dy = sy - r;
        return dx * dx + dy * dy <= ri * ri;
    }

    private static int coverage(int px, int py, int r, double t, boolean ring) {
        int hit = 0;
        for (int j = 0; j < SS; j++) {
            double sy = py + (j + 0.5) / SS;
            for (int i = 0; i < SS; i++) {
                double sx = px + (i + 0.5) / SS;
                if (inOuter(sx, sy, r) && (!ring || !inInner(sx, sy, r, t))) {
                    hit++;
                }
            }
        }
        return Math.round(hit * 255f / (SS * SS));
    }

    private static int[] build(int r, double t, boolean ring) {
        int[] out = new int[256];
        int n = 0;
        for (int py = 0; py < r; py++) {
            int start = 0;
            int cur = 0;
            for (int px = 0; px <= r; px++) {
                int a = px < r ? coverage(px, py, r, t, ring) : 0;
                if (a != cur) {
                    if (cur > 0) {
                        if (n + 4 > out.length) {
                            out = java.util.Arrays.copyOf(out, out.length * 2);
                        }
                        out[n++] = py;
                        out[n++] = start;
                        out[n++] = px;
                        out[n++] = cur;
                    }
                    start = px;
                    cur = a;
                }
            }
        }
        return java.util.Arrays.copyOf(out, n);
    }

    private static int[] runs(Map<Long, int[]> cache, int r, double t, boolean ring) {
        long key = ((long) r << 32) | (long) Math.round(t * 4);
        int[] hit = cache.get(key);
        if (hit == null) {
            if (cache.size() > 300) {
                cache.clear();
            }
            hit = build(r, t, ring);
            cache.put(key, hit);
        }
        return hit;
    }

    // ------------------------------------------------------------------ public shapes

    /** Filled rounded rectangle. */
    static void fillRound(Sink s, int x, int y, int w, int h, int r, int argb) {
        if (w <= 0 || h <= 0 || (argb >>> 24) == 0) {
            return;
        }
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            s.fill(x, y, x + w, y + h, argb);
            return;
        }
        int[] runs = runs(FILL, r, 0, false);
        for (int i = 0; i < runs.length; i += 4) {
            int row = runs[i];
            int x0 = runs[i + 1];
            int x1 = runs[i + 2];
            int c = runs[i + 3] == 255 ? argb : scaleAlpha(argb, runs[i + 3] / 255f);
            if ((c >>> 24) == 0) {
                continue;
            }
            s.fill(x + x0, y + row, x + x1, y + row + 1, c);
            s.fill(x + w - x1, y + row, x + w - x0, y + row + 1, c);
            s.fill(x + x0, y + h - 1 - row, x + x1, y + h - row, c);
            s.fill(x + w - x1, y + h - 1 - row, x + w - x0, y + h - row, c);
        }
        if (w > 2 * r) {
            s.fill(x + r, y, x + w - r, y + h, argb);
        }
        if (h > 2 * r) {
            s.fill(x, y + r, x + r, y + h - r, argb);
            s.fill(x + w - r, y + r, x + w, y + h - r, argb);
        }
    }

    /**
     * Ring of thickness t (physical pixels, fractions allowed) running along the INSIDE edge of the
     * rounded rectangle. With a Light, every piece is brightened or dimmed by the direction of the edge.
     */
    static void ring(Sink s, int x, int y, int w, int h, int r, float t, int argb, Light light) {
        if (w <= 0 || h <= 0 || t <= 0 || (argb >>> 24) == 0) {
            return;
        }
        r = Math.min(r, Math.min(w, h) / 2);
        int full = (int) Math.floor(t);
        float frac = t - full;

        // straight sides
        int sx0 = x + r;
        int sx1 = x + w - r;
        int sy0 = y + r;
        int sy1 = y + h - r;
        if (sx1 > sx0) {
            edge(s, sx0, y, sx1, y + full, argb, frac, light, 0f, -1f, 0);
            edge(s, sx0, y + h - full, sx1, y + h, argb, frac, light, 0f, 1f, 1);
        }
        if (sy1 > sy0) {
            edge(s, x, sy0, x + full, sy1, argb, frac, light, -1f, 0f, 2);
            edge(s, x + w - full, sy0, x + w, sy1, argb, frac, light, 1f, 0f, 3);
        }
        if (r <= 0) {
            return;
        }

        int[] runs = runs(RING, r, t, true);
        for (int i = 0; i < runs.length; i += 4) {
            int row = runs[i];
            int x0 = runs[i + 1];
            int x1 = runs[i + 2];
            float a = runs[i + 3] / 255f;
            int step = light == null ? Math.max(1, x1 - x0) : 4;
            for (int cx = x0; cx < x1; cx += step) {
                int ce = Math.min(x1, cx + step);
                float k = a;
                float nx = 0f;
                float ny = 0f;
                if (light != null) {
                    nx = Math.min((cx + ce) / 2f - r, 0f);
                    ny = Math.min(row + 0.5f - r, 0f);
                    if (nx == 0f && ny == 0f) {
                        ny = -1f;
                    }
                    float len = (float) Math.sqrt(nx * nx + ny * ny);
                    nx /= len;
                    ny /= len;
                }
                for (int q = 0; q < 4; q++) {
                    boolean fx = (q & 1) != 0;
                    boolean fy = (q & 2) != 0;
                    int c = argb;
                    if (light != null) {
                        c = scaleAlpha(argb, k * Math.min(1f, light.at(fx ? -nx : nx, fy ? -ny : ny)));
                    } else if (runs[i + 3] != 255) {
                        c = scaleAlpha(argb, k);
                    }
                    if ((c >>> 24) == 0) {
                        continue;
                    }
                    int px0 = fx ? x + w - ce : x + cx;
                    int px1 = fx ? x + w - cx : x + ce;
                    int py = fy ? y + h - 1 - row : y + row;
                    s.fill(px0, py, px1, py + 1, c);
                }
            }
        }
    }

    /**
     * Soft drop shadow OUTSIDE the shape (the glass above it stays clean): a few rings that fade
     * out exponentially, like the shadow of ReGlass (exp(-distance / expand)).
     */
    static void shadow(Sink s, int x, int y, int w, int h, int r, int spread, float strength, int rgb) {
        if (spread <= 0 || strength <= 0f) {
            return;
        }
        int steps = 5;
        int d = Math.max(1, Math.round(spread / (float) steps));
        for (int k = 0; k < steps; k++) {
            int e = (k + 1) * d;
            float a = strength * (float) Math.exp(-(k + 0.5f) * d / (0.5f * spread));
            int c = scaleAlpha((255 << 24) | (rgb & 0x00FFFFFF), a);
            if ((c >>> 24) == 0) {
                continue;
            }
            ring(s, x - e, y - e, w + 2 * e, h + 2 * e, r + e, d, c, null);
        }
    }

    /**
     * One straight side of a ring: `full` solid rows plus one row with the fractional alpha.
     * Horizontal sides (side 0/1) grow along y, vertical sides (2/3) along x.
     */
    private static void edge(Sink s, int x0, int y0, int x1, int y1,
                             int argb, float frac, Light light, float nx, float ny, int side) {
        int c = argb;
        if (light != null) {
            c = scaleAlpha(argb, Math.min(1f, light.at(nx, ny)));
        }
        if ((c >>> 24) == 0) {
            return;
        }
        if (y1 > y0 && x1 > x0) {
            s.fill(x0, y0, x1, y1, c);
        }
        if (frac > 0.01f) {
            int cf = scaleAlpha(c, frac);
            if ((cf >>> 24) == 0) {
                return;
            }
            switch (side) {
                case 0 -> s.fill(x0, y1, x1, y1 + 1, cf);
                case 1 -> s.fill(x0, y0 - 1, x1, y0, cf);
                case 2 -> s.fill(x1, y0, x1 + 1, y1, cf);
                default -> s.fill(x0 - 1, y0, x0, y1, cf);
            }
        }
    }
}
