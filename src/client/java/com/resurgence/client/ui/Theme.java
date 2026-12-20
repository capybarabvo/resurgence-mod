package com.resurgence.client.ui;

/*
 * The DEFAULT theme uses the exact dark palette of WalksyLib (Theme.DARK):
 * https://github.com/Walksy/WalksyLib  -  MIT License, Copyright (c) 2026 Walksy.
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
        boolean glass) {

    /** Walksy dark: material 0x15171D @ 0.6875, sidebar 0xC8D0E6 @ 0.125, white fills, accent 0x0091FF. */
    public static final Theme DEFAULT = new Theme(
            "default", "Default", "Frosted dark, WalksyLib style",
            0xAF15171D, 0x38FFFFFF, 0x20C8D0E6, 0x24FFFFFF,
            0x2DFFFFFF, 0xFFFFFFFF, 0x29000000,
            0x0FFFFFFF, 0x24FFFFFF, 0x24FFFFFF,
            0xFFFFFFFF, 0x8CFFFFFF, 0xFF0091FF, 0xFFFFFFFF, 0x30FFFFFF, 0xFFFFFFFF, 0x39FFFFFF, 0x2DFFFFFF,
            false);

    /**
     * Glass in the style of ReGlass (https://github.com/RedxAx/ReGlass, MIT, see THIRD_PARTY_NOTICES.txt):
     * a lightly tinted pane, white rim light from the top left, soft shadow, white-glass controls.
     * Same id as before ("liquid"), so saved settings keep working.
     */
    public static final Theme LIQUID = new Theme(
            "liquid", "Liquid Glass", "Clear glass, soft rim light",
            0x78121822, 0xC8FFFFFF, 0x1CFFFFFF, 0x78FFFFFF,
            0x38FFFFFF, 0xFFFFFFFF, 0x1AFFFFFF,
            0x16FFFFFF, 0x66FFFFFF, 0x1EFFFFFF,
            0xFFF4F7FF, 0xA6E6ECFF, 0xFF3D8BFF, 0xFFFFFFFF, 0x40FFFFFF, 0xFFFFFFFF, 0x26FFFFFF, 0x1EFFFFFF,
            true);

    public static final Theme[] ALL = {DEFAULT, LIQUID};

    public static Theme byId(String id) {
        for (Theme t : ALL) {
            if (t.id().equals(id)) {
                return t;
            }
        }
        return DEFAULT;
    }
}