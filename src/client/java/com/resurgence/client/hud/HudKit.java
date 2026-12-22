package com.resurgence.client.hud;

import com.resurgence.client.Config;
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
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate((float) x, (float) y);
        pose.scale(percent / 100f, percent / 100f);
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
        Draw.roundRect(g, x, y, w, h, 5, (alpha << 24) | (t.glass() ? 0x121822 : 0x0E1014));
        if (!t.glass()) {
            Draw.roundOutline(g, x, y, w, h, 5, fade(t.cardBorder(), opacity));
        } else if (Draw.quality() > 0) {
            Draw.gradient(g, x + 5, y + 1, x + w - 5, y + Math.min(10, h - 1), fade(0x26FFFFFF, opacity), 0x00FFFFFF);
            Draw.rim(g, x, y, w, h, 5, fade(t.panelBorder(), opacity), 0.9f);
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
