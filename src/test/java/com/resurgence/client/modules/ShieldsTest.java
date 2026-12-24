package com.resurgence.client.modules;

import com.resurgence.client.Config;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ShieldsTest {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF4ADE80;
    private static final int RED = 0xFFFF4D4D;

    @Test
    void colorFollowsTheState() {
        Config c = new Config();
        assertEquals(GREEN, ShieldStatus.color(c, 0f, false, false));
        assertEquals(GREEN, ShieldStatus.color(c, 0f, true, true), "raising and blocking have no color of their own at first");
        assertEquals(RED, ShieldStatus.color(c, 1f, false, false));
        assertEquals(RED, ShieldStatus.color(c, 0.1f, false, false));
        c.shieldStatusRaising = c.shieldStatusBlocking = true;
        c.shieldStatusRaisingColor = 4;
        c.shieldStatusBlockingColor = 3;
        assertEquals(0xFFFACC15, ShieldStatus.color(c, 0f, true, false));
        assertEquals(0xFF22D3EE, ShieldStatus.color(c, 0f, true, true));
        c.shieldStatusReady = c.shieldStatusDisabled = false;
        assertEquals(WHITE, ShieldStatus.color(c, 0f, false, false));
        assertEquals(WHITE, ShieldStatus.color(c, 1f, false, false));
    }

    @Test
    void fadeGoesFromDisabledToReady() {
        Config c = new Config();
        c.shieldStatusFade = true;
        assertEquals(RED, ShieldStatus.color(c, 1f, false, false));
        int half = ShieldStatus.color(c, 0.5f, false, false);
        assertNotEquals(RED, half);
        assertNotEquals(GREEN, half);
        assertEquals((0xFF + 0x4A) / 2f, half >> 16 & 0xFF, 1f);
    }

    @Test
    void shieldGlidesUpAndDown() {
        long ms = 1_000_000L;
        long t = System.nanoTime();
        SideShield.advance(0, false, 100, t - 1000 * ms);
        assertEquals(0f, SideShield.advance(0, false, 100, t));
        assertEquals(0.25f, SideShield.advance(0, true, 100, t += 25 * ms), 0.001f);
        assertEquals(0.75f, SideShield.advance(0, true, 100, t += 50 * ms), 0.001f);
        assertEquals(0.5f, SideShield.advance(0, false, 100, t += 25 * ms), 0.001f);
        assertEquals(1f, SideShield.advance(0, true, 100, t += 200 * ms));
        assertEquals(0f, SideShield.advance(0, false, 0, t += ms), "not smooth: at once");
        assertEquals(1f, SideShield.advance(0, true, 100, t + 5000 * ms), "it was not on screen");
    }

    @Test
    void pictureIsCutOrFitted() {
        assertEquals(new ShieldImage.Area(5f, 10f, 0.375f, 0f, 0.625f, 1f), ShieldImage.area(200, 100, 5f, 10f, 0, 0.5f, 0.5f));
        assertEquals(new ShieldImage.Area(5f, 10f, 0f, 0.5f, 1f, 1f), ShieldImage.area(100, 400, 5f, 10f, 0, 0f, 1f));
        assertEquals(new ShieldImage.Area(5f, 2.5f, 0f, 0f, 1f, 1f), ShieldImage.area(200, 100, 5f, 10f, 1, 0f, 0f));
        assertEquals(new ShieldImage.Area(2.5f, 10f, 0f, 0f, 1f, 1f), ShieldImage.area(100, 400, 5f, 10f, 1, 0f, 0f));
        assertEquals(new ShieldImage.Area(5f, 10f, 0f, 0f, 1f, 1f), ShieldImage.area(200, 100, 5f, 10f, 2, 0f, 0f));
    }
}
