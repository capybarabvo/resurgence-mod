package com.resurgence.client.hud;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.ui.Draw;
import com.resurgence.client.ui.HudEditScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayDeque;

/** HUD modules. Each module draws one small box. */
public final class Hud {
    private Hud() {}

    /** The movable modules (used by the Edit HUD screen). */
    public enum Module { FPS, CPS }

    // ARGB colors (alpha must be set, otherwise text is invisible in 1.21.11)
    private static final int BG = 0xB00E1014;
    private static final int LABEL = 0xFF9AA4B2;
    private static final int WHITE = 0xFFF2F4F7;
    private static final int GOOD = 0xFF7CE38B;
    private static final int OK = 0xFFFFD166;
    private static final int BAD = 0xFFFF6B6B;

    // FPS
    private static int shownFps = 0;
    private static long lastFpsUpdate = 0L;

    // CPS
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>();
    private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();
    private static boolean prevLeft = false;
    private static boolean prevRight = false;

    public static void register() {
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT, ResurgenceClient.id("fps"), Hud::renderFps);
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT, ResurgenceClient.id("cps"), Hud::renderCps);
    }

    // ------------------------------------------------------------------ used by the Edit HUD screen

    public static boolean isEnabled(Module m) {
        Config c = Config.get();
        return m == Module.FPS ? c.fpsEnabled : c.cpsEnabled;
    }

    public static int getX(Module m) {
        Config c = Config.get();
        return m == Module.FPS ? c.fpsX : c.cpsX;
    }

    public static int getY(Module m) {
        Config c = Config.get();
        return m == Module.FPS ? c.fpsY : c.cpsY;
    }

    public static void setPos(Module m, int x, int y) {
        Config c = Config.get();
        if (m == Module.FPS) {
            c.fpsX = x;
            c.fpsY = y;
        } else {
            c.cpsX = x;
            c.cpsY = y;
        }
    }

    public static String name(Module m) {
        return m == Module.FPS ? "FPS" : "CPS";
    }

    /** Width and height of the module box, with the same placeholder values drawPreview uses. */
    public static int[] size(Module m) {
        Font font = Minecraft.getInstance().font;
        Spec s = previewSpec(m);
        return new int[]{boxWidth(font, s.label(), s.value(), s.sample()), boxHeight(font)};
    }

    /** Draws a module at any position, whether or not it is enabled, with placeholder values. */
    public static void drawPreview(GuiGraphics g, Module m, int x, int y) {
        Spec s = previewSpec(m);
        box(g, Minecraft.getInstance().font, x, y, s.label(), s.value(), s.sample(), s.color(), s.background());
    }

    private record Spec(String label, String value, String sample, int color, boolean background) {}

    private static Spec previewSpec(Module m) {
        Config cfg = Config.get();
        if (m == Module.FPS) {
            int fps = Minecraft.getInstance().getFps();
            return new Spec("FPS", Integer.toString(fps), "000", fpsColor(cfg, fps), cfg.fpsBackground);
        }
        return new Spec("CPS", cfg.cpsShowRight ? "0 | 0" : "0", cfg.cpsShowRight ? "00 | 00" : "00",
                WHITE, cfg.cpsBackground);
    }

    private static int fpsColor(Config cfg, int fps) {
        if (!cfg.fpsColorByValue) {
            return WHITE;
        }
        return fps >= 60 ? GOOD : (fps >= 30 ? OK : BAD);
    }

    // ------------------------------------------------------------------ in-game rendering

    private static void renderFps(GuiGraphics g, DeltaTracker delta) {
        Config cfg = Config.get();
        if (!cfg.fpsEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof HudEditScreen) {
            return; // the editor draws the modules itself
        }

        // Refresh the number 4 times per second so it is readable, not flickering.
        long now = System.currentTimeMillis();
        if (now - lastFpsUpdate >= 250L) {
            shownFps = mc.getFps();
            lastFpsUpdate = now;
        }

        box(g, mc.font, cfg.fpsX, cfg.fpsY, "FPS", Integer.toString(shownFps), "000",
                fpsColor(cfg, shownFps), cfg.fpsBackground);
    }

    private static void renderCps(GuiGraphics g, DeltaTracker delta) {
        Config cfg = Config.get();
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();

        if (!cfg.cpsEnabled) {
            LEFT.clear();
            RIGHT.clear();
            prevLeft = false;
            prevRight = false;
            return;
        }
        if (mc.screen instanceof HudEditScreen) {
            return; // the editor draws the modules itself
        }

        // Count a click on every press (rising edge). Clicks inside menus are ignored.
        boolean left = mc.screen == null && mc.mouseHandler.isLeftPressed();
        boolean right = mc.screen == null && mc.mouseHandler.isRightPressed();
        if (left && !prevLeft) {
            LEFT.addLast(now);
        }
        if (right && !prevRight) {
            RIGHT.addLast(now);
        }
        prevLeft = left;
        prevRight = right;
        prune(LEFT, now);
        prune(RIGHT, now);

        String value;
        String sample;
        if (cfg.cpsShowRight) {
            value = LEFT.size() + " | " + RIGHT.size();
            sample = "00 | 00";
        } else {
            value = Integer.toString(LEFT.size());
            sample = "00";
        }
        box(g, mc.font, cfg.cpsX, cfg.cpsY, "CPS", value, sample, WHITE, cfg.cpsBackground);
    }

    private static void prune(ArrayDeque<Long> q, long now) {
        while (!q.isEmpty() && now - q.peekFirst() > 1000L) {
            q.pollFirst();
        }
    }

    // ------------------------------------------------------------------ box

    private static final int PAD_X = 6;
    private static final int PAD_Y = 4;
    private static final int GAP = 4;

    private static int boxWidth(Font font, String label, String value, String sample) {
        int valueWidth = Math.max(font.width(sample), font.width(value));
        return PAD_X + font.width(label) + GAP + valueWidth + PAD_X;
    }

    private static int boxHeight(Font font) {
        return PAD_Y + font.lineHeight + PAD_Y;
    }

    /** One module box: grey label on the left, value on the right. */
    private static void box(GuiGraphics g, Font font, int x, int y, String label, String value,
                            String sample, int valueColor, boolean background) {
        int w = boxWidth(font, label, value, sample);
        int h = boxHeight(font);

        if (background) {
            Draw.roundRect(g, x, y, w, h, 3, BG);
        }
        int textY = y + PAD_Y;
        g.drawString(font, label, x + PAD_X, textY, LABEL, true);
        g.drawString(font, value, x + w - PAD_X - font.width(value), textY, valueColor, true);
    }
}
