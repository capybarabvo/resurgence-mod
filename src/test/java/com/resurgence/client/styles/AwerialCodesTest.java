package com.resurgence.client.styles;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AwerialCodesTest {
    @Test
    void shortCodes() {
        AwerialCodes.Setup s = AwerialCodes.decode(AwerialCodes.READY_MADE.get("Awerial's Setup"));
        assertEquals(65297, s.shield());
        assertEquals(16711680, s.disabled());
        assertEquals(2, s.crosshairSize());
        assertEquals(Set.of("smaller_gaps", "small_shield", "legacy_glint", "smaller_pearls"), s.toggles());
        assertEquals("size:very_small", s.picks().get("totem_size"));
        assertEquals("style:royal", s.picks().get("sky"));
        assertTrue(s.picks().get("shield").matches("hash:[0-9a-f]{4}"));
        s = AwerialCodes.decode(AwerialCodes.READY_MADE.get("Clean Crystal PvP"));
        assertEquals(-1, s.shield());
        assertEquals(Map.of("totem_size", "size:small"), s.picks());
        assertEquals(21, AwerialCodes.decode(AwerialCodes.READY_MADE.get("Neon")).picks().size());
        assertEquals("style:frost", AwerialCodes.decode(AwerialCodes.READY_MADE.get("Frost")).picks().get("diamond_boots"));
        assertEquals(Map.of("totem", "recolour:ff0000", "crosshair", "preset:5"), AwerialCodes.decode("APE-AgAE4BtF").picks());
    }

    @Test
    void longCodes() {
        AwerialCodes.Setup s = AwerialCodes.decode("APE1:H4sIAAAAAAAACiWN0QrCMBAEf0X2OYiIRbzf0PfQppd6eDUluSK15N-l9nVnmF1RWDmYpHcBrRhmASFzSJrmTLf-2sUIB0vGIwhTG150t0X58OBix69MqBseBuV_oYytqi9PYe1Blmd2KCaqPkrmfakOu-C3nww6N41DSN2HO5-mNogtoMup_gBuead8nwAAAA");
        assertEquals(Map.of("gui", "recolour:9d7bff", "totem", "pack:Style Test.zip"), s.picks());
        assertEquals(Set.of("small_shield", "still_fire"), s.toggles());
        assertEquals(255, s.shield());
        assertEquals(40, s.cobweb());
        assertEquals(-1, s.disabled());
    }

    @Test
    void brokenCodes() {
        for (String bad : new String[] {"", "hello", "APE-", "APE-!!", "APE-AQ", "APE-Aoc7", "APE-AgAEgQ".substring(0, 9), "APE1:abcd", "APE1:", "APE-" + "A".repeat(30_000)}) {
            assertThrows(IllegalArgumentException.class, () -> AwerialCodes.decode(bad), bad.length() > 50 ? "long" : bad);
        }
    }

    @Test
    void namesOfPacks() {
        assertEquals("vanilla3dcrystal121", AwerialCodes.key("\u00a7bVanilla+ 3D Crystal 1.21.zip"));
    }

    @Test
    void giganticPicturesAreNotOpened() {
        byte[] png = ByteBuffer.allocate(64).putLong(0x89504E470D0A1A0AL).putInt(13).putInt(0x49484452).putInt(100_000).putInt(100_000).array();
        assertThrows(IOException.class, () -> AwerialCodes.checked(png));
        assertThrows(IOException.class, () -> AwerialCodes.checked(new byte[10]));
    }

    @Test
    void onePartOfWornArmor() {
        BufferedImage below = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        BufferedImage from = new BufferedImage(128, 64, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 64 * 32; i++) {
            below.setRGB(i % 64, i / 64, 0xFF0000FF);
        }
        for (int i = 0; i < 128 * 64; i++) {
            from.setRGB(i % 128, i / 128, 0xFFFF0000);
        }
        BufferedImage out = AwerialCodes.patched(below, from, new int[] {0, 0, 64, 16});
        assertEquals(128, out.getWidth());
        assertEquals(0xFFFF0000, out.getRGB(100, 31));
        assertEquals(0xFF0000FF, out.getRGB(100, 32));
    }
}
