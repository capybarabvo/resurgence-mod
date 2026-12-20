package com.resurgence.client.ui;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;

/**
 * Smooth (TrueType, Inter) font for the client menu instead of Minecraft's bitmap font.
 * The font itself is declared in assets/resurgence-client/font/ui.json.
 * Turn it off with "smoothFont": false in config/resurgence.json.
 *
 * This is the only class that touches the font API of the game: if a Minecraft update renames it,
 * fix it here (or make enabled() return false).
 */
public final class UiFont {
    private UiFont() {}

    private static final Style STYLE =
            Style.EMPTY.withFont(new FontDescription.Resource(ResurgenceClient.id("ui")));

    public static boolean enabled() {
        return Config.get().smoothFont;
    }

    /** Same text, drawn with the smooth font (bold and colors of the original are kept). */
    public static Component apply(Component c) {
        return enabled() ? c.copy().withStyle(STYLE) : c;
    }
}
