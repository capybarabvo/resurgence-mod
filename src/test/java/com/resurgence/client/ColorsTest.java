package com.resurgence.client;

import com.resurgence.client.hud.CrosshairShape;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ColorsTest {
    @Test
    void oldSettingsStayTheSameColor() {
        for (int i = 0; i < CrosshairShape.COLORS.length; i++) {
            assertEquals(i, Colors.repaired(i));
            assertEquals(CrosshairShape.COLORS[i], Colors.argb(i));
            assertEquals(CrosshairShape.COLOR_NAMES[i], Colors.name(i));
            assertEquals(i, Colors.of(CrosshairShape.COLORS[i]));
        }
        assertEquals(9, Colors.RAINBOW); // what the hitboxes and shields stored for it
        assertEquals("Rainbow", Colors.name(9));
        assertEquals(9, Colors.repaired(123));
    }

    @Test
    void anyColorCanBeStored() {
        for (int rgb = 0; rgb <= 0xFFFFFF; rgb += 4099) {
            int v = Colors.of(rgb);
            assertEquals(rgb | 0xFF000000, Colors.argb(v));
            assertEquals(v, Colors.repaired(v));
            assertNotEquals(Colors.NONE, v);
            assertEquals(rgb | 0xFF000000, Colors.parse(Colors.hex(rgb)));
        }
        assertEquals("#12AB34", Colors.name(Colors.of(0x12AB34)));
    }

    @Test
    void text() {
        assertEquals(0xFFFF0080, Colors.parse("255, 0, 128"));
        assertEquals(0xFFFF0080, Colors.parse("255 0 128"));
        assertEquals(0xFFFF0080, Colors.parse(" ff0080 "));
        assertEquals(0xFFFFAA00, Colors.parse("#fa0"));
        for (String bad : new String[]{"", "#", "256, 0, 0", "1, 2", "#12345", "zzzzzz", "#FF00FF00"}) {
            assertEquals(Colors.NONE, Colors.parse(bad), bad);
        }
    }

    @Test
    void rainbowGoesRoundInTheChosenTime() {
        assertEquals(Colors.rainbow(0, 4), Colors.rainbow(4000, 4));
        assertEquals(Colors.rainbow(1000, 4), Colors.rainbow(2000, 8));
        assertNotEquals(Colors.rainbow(0, 4), Colors.rainbow(2000, 4));
    }
}
