package com.resurgence.client.ui;

import com.resurgence.client.Config;
import com.resurgence.client.glass.Material;

/*
 * The DEFAULT theme uses the exact dark palette of WalksyLib (Theme.DARK), the two glass themes its light and
 * dark glass palettes: https://github.com/Walksy/WalksyLib  -  MIT License, Copyright (c) 2026 Walksy.
 * The optics of the glass come from ReGlass: https://github.com/RedxAx/ReGlass  -  MIT License.
 * See THIRD_PARTY_NOTICES.txt.
 *
 * All colors are 0xAARRGGBB.
 */
public record Theme(
        String id, String name, String description,
        int panelBg, int panelBorder, int sidebarBg, int sidebarBorder,
        int itemSelected, int itemSelectedText, int itemHover,
        int cardBg, int cardBorder, int divider,
        int text, int muted, int accent, int accentText, int toggleOff, int knob, int pill, int field,
        boolean light, boolean square, Glass glassLook) {

    /**
     * What the pieces of a glass theme are made of.
     *
     * @param panel   the menu and the containers of the game
     * @param control round buttons, pills and the selected item of the menu
     * @param world   things with white text right over the game: hotbar, buttons, HUDs
     */
    public record Glass(Material panel, Material control, Material world) {}

    /** Walksy dark: material 0x15171D @ 0.6875, sidebar 0xC8D0E6 @ 0.125, white fills, accent 0x0091FF. */
    public static final Theme DEFAULT = new Theme(
            "default", "Default", "Frosted dark, WalksyLib style",
            0xAF15171D, 0x38FFFFFF, 0x20C8D0E6, 0x24FFFFFF,
            0x2DFFFFFF, 0xFFFFFFFF, 0x29000000,
            0x0FFFFFFF, 0x24FFFFFF, 0x24FFFFFF,
            0xFFFFFFFF, 0x8CFFFFFF, 0xFF0091FF, 0xFFFFFFFF, 0x30FFFFFF, 0xFFFFFFFF, 0x39FFFFFF, 0x2DFFFFFF,
            false, false, null);

    /** Bright clear glass with dark text. Same id as the first version of it, so saved settings keep working. */
    public static final Theme LIQUID = new Theme(
            "liquid", "Liquid Glass", "Bright and clear",
            0xB4E6EBF5, 0xE0FFFFFF, 0x141C2033, 0x70FFFFFF,
            0x1C1C2033, 0xFF101018, 0x101C2033,
            0x4DFFFFFF, 0x8CFFFFFF, 0x242A3048,
            0xF0101018, 0xA8101018, 0xFF0088FF, 0xFFFFFFFF, 0x361C2033, 0xFFFFFFFF, 0x66FFFFFF, 0x1A1C2033,
            true, false, new Glass(
                    new Material(0x48F6F7FB, 0.90f, 1f, 1f, 0.66f, 0.97f, 0.34f),
                    new Material(0x50FFFFFF, 0.60f, 0.6f, 1f, 0.72f, 1f, 0.14f),
                    new Material(0x1A0A0C12, 0.30f, 1f, 0.80f, 0.04f, 0.60f, 0.22f)));

    public static final Theme LIQUID_DARK = new Theme(
            "liquid_dark", "Liquid Glass Dark", "Smoked glass",
            0xA815171D, 0x60FFFFFF, 0x1AC8D0E6, 0x24FFFFFF,
            0x24FFFFFF, 0xFFFFFFFF, 0x14FFFFFF,
            0x12FFFFFF, 0x24FFFFFF, 0x24FFFFFF,
            0xFFFFFFFF, 0x99FFFFFF, 0xFF0091FF, 0xFFFFFFFF, 0x34FFFFFF, 0xFFFFFFFF, 0x2EFFFFFF, 0x24FFFFFF,
            false, false, new Glass(
                    new Material(0x7815171D, 0.90f, 1f, 0.50f, 0.02f, 0.36f, 0.45f),
                    new Material(0x24FFFFFF, 0.70f, 0.6f, 0.60f, 0.06f, 0.40f, 0.14f),
                    new Material(0x6615171D, 0.45f, 1f, 0.50f, 0.02f, 0.40f, 0.25f)));

    /** Hard edges, black outlines and the pixel font: after the look of the game itself. Drawn, no textures. */
    public static final Theme BLOCK_DARK = new Theme(
            "block_dark", "Minecraft Dark", "Square, like the game",
            0xFF2B2B2B, 0xFF000000, 0xFF212121, 0xFF111111,
            0xFF4A4A4A, 0xFFFFFFFF, 0xFF343434,
            0xFF383838, 0xFF141414, 0xFF1F1F1F,
            0xFFF2F2F2, 0xFFA8A8A8, 0xFF3C8527, 0xFFFFFFFF, 0xFF1E1E1E, 0xFFD0D0D0, 0xFF565656, 0xFF161616,
            false, true, null);

    public static final Theme BLOCK_LIGHT = new Theme(
            "block_light", "Minecraft Light", "Square, like the inventory",
            0xFFC6C6C6, 0xFF000000, 0xFFB2B2B2, 0xFF6E6E6E,
            0xFFE4E4E4, 0xFF202020, 0xFFBFBFBF,
            0xFFD2D2D2, 0xFF7C7C7C, 0xFFA4A4A4,
            0xFF262626, 0xFF555555, 0xFF3C8527, 0xFFFFFFFF, 0xFF8B8B8B, 0xFFF4F4F4, 0xFFE0E0E0, 0xFFA0A0A0,
            true, true, null);

    public static final Theme[] ALL = {DEFAULT, LIQUID, LIQUID_DARK, BLOCK_DARK, BLOCK_LIGHT};

    /** The one that is in use. */
    public static Theme now() {
        return byId(Config.get().theme);
    }

    public boolean glass() {
        return glassLook != null;
    }

    /** A veil over something the mouse is on, or anything else that has to stand out a little: 0..255. */
    public int veil(int alpha) {
        return alpha << 24 | (light ? 0x1C2033 : 0xFFFFFF);
    }

    public static Theme byId(String id) {
        for (Theme t : ALL) {
            if (t.id().equals(id)) {
                return t;
            }
        }
        return DEFAULT;
    }
}
