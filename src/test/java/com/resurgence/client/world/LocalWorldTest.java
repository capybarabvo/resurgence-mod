package com.resurgence.client.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocalWorldTest {
    @Test
    void theHourIsSetAndTheDayStays() {
        assertEquals(3 * 24000 + 6000, LocalWorld.dayTime(3 * 24000 + 17000, 12, 0, 20)); // noon
        assertEquals(18000, LocalWorld.dayTime(5, 0, 0, 20)); // midnight
        assertEquals(0, LocalWorld.dayTime(23999, 6, 0, 20));
    }

    @Test
    void aMovingDayTakesItsMinutes() {
        assertEquals(6000 + 24000, LocalWorld.dayTime(0, 12, 20 * 60_000L, 20));
        assertEquals(6000 + 12000, LocalWorld.dayTime(0, 12, 30_000L, 1));
    }
}
