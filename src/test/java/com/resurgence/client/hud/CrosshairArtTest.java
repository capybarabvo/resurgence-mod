package com.resurgence.client.hud;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CrosshairArtTest {
    private static final int W = 0xFFFFFFFF;

    @Test
    void codesComeBackTheSame() {
        Random r = new Random(1);
        for (int run = 0; run < 20; run++) {
            int[] art = new int[CrosshairArt.PIXELS];
            for (int i = 0; i < art.length; i++) {
                art[i] = run == 0 ? r.nextInt() | 0x01000000 : r.nextInt(run) == 0 ? r.nextInt() | 0xFF000000 : 0;
            }
            String code = CrosshairArt.encode(art); // run 0: as bad as it gets
            assertArrayEquals(art, CrosshairArt.decode("  " + code + "\n"), "run " + run);
        }
        assertTrue(CrosshairArt.READY_MADE[0].code().length() < 200, "short enough for the chat");
    }

    @Test
    void whatIsNoCode() {
        String good = CrosshairArt.READY_MADE[0].code();
        for (String s : new String[] {null, "", "hello", "RC32-", "RC32-!!!", "RC32-AAAA", good.substring(0, good.length() - 6), "x" + good, "RC32-" + "A".repeat(100_000)}) {
            assertNull(CrosshairArt.decode(s), String.valueOf(s == null ? null : s.length()));
        }
    }

    /** A small code that unpacks to something huge must not fill the memory. */
    @Test
    void aBombIsNoCode() {
        java.util.zip.Deflater d = new java.util.zip.Deflater();
        d.setInput(new byte[2_000_000]);
        d.finish();
        byte[] out = new byte[8000];
        int n = d.deflate(out);
        assertNull(CrosshairArt.decode("RC32-" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(out, n))));
    }

    @Test
    void rectanglesCoverTheDrawingOnce() {
        for (CrosshairArt.Preset p : CrosshairArt.READY_MADE) {
            int[] art = CrosshairArt.decode(p.code());
            int[] seen = new int[CrosshairArt.PIXELS];
            int[] r = CrosshairArt.rects(art);
            assertTrue(r.length > 0, p.name());
            for (int i = 0; i < r.length; i += 5) {
                for (int y = r[i + 1]; y < r[i + 3]; y++) {
                    for (int x = r[i]; x < r[i + 2]; x++) {
                        int at = (y + 16) * 32 + x + 16;
                        assertEquals(0, seen[at], p.name());
                        seen[at] = r[i + 4];
                    }
                }
            }
            assertArrayEquals(art, seen, p.name());
        }
    }

    @Test
    void anotherColorKeepsTheOutline() {
        assertEquals(0xFF4ADE80, CrosshairArt.tinted(W, 0xFF4ADE80));
        assertEquals(0xE6000000, CrosshairArt.tinted(0xE6000000, 0xFF4ADE80));
        assertEquals(0x804ADE80, CrosshairArt.tinted(0x80FF0000, 0xFF4ADE80));
    }

    @Test
    void aFastMouseLeavesNoGapsAndIsOneStep() {
        CrosshairCanvas c = new CrosshairCanvas(null);
        c.begin(0, 0, W);
        c.to(31, 10, W);
        c.to(60, 10, W); // out of the board
        c.end();
        for (int x = 0; x < 32; x++) {
            boolean any = false;
            for (int y = 0; y < 32; y++) {
                any |= c.at(x, y) == W;
            }
            assertTrue(any, "column " + x);
        }
        c.undo();
        assertArrayEquals(new int[CrosshairArt.PIXELS], c.art());
        assertFalse(c.canUndo());
        c.redo();
        assertEquals(W, c.at(31, 10));
    }

    @Test
    void mirrors() {
        CrosshairCanvas c = new CrosshairCanvas(null);
        c.mirrorX = c.mirrorY = true;
        c.begin(3, 5, W);
        c.end();
        assertEquals(W, c.at(28, 5));
        assertEquals(W, c.at(3, 26));
        assertEquals(W, c.at(28, 26));
        assertEquals(4, java.util.Arrays.stream(c.art()).filter(p -> p != 0).count());
    }

    @Test
    void fillStopsAtTheLine() {
        CrosshairCanvas c = new CrosshairCanvas(null);
        for (int i = 0; i < 32; i++) {
            c.begin(16, i, W);
        }
        c.end();
        c.fill(0, 0, 0xFFFF0000);
        assertEquals(16 * 32, java.util.Arrays.stream(c.art()).filter(p -> p == 0xFFFF0000).count());
        assertEquals(0, c.at(17, 0));
        c.fill(0, 0, 0xFFFF0000); // nothing changes: no step to undo
        c.undo();
        assertEquals(0, c.at(0, 0));
    }

    @Test
    void aNewStrokeForgetsWhatWasUndone() {
        CrosshairCanvas c = new CrosshairCanvas(null);
        c.begin(1, 1, W);
        c.end();
        c.undo();
        assertTrue(c.canRedo());
        c.begin(2, 2, W);
        c.end();
        assertFalse(c.canRedo());
    }

    @Test
    void marksAreTheSameOnAllSidesAndOutsideOfTheCrosshair() {
        for (int kind = 1; kind <= 3; kind++) {
            for (int u = 1; u <= 3; u++) {
                int[] r = CrosshairMarks.rects(kind, 12, u);
                int sx = 0, sy = 0;
                for (int i = 0; i < r.length; i += 4) {
                    assertTrue(r[i] < r[i + 2] && r[i + 1] < r[i + 3], "kind " + kind);
                    sx += r[i] + r[i + 2];
                    sy += r[i + 1] + r[i + 3];
                    boolean outside = Math.max(Math.abs(r[i]), Math.abs(r[i + 2])) > 8 || Math.max(Math.abs(r[i + 1]), Math.abs(r[i + 3])) > 8;
                    assertTrue(outside, "kind " + kind);
                }
                assertEquals(0, sx, "kind " + kind);
                assertEquals(0, sy, "kind " + kind);
            }
        }
        assertEquals(0, CrosshairMarks.rects(0, 12, 1).length);
    }
}
