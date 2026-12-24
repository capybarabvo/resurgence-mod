package com.resurgence.client.sky;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyLayerTest {
    private static final String FILE = "optifine/sky/world0/sky3.properties";

    private static SkyLayer layer(String... keysAndValues) {
        Properties p = new Properties();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            p.setProperty(keysAndValues[i], keysAndValues[i + 1]);
        }
        return new SkyLayer(FILE, p);
    }

    @Test
    void anEmptyFileIsAFullTurningSky() {
        SkyLayer l = layer();
        assertEquals("optifine/sky/world0/sky3.png", l.source);
        assertEquals(SkyLayer.Blend.ADD, l.blend);
        assertTrue(l.rotate);
        assertEquals(1f, l.fade(0));
        assertEquals(1f, l.fade(18000));
        assertTrue(l.fits("minecraft:plains", 64, 0));
        assertEquals(1f, l.weather(0, 0));
        assertEquals(0f, l.weather(1, 0));
        assertEquals(90f, l.degrees(0.25f, 0), 1e-3f);
    }

    @Test
    void picturesAreFoundWhereverTheyAre() {
        String dir = "optifine/sky/world0/";
        assertEquals("optifine/sky/world0/a.png", SkyLayer.path("./a.png", dir, FILE));
        assertEquals("optifine/sky/world0/a.png", SkyLayer.path("a", dir, FILE));
        assertEquals("optifine/x/a.png", SkyLayer.path("~/x/a.png", dir, FILE));
        assertEquals("optifine/sky/shared/a.png", SkyLayer.path("./../shared/a.png", dir, FILE));
        assertEquals("textures/a.png", SkyLayer.path("assets/minecraft/textures/A.png", dir, FILE));
        assertEquals("textures/a.png", SkyLayer.path("minecraft:textures/a.png", dir, FILE));
    }

    @Test
    void timesStartAtSix() {
        assertEquals(0, SkyLayer.time("6:00"));
        assertEquals(6000, SkyLayer.time("12:00"));
        assertEquals(18000, SkyLayer.time("0:00"));
        assertEquals(23500, SkyLayer.time("05:30"));
        assertEquals(-1, SkyLayer.time("noon"));
        assertEquals(-1, SkyLayer.time(null));
    }

    @Test
    void fadesAcrossMidnight() {
        SkyLayer night = layer("startFadeIn", "18:00", "endFadeIn", "20:00", "startFadeOut", "4:00", "endFadeOut", "6:00");
        assertEquals(0f, night.fade(6000));
        assertEquals(0.5f, night.fade(13000), 1e-3f);
        assertEquals(1f, night.fade(18000));
        assertEquals(1f, night.fade(21000));
        assertEquals(0.5f, night.fade(23000), 1e-3f);
        // Without startFadeOut it goes as fast as it came.
        SkyLayer day = layer("startFadeIn", "6:00", "endFadeIn", "7:00", "endFadeOut", "19:00");
        assertEquals(1f, day.fade(11900));
        assertEquals(0.5f, day.fade(12500), 1e-3f);
        assertEquals(0f, day.fade(14000));
    }

    @Test
    void placesHeightsAndDays() {
        SkyLayer l = layer("biomes", "plains minecraft:desert", "heights", "(-64)-10 100-200", "days", "0 2-3", "daysLoop", "4");
        assertTrue(l.fits("minecraft:plains", -5, 0));
        assertTrue(l.fits("minecraft:desert", 150, 24000 * 6));
        assertFalse(l.fits("minecraft:taiga", -5, 0));
        assertFalse(l.fits("minecraft:plains", 50, 0));
        assertFalse(l.fits("minecraft:plains", -5, 24000));
        SkyLayer not = layer("biomes", "!plains desert");
        assertFalse(not.fits("minecraft:desert", 0, 0));
        assertTrue(not.fits("minecraft:taiga", 0, 0));
        assertArrayEquals(new int[] {-10, -5}, SkyLayer.ranges("-10--5").get(0));
        assertEquals(List.of(), SkyLayer.ranges("low"));
    }

    @Test
    void nonsenseCountsAsNotWritten() {
        SkyLayer l = layer("speed", "fast", "blend", "glow", "axis", "0 0 0", "transition", "NaN", "daysLoop", "0", "startFadeIn", "7:00");
        assertEquals(1f, l.speed);
        assertEquals(SkyLayer.Blend.ADD, l.blend);
        assertArrayEquals(new float[] {0f, 0f, 1f}, l.axis);
        assertEquals(1f, l.transition);
        assertEquals(1f, l.fade(12345));
        assertTrue(l.fits("", 0, 5));
        assertEquals(0f, layer("rotate", "false").degrees(0.5f, 0));
    }

    @Test
    void weatherIsShared() {
        SkyLayer l = layer("weather", "rain thunder");
        assertEquals(0f, l.weather(0, 0));
        assertEquals(1f, l.weather(1, 0.4f), 1e-5f);
        assertEquals(0.6f, layer("weather", "rain").weather(1, 0.4f), 1e-5f);
    }

    @Test
    void presetsHaveNamesOfTheirOwn() {
        Set<String> ids = new HashSet<>();
        for (SkyPreset p : SkyPreset.values()) {
            assertTrue(ids.add(p.id()));
            assertEquals(p, SkyPreset.byId(p.id()));
        }
        assertNull(SkyPreset.byId(""));
        assertNull(SkyPreset.byId(PackSkies.ACTIVE));
    }
}
