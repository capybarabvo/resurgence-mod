package com.resurgence.client.zoom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoomTest {
    @ParameterizedTest
    @EnumSource(TransitionType.class)
    void curvesGoFromZeroToOneWithoutJumps(TransitionType type) {
        assertEquals(0.0, type.apply(0.0), 1e-9);
        assertEquals(1.0, type.apply(1.0), 1e-9);
        double previous = 0.0;
        for (int i = 1; i <= 1000; i++) {
            double value = type.apply(i / 1000.0);
            assertTrue(value >= previous - 1e-9, type + " goes back at " + i);
            assertTrue(value - previous < 0.02, type + " jumps at " + i);
            previous = value;
        }
    }

    @ParameterizedTest
    @EnumSource(TransitionType.class)
    void inverseUndoesApply(TransitionType type) {
        if (!type.hasInverse()) {
            return;
        }
        for (int i = 0; i <= 100; i++) {
            assertEquals(i / 100.0, type.inverse(type.apply(i / 100.0)), 1e-6, type.name());
        }
    }

    @ParameterizedTest
    @EnumSource(TransitionType.class)
    void zoomReachesItsTargetAndComesBack(TransitionType type) {
        ZoomHelper zoom = ZoomHelper.regular(() -> type, () -> type, () -> 1.0, () -> 0.5, () -> 4, () -> 150, () -> 10, () -> 70);
        for (int i = 0; i < 40; i++) {
            zoom.tick(true, 0);
        }
        assertEquals(4.0, zoom.getZoomDivisor(1f), 1e-6);
        for (int i = 0; i < 40; i++) {
            zoom.tick(false, 0);
        }
        assertEquals(1.0, zoom.getZoomDivisor(1f), 1e-6);
    }

    @Test
    void zeroSecondsMeansInstant() {
        ZoomHelper zoom = ZoomHelper.secondary(() -> 0.0, () -> 0.0, () -> 4);
        zoom.tick(true, 0);
        assertEquals(4.0, zoom.getZoomDivisor(0.5f), 1e-6);
    }
}
