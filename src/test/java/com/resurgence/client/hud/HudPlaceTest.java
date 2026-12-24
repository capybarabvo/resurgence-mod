package com.resurgence.client.hud;

import com.resurgence.client.Config;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HudPlaceTest {
    @Test
    void whatIsStoredIsWhereItWas() {
        for (int size : new int[]{17, 50, 131, 240, 300}) {
            for (int at = 0; at <= Math.max(0, 240 - size); at++) {
                assertEquals(at, Hud.fit(Hud.keep(at, size, 240), size, 240), "size " + size);
            }
        }
    }

    @Test
    void staysInPlaceInAnotherWindow() {
        assertEquals(375, Hud.fit(Hud.keep(175, 50, 400), 50, 800)); // in the middle
        assertEquals(742, Hud.fit(Hud.keep(342, 50, 400), 50, 800)); // 8 from the right
        assertEquals(730, Hud.fit(Hud.keep(342, 50, 400), 62, 800)); // also when it gets wider
        assertEquals(20, Hud.fit(Hud.keep(20, 50, 400), 50, 800));
        assertEquals(350, Hud.fit(Config.FAR, 50, 400));
        assertEquals(350, Hud.fit(900, 50, 400)); // saved in a much bigger window
    }
}
