package com.resurgence.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudGridTest {
    private static final HudGrid.Space SPACE = new HudGrid.Space(4, 4, 6, 2);
    /** An item with a number beside it, or under it. */
    private static final int[][] TILES = {{44, 16}, {24, 26}};

    @Test
    void normalShapeIsAsBigAsItsTiles() {
        HudGrid g = HudGrid.fixed(8, 1, TILES, 0, SPACE, 1.5f);
        assertEquals(52, g.w());
        assertEquals(8 + 8 * 18 - 2, g.h());
        assertEquals(78, g.width(8));
        assertEquals(4, g.x(3));
        assertEquals(4 + 3 * 18, g.y(3));
        assertEquals(Math.round((8 + 3 * 18 - 2) * 1.5f), g.height(3)); // only three of them there
    }

    @Test
    void theShapeDecidesTheColumns() {
        assertEquals(1, HudGrid.best(8, TILES, SPACE, 52, 150).cols());
        assertEquals(8, HudGrid.best(8, TILES, SPACE, 400, 24).cols());
        assertEquals(2, HudGrid.best(8, TILES, SPACE, 102, 78).cols());
        assertEquals(0, HudGrid.best(1, TILES, SPACE, 60, 20).tile()); // low: side by side
        assertEquals(1, HudGrid.best(1, TILES, SPACE, 30, 60).tile()); // narrow and high: under each other
        assertEquals(9, HudGrid.best(27, new int[][]{{18, 18}}, new HudGrid.Space(4, 4, 0, 0), 170, 62).cols());
        assertEquals(3, HudGrid.best(27, new int[][]{{18, 18}}, new HudGrid.Space(4, 4, 0, 0), 62, 170).cols());
    }

    /** Whatever the box: everything is inside, nothing overlaps, and the box is filled exactly. */
    @Test
    void anyShapeHoldsEverything() {
        for (int count = 1; count <= 9; count++) {
            for (int w = 20; w <= 400; w += 19) {
                for (int h = 12; h <= 240; h += 17) {
                    HudGrid g = HudGrid.best(count, TILES, SPACE, w, h);
                    String what = count + " in " + w + " x " + h;
                    assertEquals(w, g.width(count), what);
                    assertEquals(h, g.height(count), what);
                    assertTrue(g.cellW() >= g.tileW() - 0.01f && g.cellH() >= g.tileH() - 0.01f, what);
                    for (int i = 0; i < count; i++) {
                        assertTrue(g.x(i) >= 3.99f && g.x(i) + g.tileW() <= g.w() - 3.99f, what);
                        assertTrue(g.y(i) >= 3.99f && g.y(i) + g.tileH() <= g.h() - 3.99f, what);
                    }
                }
            }
        }
    }
}
