package com.resurgence.client.hud;

import com.resurgence.client.Config;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MediaLayoutTest {
    @Test
    void threeArrangements() {
        Config c = new Config();
        MediaLayout card = MediaLayout.of(c, 160, 52);
        assertEquals(1f, card.scale());
        assertFalse(card.centered());
        assertEquals(35, card.buttonY());
        assertTrue(MediaLayout.of(c, 70, 160).centered()); // narrow and high
        MediaLayout strip = MediaLayout.of(c, 300, 37); // long and low: the buttons beside the text
        assertTrue(strip.buttonY() < strip.barY() && strip.buttonX(0) > strip.textX() + strip.textW());
    }

    @Test
    void everythingIsInside() {
        Config c = new Config();
        for (boolean bar : new boolean[]{true, false}) {
            c.mediaProgress = bar;
            for (int w = 40; w <= 400; w += 13) {
                for (int h = 20; h <= 240; h += 11) {
                    MediaLayout l = MediaLayout.of(c, w, h);
                    String what = w + " x " + h + " " + l;
                    float iw = w / l.scale() + 0.51f;
                    float ih = h / l.scale() + 0.51f;
                    assertTrue(l.iconX() >= 0 && l.iconY() >= 0 && l.iconX() + 20 <= iw, what);
                    assertTrue(l.textW() > 30 && l.textX() + l.textW() <= iw, what);
                    assertTrue(l.buttonsX() >= 0 && l.buttonX(2) + MediaLayout.BUTTON <= iw && l.buttonY() + MediaLayout.BUTTON <= ih, what);
                    if (bar) {
                        assertTrue(l.barX() + l.barW() <= iw && l.barY() + 2 <= ih, what);
                        assertTrue(l.barY() >= l.textY() + 19 , what);
                    }
                }
            }
        }
    }
}
