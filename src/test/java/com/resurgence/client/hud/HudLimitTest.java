package com.resurgence.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudLimitTest {
    /** "FPS 000": 50 x 17 in one line, or 30 x 27 under each other. */
    private static final HudLimit.Content FPS = (w, h) -> Math.max(Math.min(w / 50, h / 17), Math.min(w / 30, h / 27));

    private static HudLimit.Fit fit(int w, int h) {
        return HudLimit.fit(FPS, w, h, 0.5f, 1.5f, 1.5f);
    }

    @Test
    void goodShapesAreLeftAlone() {
        for (int[] s : new int[][]{{50, 17}, {30, 27}, {30, 36}, {68, 17}, {100, 34}, {25, 9}}) {
            assertEquals(new HudLimit.Fit(s[0], s[1], false, false), fit(s[0], s[1]));
        }
    }

    @Test
    void strangeOnesStop() {
        HudLimit.Fit high = fit(30, 200);
        assertTrue(high.high() && !high.wide() && high.w() == 30 && high.h() >= 36 && high.h() <= 41);
        assertEquals(high, fit(30, 100)); // however far the mouse is
        HudLimit.Fit wide = fit(300, 17);
        assertTrue(wide.wide() && !wide.high() && wide.h() == 17 && wide.w() >= 68 && wide.w() <= 75);
    }

    @Test
    void neverTooSmallToRead() {
        for (int w = 1; w < 120; w += 7) {
            for (int h = 1; h < 120; h += 5) {
                HudLimit.Fit f = fit(w, h);
                assertTrue(FPS.scale(f.w(), f.h()) >= 0.5f, w + " x " + h + " " + f);
            }
        }
    }

    @Test
    void theNormalShapeMayHaveMoreRoom() {
        HudLimit.Content media = (w, h) -> Math.min(w / 100, h / 50);
        float room = HudLimit.room(media, 200, 50, true);
        assertTrue(room >= 2f);
        assertFalse(HudLimit.fit(media, 200, 50, 0.5f, room * 1.2f, 1.5f).wide());
    }
}
