package com.resurgence.client.modules;

import com.resurgence.client.Config;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HitboxesTest {
    @Test
    void vanishingAndFading() {
        HitboxStyle s = new HitboxStyle();
        assertEquals(1f, Hitboxes.opacity(s, 0.5));
        s.vanish = true;
        assertEquals(0f, Hitboxes.opacity(s, 4.9));
        assertEquals(1f, Hitboxes.opacity(s, 5.1));
        s.vanishFade = true;
        assertEquals(0.5f, Hitboxes.opacity(s, 6.5), 1e-6);
        assertEquals(1f, Hitboxes.opacity(s, 20));
    }

    @Test
    void linesGetThinnerFarAway() {
        HitboxStyle s = new HitboxStyle();
        assertEquals(2.5f, Hitboxes.lineWidth(s, 3), 1e-6);
        assertEquals(1.25f, Hitboxes.lineWidth(s, 10), 1e-6);
        assertEquals(1f, Hitboxes.lineWidth(s, 100), 1e-6);
        s.lineWidth = 5;
        assertEquals(0.5f, Hitboxes.lineWidth(s, 100), 1e-6);
    }

    @Test
    void ownStylesStartAsACopyOfTheDefault() {
        Config c = Config.get();
        c.hitboxStyles = Hitboxes.defaults();
        c.hitboxStyles[0].lineColor = 5;
        assertSame(c.hitboxStyles[0], Hitboxes.style(1));
        Hitboxes.edit(1).fill = true;
        assertEquals(5, Hitboxes.style(1).lineColor);
        assertTrue(Hitboxes.style(1).fill);
        assertFalse(Hitboxes.style(2).fill);
        c.hitboxStyles[0].show = false;
        assertTrue(Hitboxes.shown(1));
        assertFalse(Hitboxes.shown(2));
        c.hitboxStyles = Hitboxes.defaults();
    }

    @Test
    void brokenConfigIsRepaired() {
        assertEquals(Hitboxes.KINDS.length, Hitboxes.repaired(null).length);
        HitboxStyle bad = new HitboxStyle();
        bad.lineColor = 99;
        bad.vanishDistance = -4;
        HitboxStyle[] s = Hitboxes.repaired(new HitboxStyle[] {null, bad});
        assertEquals(com.resurgence.client.Colors.RAINBOW, s[1].lineColor);
        assertEquals(1, s[1].vanishDistance);
        assertEquals(Hitboxes.KINDS.length, s.length);
    }
}
