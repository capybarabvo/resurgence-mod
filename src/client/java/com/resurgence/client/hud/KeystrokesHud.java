package com.resurgence.client.hud;

import com.resurgence.client.Config;
import com.resurgence.client.ui.Draw;
import com.resurgence.client.ui.HudEditScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Locale;

/** The movement keys, mouse buttons and jump key, lit while they are down. Follows your key bindings. */
final class KeystrokesHud {
    private KeystrokesHud() {}

    private static final int KEY = 20;
    private static final int GAP = 2;
    private static final int W = KEY * 3 + GAP * 2;
    private static final int SPACE_H = 12;
    private static final int DOWN = 0xFFFFFF;
    private static final int UP = 0x0E1014;
    private static final int DOWN_TEXT = 0xFF14171C;

    static int[] base() {
        Config c = Config.get();
        return new int[]{W, KEY * 2 + GAP + (c.keysMouse ? GAP + KEY : 0) + (c.keysSpace ? GAP + SPACE_H : 0)};
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        if (Config.get().keysEnabled && !(Minecraft.getInstance().screen instanceof HudEditScreen)) {
            draw(g, Hud.getX(Hud.Module.KEYSTROKES), Hud.getY(Hud.Module.KEYSTROKES));
        }
    }

    /** In a shape of your own the keys get wider or higher; the letters stay as they are. */
    static void draw(GuiGraphics g, int x, int y) {
        Config c = Config.get();
        Options o = Minecraft.getInstance().options;
        int[] base = base();
        int[] own = Hud.shape(Hud.Module.KEYSTROKES);
        float scale = own == null ? Hud.scale(Hud.Module.KEYSTROKES) / 100f : Math.min(own[0] / (float) base[0], own[1] / (float) base[1]);
        int w = own == null ? base[0] : Math.round(own[0] / scale);
        int h = own == null ? base[1] : Math.round(own[1] / scale);
        int gaps = (1 + (c.keysMouse ? 1 : 0) + (c.keysSpace ? 1 : 0)) * GAP;
        int space = c.keysSpace ? Math.round((h - gaps) * SPACE_H / (float) (base[1] - gaps)) : 0;
        int keyH = (h - gaps - space) / (c.keysMouse ? 3 : 2);
        int keyW = (w - GAP * 2) / 3;
        int right = w - keyW; // what does not divide by three goes to the key in the middle
        int middleW = right - keyW - GAP * 2;
        int half = (w - GAP) / 2;

        HudKit.push(g, x, y, scale);
        int row = keyH + GAP;
        key(g, c, o.keyUp, keyW + GAP, 0, middleW, keyH);
        key(g, c, o.keyLeft, 0, row, keyW, keyH);
        key(g, c, o.keyDown, keyW + GAP, row, middleW, keyH);
        key(g, c, o.keyRight, right, row, keyW, keyH);
        int ny = row * 2;
        if (c.keysMouse) {
            button(g, c, o.keyAttack, "LMB", 0, 0, ny, half, keyH);
            button(g, c, o.keyUse, "RMB", 1, w - half, ny, half, keyH);
            ny += row;
        }
        if (c.keysSpace) {
            boolean down = o.keyJump.isDown();
            cap(g, c, down, 0, ny, w, h - ny);
            int y0 = ny + (h - ny) / 2;
            g.fill(w / 2 - 10, y0 - 1, w / 2 + 10, y0 + 1, down ? DOWN_TEXT : Hud.WHITE);
        }
        HudKit.pop(g);
    }

    private static void key(GuiGraphics g, Config c, KeyMapping k, int x, int y, int w, int h) {
        cap(g, c, k.isDown(), x, y, w, h);
        String s = k.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        text(g, s, x + w / 2f, y + (h - 7) / 2f, w - 4, 1f, k.isDown());
    }

    private static void button(GuiGraphics g, Config c, KeyMapping k, String name, int button, int x, int y, int w, int h) {
        cap(g, c, k.isDown(), x, y, w, h);
        float top = y + (h - KEY) / 2f;
        text(g, name, x + w / 2f, top + (c.keysCps ? 3 : 6.5f), w - 4, 1f, k.isDown());
        if (c.keysCps) {
            text(g, Hud.cps(button) + " CPS", x + w / 2f, top + 12.5f, w - 4, 0.6f, k.isDown());
        }
    }

    private static void cap(GuiGraphics g, Config c, boolean down, int x, int y, int w, int h) {
        int alpha = (down ? Math.max(c.keysOpacity, 60) : c.keysOpacity) * 255 / 100;
        if (alpha > 0) {
            HudKit.box(g, x, y, w, h, 3, alpha << 24 | (down ? DOWN : UP));
        }
    }

    /** Centred, and smaller when a key has a long name ("LEFT SHIFT"). */
    private static void text(GuiGraphics g, String s, float middle, float y, int maxW, float scale, boolean down) {
        Font font = Minecraft.getInstance().font;
        int w = font.width(s) - 1;
        float fit = Math.min(scale, maxW / (float) Math.max(1, w));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(middle - w * fit / 2f, y + 7 * (scale - fit) / 2f);
        pose.scale(fit, fit);
        g.drawString(font, s, 0, 0, down ? DOWN_TEXT : Hud.WHITE, !down);
        pose.popMatrix();
    }
}
