package com.resurgence.client.ui;

import java.util.HashMap;
import java.util.Map;

/** Turns text into the small-caps style, e.g. "FPS Display" -> "ғᴘs ᴅɪsᴘʟᴀʏ". Uses Minecraft's own font. */
public final class SmallCaps {
    private SmallCaps() {}

    // a b c d e f g h i j k l m n o p q r s t u v w x y z  (written as escapes so file encoding never matters)
    private static final char[] MAP = {
            '\u1D00', '\u0299', '\u1D04', '\u1D05', '\u1D07', '\u0493', '\u0262', '\u029C', '\u026A',
            '\u1D0A', '\u1D0B', '\u029F', '\u1D0D', '\u0274', '\u1D0F', '\u1D18', '\u01EB', '\u0280',
            's', '\u1D1B', '\u1D1C', '\u1D20', '\u1D21', 'x', '\u028F', '\u1D22'
    };

    /** The menu calls of() for the same labels every frame, so converted strings are cached. */
    private static final Map<String, String> CACHE = new HashMap<>();

    public static String of(String s) {
        String hit = CACHE.get(s);
        if (hit != null) {
            return hit;
        }
        String out = convert(s);
        if (CACHE.size() > 512) {
            CACHE.clear();
        }
        CACHE.put(s, out);
        return out;
    }

    /**
     * What the menu really draws. The smooth font has no small-caps letters, so with it the plain text
     * is shown; layout code keeps using of() so every width (and button position) stays the same.
     */
    public static String display(String s) {
        return UiFont.enabled() || Theme.now().square() ? s : of(s);
    }

    private static String convert(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 'a' && c <= 'z') {
                sb.append(MAP[c - 'a']);
            } else if (c >= 'A' && c <= 'Z') {
                sb.append(MAP[c - 'A']);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}