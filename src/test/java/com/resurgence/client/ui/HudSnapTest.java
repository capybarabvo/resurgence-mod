package com.resurgence.client.ui;

import com.resurgence.client.ui.HudSnap.Box;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudSnapTest {
    private static final int W = 400;
    private static final int H = 200;

    private static HudSnap.Result snap(int x, int y, Box... others) {
        return HudSnap.snap(new Box(x, y, 50, 20), List.of(others), W, H, true, false);
    }

    @Test
    void middleAndEdgesOfTheScreen() {
        HudSnap.Result r = snap(178, 87);
        assertEquals(175, r.x());
        assertEquals(90, r.y());
        assertEquals(List.of(new HudSnap.Guide(true, 200, 0, H), new HudSnap.Guide(false, 100, 0, W)), r.guides());
        assertEquals(8, snap(10, 50).x());
        assertEquals(0, snap(2, 50).x());
        assertEquals(342, snap(340, 50).x());
        assertEquals(350, snap(349, 50).x());
    }

    @Test
    void nothingCloseNothingMoves() {
        HudSnap.Result r = snap(100, 50);
        assertEquals(100, r.x());
        assertEquals(50, r.y());
        assertTrue(r.guides().isEmpty());
    }

    @Test
    void otherModules() {
        Box other = new Box(100, 40, 80, 20);
        HudSnap.Result r = snap(102, 63, other); // under it: same left side, the usual gap
        assertEquals(100, r.x());
        assertEquals(65, r.y());
        assertEquals(new HudSnap.Guide(true, 100, 40, 85), r.guides().getFirst());
        assertEquals(130, snap(132, 120, other).x()); // right sides
        assertEquals(115, snap(117, 120, other).x()); // middles
        assertEquals(185, snap(187, 45, other).x()); // next to it, with a gap
        assertEquals(180, snap(181, 45, other).x()); // and without
        assertEquals(187, snap(187, 120, other).x()); // not when it is somewhere else
    }

    @Test
    void grid() {
        HudSnap.Result r = HudSnap.snap(new Box(104, 57, 50, 20), List.of(), W, H, false, true);
        assertEquals(100, r.x());
        assertEquals(60, r.y());
        r = HudSnap.snap(new Box(349, 179, 50, 20), List.of(), W, H, false, true);
        assertEquals(350, r.x());
        assertEquals(180, r.y());
    }

    @Test
    void aligning() {
        assertArrayEquals(new int[]{8}, HudSnap.align(new int[]{77}, new int[]{50}, W, 0));
        assertArrayEquals(new int[]{175}, HudSnap.align(new int[]{77}, new int[]{50}, W, 1));
        assertArrayEquals(new int[]{342}, HudSnap.align(new int[]{77}, new int[]{50}, W, 2));
        int[] at = {20, 60, 40};
        int[] size = {50, 20, 100};
        assertArrayEquals(new int[]{20, 20, 20}, HudSnap.align(at, size, W, 0));
        assertArrayEquals(new int[]{55, 70, 30}, HudSnap.align(at, size, W, 1));
        assertArrayEquals(new int[]{90, 120, 40}, HudSnap.align(at, size, W, 2));
    }

    @Test
    void spreading() {
        assertArrayEquals(new int[]{100, 0, 48}, HudSnap.spread(new int[]{100, 0, 20}, new int[]{20, 20, 24}));
        // no room: one after the other
        assertArrayEquals(new int[]{0, 25, 50}, HudSnap.spread(new int[]{0, 4, 8}, new int[]{20, 20, 20}));
    }

    @Test
    void resizing() {
        assertEquals(200, HudSnap.resize(100, 50, 20, 50, 20));
        assertEquals(50, HudSnap.resize(100, 50, 20, -25, -10));
        assertEquals(150, HudSnap.resize(100, 50, 20, 0, 35));
        assertEquals(100, HudSnap.resize(100, 50, 20, 1, 1));
        assertEquals(100, HudSnap.resize(200, 100, 40, -50, -21));
    }
}
