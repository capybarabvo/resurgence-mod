package com.resurgence.client.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TweaksMathTest {
    @Test
    void fullbrightGoesFromVanillaToFullLight() {
        assertEquals(0.1f, Tweaks.brighten(0.1f, 1), 1e-6);
        assertEquals(1f, Tweaks.brighten(0.1f, 15), 1e-6);
        assertEquals(0.125f, Tweaks.brighten(0f, 8), 1e-6);
    }

    @Test
    void reachUsesAPointInEveryLanguage() {
        assertEquals("2.97", ReachDisplay.format(2.9666, 2));
        assertEquals("3", ReachDisplay.format(2.9666, 0));
    }
}
