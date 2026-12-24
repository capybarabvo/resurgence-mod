package com.resurgence.client.hud;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A crosshair drawn pixel by pixel: 32 x 32 colors (0xAARRGGBB), its code to share, and the ready-made ones.
 * The middle of the screen is the corner between the pixels 15 and 16. No game classes.
 */
public final class CrosshairArt {
    private CrosshairArt() {}

    public static final int SIZE = 32;
    public static final int PIXELS = SIZE * SIZE;

    private static final String PREFIX = "RC32-";
    /** No drawing needs more: every pixel another color. */
    private static final int LONGEST = 8000;

    public record Preset(String name, String code) {}

    // ------------------------------------------------------------------ codes

    public static String encode(int[] art) {
        byte[] raw = new byte[PIXELS * 4];
        for (int i = 0; i < PIXELS; i++) { // one channel after the other packs better
            int c = art[i] >>> 24 == 0 ? 0 : art[i];
            for (int k = 0; k < 4; k++) {
                raw[k * PIXELS + i] = (byte) (c >> 24 - 8 * k);
            }
        }
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            d.setInput(raw);
            d.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[1024];
            while (!d.finished()) {
                out.write(part, 0, d.deflate(part));
            }
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
        } finally {
            d.end();
        }
    }

    /** The drawing of a code, or null when it is none: codes come from other people. */
    public static int[] decode(String code) {
        if (code == null) {
            return null;
        }
        code = code.strip();
        if (!code.startsWith(PREFIX) || code.length() > LONGEST) {
            return null;
        }
        Inflater in = new Inflater();
        try {
            in.setInput(Base64.getUrlDecoder().decode(code.substring(PREFIX.length())));
            byte[] raw = new byte[PIXELS * 4 + 1]; // the byte too many shows a code that holds more
            int n = 0;
            while (n < raw.length && !in.finished()) {
                int got = in.inflate(raw, n, raw.length - n);
                if (got == 0 && (in.needsInput() || in.needsDictionary())) {
                    return null;
                }
                n += got;
            }
            if (n != PIXELS * 4 || !in.finished()) {
                return null;
            }
            int[] art = new int[PIXELS];
            for (int i = 0; i < PIXELS; i++) {
                for (int k = 0; k < 4; k++) {
                    art[i] = art[i] << 8 | raw[k * PIXELS + i] & 255;
                }
                if (art[i] >>> 24 == 0) {
                    art[i] = 0;
                }
            }
            return art;
        } catch (IllegalArgumentException | DataFormatException e) {
            return null;
        } finally {
            in.end();
        }
    }

    // ------------------------------------------------------------------ to draw it

    /** Rectangles {x0, y0, x1, y1, argb} from the middle; neighbors of one color are joined. */
    public static int[] rects(int[] art) {
        int[] out = new int[5 * 64];
        int n = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; ) {
                int c = art[y * SIZE + x];
                int x0 = x;
                while (x < SIZE && art[y * SIZE + x] == c) {
                    x++;
                }
                if (c >>> 24 == 0) {
                    continue;
                }
                int above = -1;
                for (int j = n - 5; j >= 0 && out[j + 3] >= y - SIZE / 2; j -= 5) {
                    if (out[j + 3] == y - SIZE / 2 && out[j] == x0 - SIZE / 2 && out[j + 2] == x - SIZE / 2 && out[j + 4] == c) {
                        above = j;
                        break;
                    }
                }
                if (above >= 0) {
                    out[above + 3]++;
                    continue;
                }
                if (n + 5 > out.length) {
                    out = Arrays.copyOf(out, out.length * 2);
                }
                out[n++] = x0 - SIZE / 2;
                out[n++] = y - SIZE / 2;
                out[n++] = x - SIZE / 2;
                out[n++] = y - SIZE / 2 + 1;
                out[n++] = c;
            }
        }
        return Arrays.copyOf(out, n);
    }

    /** Another color for the whole drawing; dark pixels, like an outline, stay dark. */
    public static int tinted(int pixel, int tint) {
        int light = Math.max(pixel >> 16 & 255, Math.max(pixel >> 8 & 255, pixel & 255));
        return pixel & 0xFF000000 | (tint >> 16 & 255) * light / 255 << 16 | (tint >> 8 & 255) * light / 255 << 8 | (tint & 255) * light / 255;
    }

    private static String cachedCode;
    private static int[] cachedRects;

    /** The rectangles of a code; computed again only when it is another one. Empty when it cannot be read. */
    static int[] rectsOf(String code) {
        if (!code.equals(cachedCode)) {
            int[] art = decode(code);
            cachedRects = art == null ? new int[0] : rects(art);
            cachedCode = code;
        }
        return cachedRects;
    }

    // ------------------------------------------------------------------ ready-made

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF4ADE80;
    private static final int RED = 0xFFFF4D4D;
    private static final int CYAN = 0xFF22D3EE;
    private static final int YELLOW = 0xFFFACC15;

    public static final Preset[] READY_MADE = {
            made("Cross", (x, y) -> y == 0 && x >= 2 && x <= 7 || x == 0 && y >= 2 && y <= 7 ? WHITE : 0),
            made("Dot", (x, y) -> Math.hypot(x + 0.5, y + 0.5) < 2.3 ? WHITE : 0),
            made("Cross and dot", (x, y) -> x == 0 && y == 0 ? RED : y == 0 && x >= 3 && x <= 8 || x == 0 && y >= 3 && y <= 8 ? WHITE : 0),
            made("Circle", (x, y) -> x == 0 && y == 0 ? RED : Math.abs(Math.hypot(x + 0.5, y + 0.5) - 7.5) < 0.6 ? WHITE : 0),
            made("Brackets", (x, y) -> x == 0 && y == 0 ? CYAN : x == 7 && y >= 4 && y <= 7 || y == 7 && x >= 4 && x <= 7 ? CYAN : 0),
            made("Diamond", (x, y) -> x + y == 7 ? YELLOW : x == 0 && y == 0 ? WHITE : 0),
            made("X", (x, y) -> x == y && x >= 1 && x <= 6 ? GREEN : 0),
            made("Sniper", (x, y) -> y == 0 && x >= 5 && x <= 14 || x == 0 && y >= 5 && y <= 14 ? WHITE : Math.abs(Math.hypot(x + 0.5, y + 0.5) - 11) < 0.6 ? 0xB0FFFFFF : x == 0 && y == 0 ? RED : 0)
    };

    private interface Quarter {
        int at(int x, int y);
    }

    /** Draws the lower right quarter, mirrors it to the others and puts a dark line around. */
    private static Preset made(String name, Quarter q) {
        int[] art = new int[PIXELS];
        int half = SIZE / 2;
        for (int y = 0; y < half; y++) {
            for (int x = 0; x < half; x++) {
                int c = q.at(x, y);
                art[(half + y) * SIZE + half + x] = c;
                art[(half + y) * SIZE + half - 1 - x] = c;
                art[(half - 1 - y) * SIZE + half + x] = c;
                art[(half - 1 - y) * SIZE + half - 1 - x] = c;
            }
        }
        return new Preset(name, encode(outlined(art, 0xE6000000)));
    }

    /** The drawing with a line around it, where nothing was drawn. */
    public static int[] outlined(int[] art, int color) {
        int[] out = art.clone();
        for (int i = 0; i < PIXELS; i++) {
            if (art[i] >>> 24 != 0) {
                continue;
            }
            int x = i % SIZE, y = i / SIZE;
            for (int k = 0; k < 9 && out[i] == 0; k++) {
                int nx = x + k % 3 - 1, ny = y + k / 3 - 1;
                if (nx >= 0 && ny >= 0 && nx < SIZE && ny < SIZE && art[ny * SIZE + nx] >>> 24 != 0) {
                    out[i] = color;
                }
            }
        }
        return out;
    }
}
