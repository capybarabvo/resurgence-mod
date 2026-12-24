package com.resurgence.client.modules;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InfoModulesTest {
    private static final int ME = 1;
    private static final int FOE = 2;
    private static final int OTHER = 3;

    @Test
    void comboCountsLandedHitsUntilYouAreHit() {
        Combo.clear();
        for (int i = 0; i < 3; i++) {
            Combo.attacked(FOE, 1000 + i * 500);
            Combo.damaged(ME, FOE, ME, false, 1050 + i * 500);
        }
        Combo.attacked(FOE, 2300); // a click without damage
        assertEquals(3, Combo.count(2300, 3));
        Combo.damaged(ME, OTHER, ME, false, 2300); // sweeping attack
        Combo.damaged(ME, FOE, OTHER, false, 2300); // hit by somebody else
        Combo.damaged(ME, ME, -1, false, 2300); // fall damage
        assertEquals(3, Combo.count(2300, 3));
        assertEquals(0, Combo.count(5100, 3));
        assertEquals(3, Combo.count(5100, 0));
        Combo.damaged(ME, ME, FOE, false, 2400);
        assertEquals(0, Combo.count(2400, 3));
    }

    @Test
    void comboStartsAgainOnAnotherTargetAndWorksWithoutAKnownSource() {
        Combo.clear();
        Combo.attacked(FOE, 1000);
        Combo.damaged(ME, FOE, -1, true, 1050);
        assertEquals(1, Combo.count(1050, 3));
        Combo.damaged(ME, FOE, -1, true, 2500); // no click of yours near it
        assertEquals(1, Combo.count(2500, 3));
        Combo.attacked(OTHER, 2600);
        assertEquals(0, Combo.count(2600, 3));
    }

    @Test
    void speedIsAveragedAndIgnoresTeleports() {
        Motion.clear();
        for (int i = 0; i < 6; i++) {
            Motion.moved(new Vec3(i * 0.3, i * 0.4, 0));
        }
        assertEquals(6.0, Motion.speed(false), 1e-6);
        assertEquals(10.0, Motion.speed(true), 1e-6);
        for (int i = 0; i < 5; i++) {
            Motion.moved(new Vec3(5000, 0, 0));
        }
        assertEquals(0.0, Motion.speed(true), 1e-6);
    }

    @Test
    void times() {
        assertEquals("0:00:59", Session.format(59));
        assertEquals("27:46:40", Session.format(100_000));
        assertEquals("09:05", ChatTimestamps.format(LocalTime.of(9, 5, 7), true, false));
        assertEquals("09:05:07 PM", ChatTimestamps.format(LocalTime.of(21, 5, 7), false, true));
    }
}
