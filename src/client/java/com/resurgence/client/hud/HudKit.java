package com.resurgence.client.hud;

import com.resurgence.client.Config;
import com.resurgence.client.glass.Glass;
import com.resurgence.client.glass.Material;
import com.resurgence.client.ui.Draw;
import com.resurgence.client.ui.HudEditScreen;
import com.resurgence.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Shared pieces of the Inventory, Potion and Armor HUDs: visibility, scaling and the themed panel. */
final class HudKit {
    private HudKit() {}

    static final int WHITE = 0xFFF2F4F7;

    /** True when an in-game HUD must not draw this frame. */
    static boolean hidden(boolean showWithDebug) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null
                || mc.options.hideGui
                || mc.screen instanceof HudEditScreen // the editor draws the modules itself
                || Hud.inventoryHudsHidden()
                || (!showWithDebug && mc.getDebugOverlay().showDebugScreen());
    }

    static int scaled(int size, int percent) {
        return Math.round(size * percent / 100f);
    }

    /** Starts drawing in the module's own coordinates: (0,0) is its top left corner. */
    static void push(GuiGraphics g, int x, int y, int percent) {
        push(g, x, y, percent / 100f);
    }

    static void push(GuiGraphics g, int x, int y, float scale) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate((float) x, (float) y);
        pose.scale(scale, scale);
    }

    static void pop(GuiGraphics g) {
        g.pose().popMatrix();
    }

    /**
     * Panel behind a HUD, following the menu theme. Drawn in unscaled GUI pixels so the corners stay sharp.
     *
     * @param opacity 0..100
     */
    static void panel(GuiGraphics g, int x, int y, int w, int h, boolean background, int opacity) {
        if (!background || opacity <= 0) {
            return;
        }
        Theme t = Theme.byId(Config.get().theme);
        int alpha = opacity * 255 / 100;
        if (glass()) {
            Glass.draw(g, x, y, w, h, 6, t.glassLook().world(), Math.min(1f, 0.4f + opacity / 100f));
            return;
        }
        Draw.roundRect(g, x, y, w, h, 5, (alpha << 24) | 0x0E1014);
        Draw.roundOutline(g, x, y, w, h, 5, fade(t.glass() ? Theme.DEFAULT.cardBorder() : t.cardBorder(), opacity));
    }

    private static boolean glass() {
        return Config.get().glassHuds && Theme.byId(Config.get().theme).glass();
    }

    /** The box behind a small HUD: its own color, or glass with that color in it. */
    static void box(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (glass()) {
            Material m = Theme.byId(Config.get().theme).glassLook().world();
            Glass.draw(g, x, y, w, h, r + 2, m.withTint(color == Hud.BG ? m.tint() : color), 1f);
        } else {
            Draw.roundRect(g, x, y, w, h, r, color);
        }
    }

    private static int fade(int argb, int percent) {
        int a = (argb >>> 24) * percent / 100;
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    /** A soft glass tile behind one slot. Two fills only: there can be 27 of them on screen. */
    static void slot(GuiGraphics g, int x, int y, int size) {
        g.fill(x + 1, y, x + size - 1, y + size, 0x18FFFFFF);
        g.fill(x, y + 1, x + size, y + size - 1, 0x0CFFFFFF);
    }
}
