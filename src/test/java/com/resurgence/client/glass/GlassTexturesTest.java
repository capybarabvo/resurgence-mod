package com.resurgence.client.glass;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlassTexturesTest {
    private static final int W = 256;

    /** A plate with border, a slot, an arrow and nothing around it. */
    private static int[] container() {
        int[] p = new int[W * W];
        fill(p, 0, 0, 100, 80, 0xFF000000);
        fill(p, 1, 1, 98, 78, 0xFFFFFFFF);
        fill(p, 3, 3, 94, 74, 0xFFC6C6C6);
        fill(p, 20, 20, 18, 18, 0xFF373737);
        fill(p, 21, 21, 17, 17, 0xFFFFFFFF);
        fill(p, 21, 21, 16, 16, 0xFF8B8B8B);
        fill(p, 60, 20, 10, 10, 0xFFCC2244);
        return p;
    }

    private static void fill(int[] p, int x, int y, int w, int h, int c) {
        for (int i = y; i < y + h; i++) {
            Arrays.fill(p, i * W + x, i * W + x + w, c);
        }
    }

    private static int at(int[] p, int x, int y) {
        return p[y * W + x];
    }

    @Test
    void onlyTheDrawingsStay() {
        for (boolean light : new boolean[] {true, false}) {
            int[] out = GlassTextures.clear(container(), W, W, light);
            assertNotNull(out);
            assertEquals(0, at(out, 0, 40)); // border
            assertEquals(0, at(out, 1, 40)); // bevel
            assertEquals(0, at(out, 50, 60)); // plate
            assertEquals(0, at(out, 200, 200)); // outside
            assertEquals(0xFFCC2244, at(out, 64, 24));
            int slot = at(out, 28, 28) >>> 24;
            assertTrue(slot > 10 && slot < 120, "slot " + slot);
            assertTrue(at(out, 20, 30) >>> 24 > slot || !light);
        }
    }

    @Test
    void aPackWithItsOwnLookIsLeftAlone() {
        int[] p = new int[W * W];
        fill(p, 0, 0, 176, 166, 0xFF202028);
        assertNull(GlassTextures.clear(p, W, W, true));
        assertNull(GlassTextures.clear(new int[W * W], W, W, true));
    }
}
