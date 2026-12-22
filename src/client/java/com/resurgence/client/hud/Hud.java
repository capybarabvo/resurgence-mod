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
    public enum Module {
        FPS, CPS, MEDIA, INVENTORY, POTIONS, ARMOR,
        // used instead of ARMOR when "Move all" is off
        ARMOR_HELMET(ArmorHud.HEAD), ARMOR_CHESTPLATE(ArmorHud.CHEST), ARMOR_LEGGINGS(ArmorHud.LEGS),
        ARMOR_BOOTS(ArmorHud.FEET), ARMOR_MAIN_HAND(ArmorHud.MAIN_HAND), ARMOR_OFF_HAND(ArmorHud.OFF_HAND),
        ARMOR_ARROWS(ArmorHud.ARROWS), ARMOR_FREE_SLOTS(ArmorHud.FREE_SLOTS);

        /** ArmorHud part of a single-part module, -1 otherwise. */
        final int armorPart;

        Module() {
            this(-1);
        }

        Module(int armorPart) {
            this.armorPart = armorPart;
        }
    }

    /** Session-only switch of the "toggle HUD" keys for Inventory, Potion and Armor HUD. */
    private static boolean inventoryHudsHidden = false;

    public static boolean inventoryHudsHidden() {
        return inventoryHudsHidden;
    }

    public static void toggleInventoryHuds() {
        inventoryHudsHidden = !inventoryHudsHidden;
    }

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
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT, ResurgenceClient.id("media"), Hud::renderMedia);
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT, ResurgenceClient.id("inventory"), InventoryHud::render);
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT, ResurgenceClient.id("potions"), PotionHud::render);
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT, ResurgenceClient.id("armor"), ArmorHud::render);
    }

    // ------------------------------------------------------------------ used by the Edit HUD screen

    public static boolean isEnabled(Module m) {
        Config c = Config.get();
        return switch (m) {
            case FPS -> c.fpsEnabled;
            case CPS -> c.cpsEnabled;
            case MEDIA -> c.mediaEnabled;
            case INVENTORY -> c.invHudEnabled;
            case POTIONS -> c.potionHudEnabled;
            case ARMOR -> c.armorHudEnabled && c.armorHudMoveAll;
            default -> c.armorHudEnabled && !c.armorHudMoveAll && ArmorHud.partShown(m.armorPart);
        };
    }

    public static int getX(Module m) {
        Config c = Config.get();
        return switch (m) {
            case FPS -> c.fpsX;
            case CPS -> c.cpsX;
            case MEDIA -> c.mediaX;
            case INVENTORY -> onScreenX(m, c.invHudX);
            case POTIONS -> onScreenX(m, c.potionHudX);
            case ARMOR -> onScreenX(m, c.armorHudX);
            default -> onScreenX(m, c.armorPartX[m.armorPart]);
        };
    }

    public static int getY(Module m) {
        Config c = Config.get();
        return switch (m) {
            case FPS -> c.fpsY;
            case CPS -> c.cpsY;
            case MEDIA -> c.mediaY;
            case INVENTORY -> onScreenY(m, c.invHudY);
            case POTIONS -> onScreenY(m, c.potionHudY);
            case ARMOR -> onScreenY(m, c.armorHudY);
            default -> onScreenY(m, c.armorPartY[m.armorPart]);
        };
    }

    public static void setPos(Module m, int x, int y) {
        Config c = Config.get();
        switch (m) {
            case FPS -> { c.fpsX = x; c.fpsY = y; }
            case CPS -> { c.cpsX = x; c.cpsY = y; }
            case MEDIA -> { c.mediaX = x; c.mediaY = y; }
            case INVENTORY -> { c.invHudX = x; c.invHudY = y; }
            case POTIONS -> { c.potionHudX = x; c.potionHudY = y; }
            case ARMOR -> { c.armorHudX = x; c.armorHudY = y; }
            default -> { c.armorPartX[m.armorPart] = x; c.armorPartY[m.armorPart] = y; }
        }
    }

    public static String name(Module m) {
        return switch (m) {
            case FPS -> "FPS";
            case CPS -> "CPS";
            case MEDIA -> "Media";
            case INVENTORY -> "Inventory";
            case POTIONS -> "Potions";
            default -> "Armor";
        };
    }

    /** Width and height of the module box, with the same placeholder values drawPreview uses. */
    public static int[] size(Module m) {
        if (m == Module.MEDIA) {
            return new int[]{Config.get().mediaWidth, mediaHeight(Config.get())};
        }
        if (m == Module.INVENTORY) {
            return InventoryHud.size();
        }
        if (m == Module.POTIONS) {
            return PotionHud.size(true);
        }
        if (m == Module.ARMOR || m.armorPart >= 0) {
            return ArmorHud.size(m.armorPart, true);
        }
        Font font = Minecraft.getInstance().font;
        Spec s = previewSpec(m);
        return new int[]{boxWidth(font, s.label(), s.value(), s.sample()), boxHeight(font)};
    }

    /** Keeps a stored position inside the window (smaller window or bigger GUI scale than when it was saved). */
    private static int onScreenX(Module m, int x) {
        int max = Minecraft.getInstance().getWindow().getGuiScaledWidth() - size(m)[0];
        return Math.max(0, Math.min(x, max));
    }

    private static int onScreenY(Module m, int y) {
        int max = Minecraft.getInstance().getWindow().getGuiScaledHeight() - size(m)[1];
        return Math.max(0, Math.min(y, max));
    }

    /** Draws a module at any position, whether or not it is enabled, with placeholder values. */
    public static void drawPreview(GuiGraphics g, Module m, int x, int y) {
        if (m == Module.MEDIA) {
            mediaBox(g, Minecraft.getInstance().font, x, y, "Song title", "Artist", true, 0.4f, Config.get());
            return;
        }
        if (m == Module.INVENTORY) {
            InventoryHud.draw(g, x, y, 0f, true);
            return;
        }
        if (m == Module.POTIONS) {
            PotionHud.draw(g, x, y, true);
            return;
        }
        if (m == Module.ARMOR || m.armorPart >= 0) {
            ArmorHud.draw(g, m.armorPart, x, y, true);
            return;
        }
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

    // ------------------------------------------------------------------ media player

    private static final int ACCENT = 0xFF3D8BFF;
    private static final FitCache FIT_TITLE = new FitCache();
    private static final FitCache FIT_ARTIST = new FitCache();

    /** Remembers the shortened text, so a long title is measured once and not 60 times per second. */
    private static final class FitCache {
        String in;
        int maxW = -1;
        String out = "";

        String get(Font font, String s, int w) {
            if (w == maxW && s.equals(in)) {
                return out;
            }
            in = s;
            maxW = w;
            out = fit(font, s, w);
            return out;
        }
    }

    private static String fit(Font font, String s, int maxW) {
        if (font.width(s) <= maxW) {
            return s;
        }
        int ell = font.width("...");
        int lo = 0;
        int hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (font.width(s.substring(0, mid)) + ell <= maxW) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return s.substring(0, lo).stripTrailing() + "...";
    }

    private static int mediaHeight(Config cfg) {
        return MediaControls.height(cfg);
    }

    private static void renderMedia(GuiGraphics g, DeltaTracker delta) {
        Config cfg = Config.get();
        MediaPlayer.setActive(cfg.mediaEnabled); // starts / stops the background reader
        if (!cfg.mediaEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof HudEditScreen) {
            return; // the editor draws the modules itself
        }
        MediaPlayer.Track t = MediaPlayer.current();
        if (t == null) {
            return; // nothing is playing
        }
        mediaBox(g, mc.font, cfg.mediaX, cfg.mediaY, t.title(), t.artist(), t.playing(), MediaPlayer.progress(t), cfg);
    }

    /** Small card like the media widget of Lunar Client: icon tile, title, artist, thin progress bar. */
    private static void mediaBox(GuiGraphics g, Font font, int x, int y, String title, String artist,
                                 boolean playing, float progress, Config cfg) {
        int w = cfg.mediaWidth;
        int h = mediaHeight(cfg);
        if (cfg.mediaBackground) {
            Draw.roundRect(g, x, y, w, h, 4, BG);
        }
        Draw.roundRect(g, x + 6, y + 6, 20, 20, 4, 0x30FFFFFF);
        Draw.icon(g, x + 10.5f, y + 10.5f, playing ? WHITE : LABEL, playing ? Draw.NOTE : Draw.PAUSE);

        int tx = x + 32;
        int maxW = w - 32 - 6;
        String ti = title == null || title.isBlank() ? "Unknown" : title;
        String ar = artist == null || artist.isBlank() ? "Unknown artist" : artist;
        g.drawString(font, FIT_TITLE.get(font, ti, maxW), tx, y + 7, WHITE, true);
        g.drawString(font, FIT_ARTIST.get(font, ar, maxW), tx, y + 18, LABEL, true);

        // Media controls: previous, play/pause, next.
        Draw.Icon[] icons = {Draw.PREVIOUS, playing ? Draw.PAUSE : Draw.PLAY, Draw.NEXT};

        for (int i = 0; i < 3; i++) {
            int bx = MediaControls.buttonX(x, w, i);
            int by = MediaControls.buttonY(y, cfg);
            boolean hovered = MediaControls.overButton(x, y, i, cfg);

            Draw.roundRect(g, bx, by, MediaControls.BUTTON, MediaControls.BUTTON,
                    3, hovered ? 0x38FFFFFF : 0x18FFFFFF);
            Draw.icon(g, bx + 1.5f, by + 1.5f, WHITE, icons[i]);
        }

        if (cfg.mediaProgress) {
            int bx = MediaControls.barX(x);
            int bw = MediaControls.barWidth(cfg);
            int by = MediaControls.barY(y);

            g.fill(bx, by, bx + bw, by + 2, 0x40FFFFFF);

            int fw = progress <= 0f ? 0 : Math.round(bw * Math.min(1f, progress));
            if (fw > 0) {
                g.fill(bx, by, bx + fw, by + 2, ACCENT);
            }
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
