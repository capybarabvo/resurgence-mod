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

    /** Ring modes (cheaper geometry, same look at normal viewing distance). */
    static final int HARD = 1;        // no anti-aliasing at all (soft shadows: the blur hides the steps)
    static final int HARD_INNER = 2;  // only the outer edge of a ring is anti-aliased (fewer rectangles per row)

    private static long key(int r, double t, int mode) {
        return ((long) r << 32) | (long) Math.round(t * 4) | ((long) mode << 56);
    }

    /**
     * Cached geometry of one corner. {@code merged} = {row0, row1, x0, x1, alpha} with consecutive identical
     * rows joined into one rectangle (far fewer fills per frame). {@code lit} is only built for rings that
     * are drawn with a Light: {row0, row1, x0, x1, alpha, bucket} pieces whose edge normal falls in the same
     * light bucket (see NB), joined across rows like {@code merged}. {@code gaps} is only built for filled
     * shapes: {row0, row1} pairs of corner rows whose solid part does not reach the straight middle.
     */
    private static final class Corner {
        final int[] merged;
        int[] lit;
        int[] gaps;

        Corner(int[] merged) {
            this.merged = merged;
        }
    }

    /**
     * Light buckets per quarter turn of the edge normal. The lit rim is thin and translucent, so a brightness
     * step of at most about 12% between neighbouring pieces is not visible, and equal pieces can be merged.
     */
    private static final int NB = 8;
    private static final float[] BNX = new float[NB];
    private static final float[] BNY = new float[NB];

    static {
        for (int b = 0; b < NB; b++) {
            double phi = (b + 0.5) / NB * Math.PI / 2; // 0 = normal points left, PI/2 = points up
            BNX[b] = (float) -Math.cos(phi);
            BNY[b] = (float) -Math.sin(phi);
        }
    }

    private static int bucket(int px, int row, int r) {
        float nx = Math.min(px + 0.5f - r, 0f);
        float ny = Math.min(row + 0.5f - r, 0f);
        if (nx == 0f && ny == 0f) {
            return NB - 1;
        }
        double phi = Math.atan2(-ny, -nx);
        return Math.min(NB - 1, (int) (phi / (Math.PI / 2) * NB));
    }

    private static final Map<Long, Corner> FILL = new HashMap<>();
    private static final Map<Long, Corner> RING = new HashMap<>();
    private static final Map<Long, int[]> RAW = new HashMap<>();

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

    private static int coverage(int px, int py, int r, double t, boolean ring, int mode) {
        if (ring && (mode & HARD_INNER) != 0) {
            // A pixel whose centre is inside the hole is empty; every other pixel is only cut by the outer edge.
            if (inInner(px + 0.5, py + 0.5, r, t)) {
                return 0;
            }
            ring = false;
        }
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
        int a = Math.round(hit * 255f / (SS * SS));
        if ((mode & HARD) != 0) {
            a = a >= 128 ? 255 : 0;
        }
        return a;
    }

    private static int[] build(int r, double t, boolean ring, int mode) {
        int[] out = new int[256];
        int n = 0;
        for (int py = 0; py < r; py++) {
            int start = 0;
            int cur = 0;
            for (int px = 0; px <= r; px++) {
                int a = px < r ? coverage(px, py, r, t, ring, mode) : 0;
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

    /**
     * Joins consecutive rows that have the same run into one rectangle: {row,x0,x1,a} -> {row0,row1,x0,x1,a}.
     * Also used by Draw for icons.
     */
    static int[] mergeRows(int[] runs) {
        int[] out = new int[Math.max(5, runs.length / 4 * 5)];
        int n = 0;
        for (int i = 0; i < runs.length; i += 4) {
            int row = runs[i];
            int x0 = runs[i + 1];
            int x1 = runs[i + 2];
            int a = runs[i + 3];
            boolean joined = false;
            for (int j = n - 5; j >= 0; j -= 5) {
                if (out[j + 1] == row && out[j + 2] == x0 && out[j + 3] == x1 && out[j + 4] == a) {
                    out[j + 1] = row + 1;
                    joined = true;
                    break;
                }
            }
            if (!joined) {
                out[n++] = row;
                out[n++] = row + 1;
                out[n++] = x0;
                out[n++] = x1;
                out[n++] = a;
            }
        }
        return java.util.Arrays.copyOf(out, n);
    }

    private static Corner corner(Map<Long, Corner> cache, int r, double t, boolean ring, int mode) {
        long key = key(r, t, mode);
        Corner hit = cache.get(key);
        if (hit == null) {
            if (cache.size() > 300) {
                cache.clear();
                RAW.clear();
            }
            int[] raw = build(r, t, ring, mode);
            RAW.put((ring ? 1L << 62 : 0L) | key, raw);
            hit = new Corner(mergeRows(raw));
            cache.put(key, hit);
        }
        return hit;
    }

    /** Lit-ring pieces (see Corner). Built on first use. */
    private static Corner lit(int r, double t, int mode) {
        long key = key(r, t, mode);
        Corner c = corner(RING, r, t, true, mode);
        if (c.lit == null) {
            int[] raw = RAW.get((1L << 62) | key);
            if (raw == null) {
                raw = build(r, t, true, mode);
            }
            int[] out = new int[Math.max(12, raw.length * 3 / 2)];
            int n = 0;
            for (int i = 0; i < raw.length; i += 4) {
                int row = raw[i];
                int x0 = raw[i + 1];
                int x1 = raw[i + 2];
                int a = raw[i + 3];
                int cx = x0;
                while (cx < x1) {
                    int b = bucket(cx, row, r);
                    int ce = cx + 1;
                    while (ce < x1 && bucket(ce, row, r) == b) {
                        ce++;
                    }
                    boolean joined = false;
                    for (int j = n - 6; j >= 0; j -= 6) {
                        if (out[j + 1] == row && out[j + 2] == cx && out[j + 3] == ce
                                && out[j + 4] == a && out[j + 5] == b) {
                            out[j + 1] = row + 1;
                            joined = true;
                            break;
                        }
                    }
                    if (!joined) {
                        if (n + 6 > out.length) {
                            out = java.util.Arrays.copyOf(out, out.length * 2);
                        }
                        out[n++] = row;
                        out[n++] = row + 1;
                        out[n++] = cx;
                        out[n++] = ce;
                        out[n++] = a;
                        out[n++] = b;
                    }
                    cx = ce;
                }
            }
            c.lit = java.util.Arrays.copyOf(out, n);
        }
        return c;
    }

    /** Corner rows (0..r-1) whose solid part does not reach the straight middle; see fillRound. */
    private static int[] gaps(Corner cn, int r) {
        if (cn.gaps == null) {
            boolean[] solid = new boolean[r];
            int[] runs = cn.merged;
            for (int i = 0; i < runs.length; i += 5) {
                if (runs[i + 3] == r && runs[i + 4] == 255) {
                    for (int row = runs[i]; row < runs[i + 1]; row++) {
                        solid[row] = true;
                    }
                }
            }
            int[] g = new int[8];
            int n = 0;
            int row = 0;
            while (row < r) {
                if (solid[row]) {
                    row++;
                    continue;
                }
                int g0 = row;
                while (row < r && !solid[row]) {
                    row++;
                }
                if (n + 2 > g.length) {
                    g = java.util.Arrays.copyOf(g, g.length * 2);
                }
                g[n++] = g0;
                g[n++] = row;
            }
            cn.gaps = java.util.Arrays.copyOf(g, n);
        }
        return cn.gaps;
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
        Corner cn = corner(FILL, r, 0, false, 0);
        int[] runs = cn.merged;
        for (int i = 0; i < runs.length; i += 5) {
            int r0 = runs[i];
            int r1 = runs[i + 1];
            int x0 = runs[i + 2];
            int x1 = runs[i + 3];
            if (x1 == r && runs[i + 4] == 255) {
                // The solid part reaches the straight middle, so left corner, middle and right corner
                // are one span (top and bottom): half the fills, same pixels.
                s.fill(x + x0, y + r0, x + w - x0, y + r1, argb);
                s.fill(x + x0, y + h - r1, x + w - x0, y + h - r0, argb);
                continue;
            }
            int c = runs[i + 4] == 255 ? argb : scaleAlpha(argb, runs[i + 4] / 255f);
            if ((c >>> 24) == 0) {
                continue;
            }
            s.fill(x + x0, y + r0, x + x1, y + r1, c);
            s.fill(x + w - x1, y + r0, x + w - x0, y + r1, c);
            s.fill(x + x0, y + h - r1, x + x1, y + h - r0, c);
            s.fill(x + w - x1, y + h - r1, x + w - x0, y + h - r0, c);
        }
        if (w > 2 * r) {
            // middle of the corner rows that have no full-width span (rare: tiny radii)
            int[] g = gaps(cn, r);
            for (int i = 0; i < g.length; i += 2) {
                s.fill(x + r, y + g[i], x + w - r, y + g[i + 1], argb);
                s.fill(x + r, y + h - g[i + 1], x + w - r, y + h - g[i], argb);
            }
        }
        if (h > 2 * r) {
            s.fill(x, y + r, x + w, y + h - r, argb);
        }
    }

    /**
     * Ring of thickness t (physical pixels, fractions allowed) running along the INSIDE edge of the
     * rounded rectangle. With a Light, every piece is brightened or dimmed by the direction of the edge.
     */
    static void ring(Sink s, int x, int y, int w, int h, int r, float t, int argb, Light light) {
        ring(s, x, y, w, h, r, t, argb, light, 0);
    }

    static void ring(Sink s, int x, int y, int w, int h, int r, float t, int argb, Light light, int mode) {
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

        if (light == null) {
            int[] runs = corner(RING, r, t, true, mode).merged;
            for (int i = 0; i < runs.length; i += 5) {
                int r0 = runs[i];
                int r1 = runs[i + 1];
                int x0 = runs[i + 2];
                int x1 = runs[i + 3];
                int c = runs[i + 4] == 255 ? argb : scaleAlpha(argb, runs[i + 4] / 255f);
                if ((c >>> 24) == 0) {
                    continue;
                }
                s.fill(x + x0, y + r0, x + x1, y + r1, c);
                s.fill(x + w - x1, y + r0, x + w - x0, y + r1, c);
                s.fill(x + x0, y + h - r1, x + x1, y + h - r0, c);
                s.fill(x + w - x1, y + h - r1, x + w - x0, y + h - r0, c);
            }
            return;
        }

        int[] lp = lit(r, t, mode).lit;
        for (int i = 0; i < lp.length; i += 6) {
            int r0 = lp[i];
            int r1 = lp[i + 1];
            int x0 = lp[i + 2];
            int x1 = lp[i + 3];
            float a = lp[i + 4] / 255f;
            float nx = BNX[lp[i + 5]];
            float ny = BNY[lp[i + 5]];
            for (int q = 0; q < 4; q++) {
                boolean fx = (q & 1) != 0;
                boolean fy = (q & 2) != 0;
                int c = scaleAlpha(argb, a * Math.min(1f, light.at(fx ? -nx : nx, fy ? -ny : ny)));
                if ((c >>> 24) == 0) {
                    continue;
                }
                s.fill(fx ? x + w - x1 : x + x0, fy ? y + h - r1 : y + r0,
                        fx ? x + w - x0 : x + x1, fy ? y + h - r0 : y + r1, c);
            }
        }
    }

    /**
     * Soft drop shadow OUTSIDE the shape (the glass above it stays clean): a few rings that fade
     * out exponentially, like the shadow of ReGlass (exp(-distance / expand)).
     */
    static void shadow(Sink s, int x, int y, int w, int h, int r, int spread, float strength, int rgb) {
        shadow(s, x, y, w, h, r, spread, strength, rgb, false);
    }

    /**
     * With cheap = true the shadow is drawn without any anti-aliasing on a coarser grid (up to 4x4 px):
     * a soft, low-opacity shadow hides the steps, and it needs far fewer rectangles.
     */
    static void shadow(Sink s, int x, int y, int w, int h, int r, int spread, float strength, int rgb, boolean cheap) {
        if (spread <= 0 || strength <= 0f) {
            return;
        }
        final int steps = 5;
        final int d = Math.max(1, Math.round(spread / (float) steps));

        // A soft, translucent shadow does not need single-pixel precision: wide shadows are drawn on a
        // grid of 2x2 (or 3x3 for very wide ones) physical pixels (the band edges move by at most one pixel), which cuts the number
        // of rectangles. The shadow is the most expensive thing in the menu. The inner edge is snapped
        // inward, so it always stays hidden under the shape.
        final int q = (cheap && d >= 4) ? Math.max(2, Math.min(4, d / 3)) : (d >= 8 ? 3 : (d >= 4 ? 2 : 1));
        final int mode = (cheap && d >= 4) ? HARD : 0;
        int bx = x;
        int by = y;
        int bw = w;
        int bh = h;
        int br = r;
        Sink out = s;
        if (q > 1) {
            int x0 = Math.floorDiv(x + q - 1, q);
            int y0 = Math.floorDiv(y + q - 1, q);
            int x1 = Math.floorDiv(x + w, q);
            int y1 = Math.floorDiv(y + h, q);
            if (x1 <= x0 || y1 <= y0) {
                return;
            }
            bx = x0;
            by = y0;
            bw = x1 - x0;
            bh = y1 - y0;
            br = Math.round(r / (float) q);
            out = (ax, ay, cx, cy, c) -> s.fill(ax * q, ay * q, cx * q, cy * q, c);
        }

        int prev = 0; // inner edge of the band, in grid units
        for (int k = 0; k < steps; k++) {
            int e = Math.round((k + 1) * d / (float) q);
            int thick = e - prev;
            prev = e;
            float a = strength * (float) Math.exp(-(k + 0.5f) * d / (0.5f * spread));
            int c = scaleAlpha((255 << 24) | (rgb & 0x00FFFFFF), a);
            if ((c >>> 24) == 0 || thick <= 0) {
                continue;
            }
            ring(out, bx - e, by - e, bw + 2 * e, bh + 2 * e, br + e, thick, c, null, mode);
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
