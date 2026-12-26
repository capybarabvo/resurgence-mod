package com.resurgence.client;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class ProfilesTest {
    /** What is the same in every profile. A new setting has to be in one of the two lists. */
    private static final List<String> SHARED = List.of("theme", "smoothFont", "menuAnimation", "glass", "savedColors", "rainbowSeconds", "hudSnap",
            "hudGrid", "hudKeepKey", "sky", "cosmetic", "cape", "streamer", "tournament", "local", "death", "title",
            "crosshairPresets", "shieldImage", "styles", "texture", "darkMode", "autoGg", "flashback", "self", "host");

    @Test
    void everySettingIsInOneOfTheLists() {
        var open = new TreeSet<String>();
        for (Field f : Config.class.getFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && Profiles.covers(f.getName()) == SHARED.stream().anyMatch(f.getName()::startsWith)) {
                open.add(f.getName());
            }
        }
        assertEquals(new TreeSet<String>(), open);
        for (String p : Profiles.PREFIXES) {
            assertTrue(List.of(Config.class.getFields()).stream().anyMatch(f -> f.getName().startsWith(p)), p);
        }
    }

    @Test
    void onlyThePartIsTakenOver() {
        Config c = Config.get();
        JsonObject kept = Config.part(Profiles::covers);
        assertTrue(kept.has("zoomEnabled") && !kept.has("theme"));
        boolean fps = c.fpsEnabled;
        String theme = c.theme;
        c.fpsEnabled = !fps;
        c.hudScales.put("test", 150);
        c.theme = "other";
        kept.addProperty("theme", "third");
        kept.addProperty("lowFireOffset", 1_000_000);
        Config.apply(kept, Profiles::covers);
        assertSame(c, Config.get());
        assertEquals(fps, c.fpsEnabled);
        assertFalse(c.hudScales.containsKey("test"));
        assertEquals("other", c.theme);
        assertTrue(c.lowFireOffset < 1000, "out of its range");
        JsonObject broken = new JsonObject();
        broken.addProperty("fpsX", "nonsense");
        Config.apply(broken, Profiles::covers);
        assertEquals(fps, c.fpsEnabled);
        c.theme = theme;
    }

    @Test
    void names() {
        assertEquals("a b", Profiles.clean("  a \n b\u00a7 "));
        assertEquals(Profiles.NAME_LENGTH, Profiles.clean("x".repeat(80)).length());
    }
}
