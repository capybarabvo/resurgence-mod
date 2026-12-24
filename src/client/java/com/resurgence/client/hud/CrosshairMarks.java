package com.resurgence.client.hud;

/** The marks around the crosshair while something is in reach. Rectangles {x0, y0, x1, y1} around the middle. */
public final class CrosshairMarks {
    private CrosshairMarks() {}

    public static final String[] KINDS = {"None", "Corners", "Arrows", "Ticks", "Line below"};

    /**
     * @param away first free pixel next to the crosshair, from the middle
     * @param u    thickness of a line in pixels
     */
    public static int[] rects(int kind, int away, int u) {
        int a = away + 2 * u;
        int l = 4 * u;
        return switch (kind) {
            case 1 -> { // four L, open to the middle
                int o = a + u;
                yield new int[] {
                        -o, -o, -o + l, -o + u, -o, -o + u, -o + u, -o + l,
                        o - l, -o, o, -o + u, o - u, -o + u, o, -o + l,
                        -o, o - u, -o + l, o, -o, o - l, -o + u, o - u,
                        o - l, o - u, o, o, o - u, o - l, o, o - u};
            }
            case 2 -> { // four triangles that point to the middle
                int[] out = new int[4 * 4 * 3];
                int n = 0;
                for (int i = 0; i < 3; i++) {
                    int near = a + i * u, far = near + u, wide = (i + 1) * u;
                    n = put(out, n, -wide, -far, wide, -near);
                    n = put(out, n, -wide, near, wide, far);
                    n = put(out, n, -far, -wide, -near, wide);
                    n = put(out, n, near, -wide, far, wide);
                }
                yield out;
            }
            case 3 -> { // four slanted lines, like a hit marker
                int[] out = new int[4 * 4 * 4];
                int n = 0;
                int from = Math.max(2 * u, a * 7 / 10);
                for (int i = 0; i < 4; i++) {
                    int p = from + i * u, q = p + u;
                    n = put(out, n, p, p, q, q);
                    n = put(out, n, -q, p, -p, q);
                    n = put(out, n, p, -q, q, -p);
                    n = put(out, n, -q, -q, -p, -p);
                }
                yield out;
            }
            case 4 -> new int[] {-3 * l / 2, a, 3 * l / 2, a + u};
            default -> new int[0];
        };
    }

    private static int put(int[] out, int n, int x0, int y0, int x1, int y1) {
        out[n] = x0;
        out[n + 1] = y0;
        out[n + 2] = x1;
        out[n + 3] = y1;
        return n + 4;
    }

    /** The farthest edge of rectangles that are {@code step} numbers apart. */
    static int extent(int[] rects, int step) {
        int most = 0;
        for (int i = 0; i < rects.length; i += step) {
            for (int k = 0; k < 4; k++) {
                most = Math.max(most, Math.abs(rects[i + k]));
            }
        }
        return most;
    }
}
