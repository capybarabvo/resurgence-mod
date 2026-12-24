package com.resurgence.client.styles;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StylesTest {
    @Test
    void everyBundledStyleIsInOneCategoryAndComplete() throws Exception {
        Set<String> seen = new HashSet<>();
        for (StyleCategory c : StyleCategory.values()) {
            for (Styles.Style s : Styles.bundled(c)) {
                String id = s.id().substring("bauloo:".length());
                assertTrue(seen.add(id), id);
                List<String> files = Styles.index().get(id);
                assertTrue(files.stream().anyMatch(f -> f.endsWith(".png")), id);
                assertEquals(files.size(), Styles.files(c, s.id()).size(), id); // throws if one is missing
                assertEquals(s.name(), Styles.name(s.id()));
            }
        }
        assertEquals(Styles.index().keySet(), seen);
        assertEquals(97, seen.size());
    }

    @Test
    void categoriesDoNotShareFiles() {
        Set<String> seen = new HashSet<>();
        List<String> twice = new ArrayList<>();
        for (StyleCategory c : StyleCategory.values()) {
            for (String[] names : c.files) {
                if (!seen.add(names[0])) {
                    twice.add(c + " " + names[0]);
                }
            }
        }
        assertEquals(List.of(), twice);
    }

    @Test
    void colorsKeepTransparencyAndShading() {
        assertEquals(12, StyleColors.ALL.size());
        StyleColors.ALL.forEach((id, c) -> {
            for (int alpha : new int[] {0, 0x80, 0xFF}) {
                assertEquals(alpha, c.change().applyAsInt(alpha << 24 | 0x336699) >>> 24, id);
            }
        });
        int red = StyleColors.ALL.get("crimson").change().applyAsInt(0xFF3366CC);
        assertTrue((red >> 16 & 255) > (red >> 8 & 255) && (red >> 16 & 255) > (red & 255));
        assertEquals(0xFF000000, StyleColors.ALL.get("frost").change().applyAsInt(0xFF000000));
        assertEquals(0xFFCC9966, StyleColors.ALL.get("inverted").change().applyAsInt(0xFF336699));
    }

    @Test
    void names() {
        assertEquals("Default", Styles.name(""));
        assertEquals("Frost", Styles.name("color:frost"));
        assertEquals("Missing style", Styles.name("bauloo:gone"));
        assertEquals("My Pack 32x", Styles.name("pack:file/\u00A7bMy Pack 32x.zip"));
        assertNotNull(Styles.name("something else"));
    }
}
