package com.resurgence.client.hud;

/**
 * Keeps a module in a sensible shape: big enough to read, and never with much more room than its content fills. No game code.
 */
final class HudLimit {
    private HudLimit() {}

    /** How big the content is in a box. Never smaller in a bigger box, but for a few percent. */
    interface Content {
        float scale(float w, float h);
    }

    /** @param wide,high whether that side was held back */
    record Fit(int w, int h, boolean wide, boolean high) {}

    /** So many times as long as the content needs. */
    static final float ROOM = 1.5f;
    private static final int HUGE = 4000;

    /** @param roomX,roomY how much longer than its content each side may be */
    static Fit fit(Content c, int w, int h, float least, float roomX, float roomY) {
        int wantW = w;
        int wantH = h;
        h = Math.max(h, smallest(k -> c.scale(HUGE, k) >= least, HUGE));
        int high = h;
        w = Math.max(w, smallest(k -> c.scale(k, high) >= least, HUGE));
        w = Math.min(w, longest(needed(c, w, h, true), roomX));
        h = Math.min(h, longest(needed(c, w, h, false), roomY));
        return new Fit(w, h, w != wantW, h != wantH);
    }

    /** How many times longer than its content the box is; the normal shape is always allowed. */
    static float room(Content c, int w, int h, boolean across) {
        return (across ? w : h) / (float) needed(c, w, h, across);
    }

    private static int longest(int needed, float room) {
        return Math.round(needed * room);
    }

    /** The shortest side that shows the content (nearly) as big. */
    private static int needed(Content c, int w, int h, boolean across) {
        float enough = c.scale(w, h) * 0.95f;
        return across ? smallest(k -> c.scale(k, h) >= enough, w) : smallest(k -> c.scale(w, k) >= enough, h);
    }

    private static int smallest(java.util.function.IntPredicate good, int most) {
        int low = 1;
        int high = most; // this one is good
        while (low < high) {
            int middle = (low + high) / 2;
            if (good.test(middle)) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        return high;
    }
}
