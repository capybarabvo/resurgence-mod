package com.resurgence.client.hud;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InfoHudTest {
    @Test
    void directions() {
        assertEquals("South", InfoHud.directionText(InfoHud.heading(0f), false));
        assertEquals("West", InfoHud.directionText(InfoHud.heading(90f), false));
        assertEquals("North 0\u00b0", InfoHud.directionText(InfoHud.heading(-180f), true));
        assertEquals("East 90\u00b0", InfoHud.directionText(InfoHud.heading(-90f - 720f), true));
        assertEquals("North 0\u00b0", InfoHud.directionText(359.8f, true));
    }

    @Test
    void minecraftTimeStartsAtSix() {
        assertEquals(LocalTime.of(6, 0), InfoHud.gameTime(0));
        assertEquals(LocalTime.NOON, InfoHud.gameTime(6000));
        assertEquals(LocalTime.MIDNIGHT, InfoHud.gameTime(18000 + 24000 * 9));
    }

    @Test
    void speedUnits() {
        assertEquals("5.6 m/s", InfoHud.speedText(5.612, 0));
        assertEquals("20.2 km/h", InfoHud.speedText(5.612, 1));
    }
}
