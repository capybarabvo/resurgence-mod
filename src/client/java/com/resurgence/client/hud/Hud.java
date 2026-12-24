package com.resurgence.client.hud;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.modules.ReachDisplay;
import com.resurgence.client.ui.Draw;
import com.resurgence.client.ui.HudEditScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;

/** HUD modules. Each module draws one small box. */
public final class Hud {
    private Hud() {}

    /** The movable modules (used by the Edit HUD screen). */
    public enum Module {
        FPS, CPS, MEDIA, INVENTORY, POTIONS, ARMOR, REACH, SCOREBOARD,
        TOTEMS, COMBO, COORDS, KEYSTROKES, PING, DIRECTION, SPEED, CLOCK, SESSION,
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
    static final int BG = 0xB00E1014;
    static final int LABEL = 0xFF9AA4B2;
    static final int WHITE = 0xFFF2F4F7;
    static final int GOOD = 0xFF7CE38B;
    static final int OK = 0xFFFFD166;
    static final int BAD = 0xFFFF6B6B;

    // FPS
    private static int shownFps = 0;
    private static long lastFpsUpdate = 0L;

    // CPS
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>();
    private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();

    /** A mouse button went down in the game (MouseHandlerMixin): every click counts, however low the FPS. */
    public static void onClick(int button) {
        if (!Config.get().cpsEnabled && !Config.get().keysEnabled) {
            return;
        }
        ArrayDeque<Long> clicks = button == 0 ? LEFT : (button == 1 ? RIGHT : null);
        if (clicks != null) {
            long now = System.currentTimeMillis();
            prune(clicks, now); // also while the HUD is hidden and nothing else trims the list
            clicks.addLast(now);
        }
    }

    /** Clicks in the last second: 0 = left, 1 = right. */
    static int cps(int button) {
        ArrayDeque<Long> clicks = button == 0 ? LEFT : RIGHT;
        prune(clicks, System.currentTimeMillis());
        return clicks.size();
    }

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
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT, ResurgenceClient.id("reach"), Hud::renderReach);
        ScoreboardHud.register();
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT, ResurgenceClient.id("keystrokes"), KeystrokesHud::render);
        InfoHud.register();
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
            case REACH -> c.reachEnabled;
            case SCOREBOARD -> c.scoreboardEnabled && !c.scoreboardHide;
            case TOTEMS -> c.totemEnabled;
            case COMBO -> c.comboEnabled;
            case COORDS -> c.coordsEnabled;
            case KEYSTROKES -> c.keysEnabled;
            case PING -> c.pingEnabled;
            case DIRECTION -> c.directionEnabled;
            case SPEED -> c.speedEnabled;
            case CLOCK -> c.clockEnabled;
            case SESSION -> c.sessionEnabled;
            default -> c.armorHudEnabled && !c.armorHudMoveAll && ArmorHud.partShown(m.armorPart);
        };
    }

    /** Where the module is drawn: always on the screen. */
    public static int getX(Module m) {
        return fitX(stored(m)[0], size(m)[0]);
    }

    public static int getY(Module m) {
        return fitY(stored(m)[1], size(m)[1]);
    }

    /** Moves it to a point of the screen. In the middle or close to the right or bottom edge it stays there in any window. */
    public static void setPos(Module m, int x, int y) {
        int[] size = size(m);
        store(m, keep(x, size[0], screenW()), keep(y, size[1], screenH()));
    }

    /** The position as it is in the settings (see fit). */
    public static int[] stored(Module m) {
        Config c = Config.get();
        return switch (m) {
            case FPS -> new int[]{c.fpsX, c.fpsY};
            case CPS -> new int[]{c.cpsX, c.cpsY};
            case MEDIA -> new int[]{c.mediaX, c.mediaY};
            case INVENTORY -> new int[]{c.invHudX, c.invHudY};
            case POTIONS -> new int[]{c.potionHudX, c.potionHudY};
            case ARMOR -> new int[]{c.armorHudX, c.armorHudY};
            case REACH -> new int[]{c.reachX, c.reachY};
            case SCOREBOARD -> new int[]{c.scoreboardX, c.scoreboardY};
            case TOTEMS -> new int[]{c.totemX, c.totemY};
            case COMBO -> new int[]{c.comboX, c.comboY};
            case COORDS -> new int[]{c.coordsX, c.coordsY};
            case KEYSTROKES -> new int[]{c.keysX, c.keysY};
            case PING -> new int[]{c.pingX, c.pingY};
            case DIRECTION -> new int[]{c.directionX, c.directionY};
            case SPEED -> new int[]{c.speedX, c.speedY};
            case CLOCK -> new int[]{c.clockX, c.clockY};
            case SESSION -> new int[]{c.sessionX, c.sessionY};
            default -> new int[]{c.armorPartX[m.armorPart], c.armorPartY[m.armorPart]};
        };
    }

    public static void store(Module m, int x, int y) {
        Config c = Config.get();
        switch (m) {
            case FPS -> { c.fpsX = x; c.fpsY = y; }
            case CPS -> { c.cpsX = x; c.cpsY = y; }
            case MEDIA -> { c.mediaX = x; c.mediaY = y; }
            case INVENTORY -> { c.invHudX = x; c.invHudY = y; }
            case POTIONS -> { c.potionHudX = x; c.potionHudY = y; }
            case ARMOR -> { c.armorHudX = x; c.armorHudY = y; }
            case REACH -> { c.reachX = x; c.reachY = y; }
            case SCOREBOARD -> { c.scoreboardX = x; c.scoreboardY = y; }
            case TOTEMS -> { c.totemX = x; c.totemY = y; }
            case COMBO -> { c.comboX = x; c.comboY = y; }
            case COORDS -> { c.coordsX = x; c.coordsY = y; }
            case KEYSTROKES -> { c.keysX = x; c.keysY = y; }
            case PING -> { c.pingX = x; c.pingY = y; }
            case DIRECTION -> { c.directionX = x; c.directionY = y; }
            case SPEED -> { c.speedX = x; c.speedY = y; }
            case CLOCK -> { c.clockX = x; c.clockY = y; }
            case SESSION -> { c.sessionX = x; c.sessionY = y; }
            default -> { c.armorPartX[m.armorPart] = x; c.armorPartY[m.armorPart] = y; }
        }
    }

    public static final int MIN_SCALE = 50;
    public static final int MAX_SCALE = 300;

    /** Size of the module in percent. The parts of the Armor HUD share one, unless they have a shape of their own. */
    public static int scale(Module m) {
        Config c = Config.get();
        int[] own = own(m);
        if (own != null) {
            return own[2];
        }
        return switch (m) {
            case INVENTORY -> c.invHudScale;
            case POTIONS -> c.potionHudScale;
            case SCOREBOARD -> c.scoreboardScale;
            case KEYSTROKES -> c.keysScale;
            case FPS, CPS, MEDIA, REACH, TOTEMS, COMBO, COORDS, PING, DIRECTION, SPEED, CLOCK, SESSION ->
                    c.hudScales.getOrDefault(key(m), 100);
            default -> c.armorHudScale;
        };
    }

    public static void setScale(Module m, int percent) {
        Config c = Config.get();
        int v = Math.max(MIN_SCALE, Math.min(MAX_SCALE, percent));
        int[] own = own(m);
        if (own != null) {
            c.hudShapes.put(key(m), new int[]{own[0], own[1], v});
            return;
        }
        switch (m) {
            case INVENTORY -> c.invHudScale = v;
            case POTIONS -> c.potionHudScale = v;
            case SCOREBOARD -> c.scoreboardScale = v;
            case KEYSTROKES -> c.keysScale = v;
            case FPS, CPS, MEDIA, REACH, TOTEMS, COMBO, COORDS, PING, DIRECTION, SPEED, CLOCK, SESSION -> {
                if (v == 100) {
                    c.hudScales.remove(key(m));
                } else {
                    c.hudScales.put(key(m), v);
                }
            }
            default -> c.armorHudScale = v;
        }
    }

    // ------------------------------------------------------------------ a shape of your own

    /** Smaller than this the text cannot be read. */
    private static final float MIN_CONTENT = 0.5f;

    /** The shape of the whole Armor HUD does not count while its parts are apart. */
    private static int[] own(Module m) {
        return m == Module.ARMOR && !Config.get().armorHudMoveAll ? null : storedShape(m);
    }

    /** Width and height on the screen, or null: the normal shape. */
    static int[] shape(Module m) {
        int[] s = own(m);
        return s == null ? null : new int[]{Math.max(1, HudKit.scaled(s[0], s[2])), Math.max(1, HudKit.scaled(s[1], s[2]))};
    }

    /** As in the settings: width, height, percent; or null. */
    public static int[] storedShape(Module m) {
        return Config.get().hudShapes.get(key(m));
    }

    public static void storeShape(Module m, int[] shape) {
        InfoHud.changed();
        if (shape == null) {
            Config.get().hudShapes.remove(key(m));
        } else {
            Config.get().hudShapes.put(key(m), shape);
        }
    }

    /**
     * Any width and height: what is in the box arranges itself, and is never squeezed. The sides stop where the text gets
     * too small to read, and where the box would be mostly empty.
     *
     * @param magnet close to the normal shape it becomes that one again, in another size
     * @return whether the width and the height were held back
     */
    public static boolean[] reshape(Module m, double w, double h, boolean magnet) {
        int[] normal = base(m);
        double by = (w * normal[0] + h * normal[1]) / (normal[0] * normal[0] + normal[1] * normal[1]);
        int percent = Math.abs(by - 1) <= 0.03 ? 100 : (int) Math.round(by * 100);
        if (magnet && Math.abs(w - by * normal[0]) <= 3 && Math.abs(h - by * normal[1]) <= 3 && percent >= MIN_SCALE && percent <= MAX_SCALE
                && (m.armorPart < 0 || percent == Config.get().armorHudScale)) { // that one belongs to all parts
            storeShape(m, null);
            setScale(m, percent);
            return new boolean[2];
        }
        HudLimit.Content content = (a, b) -> contentScale(m, a, b);
        // A longer compass shows more of the circle, so it may be as long as you like.
        float roomX = m == Module.DIRECTION ? 5f : Math.max(HudLimit.ROOM, 1.2f * HudLimit.room(content, normal[0], normal[1], true));
        float roomY = Math.max(HudLimit.ROOM, 1.2f * HudLimit.room(content, normal[0], normal[1], false));
        HudLimit.Fit fit = HudLimit.fit(content, Math.max(8, (int) Math.round(w)), Math.max(8, (int) Math.round(h)), MIN_CONTENT, roomX, roomY);
        storeShape(m, new int[]{fit.w(), fit.h(), 100});
        return new boolean[]{fit.wide(), fit.high()};
    }

    /** How big text and items are in a box of this size. */
    private static float contentScale(Module m, float w, float h) {
        return switch (m) {
            case MEDIA -> MediaLayout.of(Config.get(), w, h).scale();
            case INVENTORY -> InventoryHud.grid(w, h).scale();
            case POTIONS -> PotionHud.contentScale(w, h);
            case SCOREBOARD, KEYSTROKES -> Math.min(w / base(m)[0], h / base(m)[1]);
            case FPS, CPS, REACH -> HudText.grid(List.of(previewLine(m)), w, h).scale();
            case TOTEMS, COMBO, COORDS, PING, DIRECTION, SPEED, CLOCK, SESSION -> InfoHud.contentScale(m, w, h);
            default -> ArmorHud.contentScale(m.armorPart, w, h);
        };
    }

    private static String key(Module m) {
        return m.name().toLowerCase(Locale.ROOT);
    }

    public static String name(Module m) {
        return switch (m) {
            case FPS -> "FPS";
            case CPS -> "CPS";
            case MEDIA -> "Media";
            case INVENTORY -> "Inventory";
            case POTIONS -> "Potions";
            case REACH -> "Reach";
            case SCOREBOARD -> "Scoreboard";
            case TOTEMS -> "Totems";
            case COMBO -> "Combo";
            case COORDS -> "Coordinates";
            case KEYSTROKES -> "Keystrokes";
            case PING -> "Ping";
            case DIRECTION -> "Direction";
            case SPEED -> "Speed";
            case CLOCK -> "Clock";
            case SESSION -> "Session";
            default -> "Armor";
        };
    }

    /** Width and height of the module box, with the same placeholder values drawPreview uses. */
    public static int[] size(Module m) {
        int[] own = shape(m);
        if (own != null) {
            return own;
        }
        int[] b = base(m);
        return new int[]{HudKit.scaled(b[0], scale(m)), HudKit.scaled(b[1], scale(m))};
    }

    /** In the normal shape at 100%. */
    private static int[] base(Module m) {
        return switch (m) {
            case MEDIA -> new int[]{Config.get().mediaWidth, MediaLayout.height(Config.get())};
            case INVENTORY -> InventoryHud.base();
            case POTIONS -> PotionHud.base();
            case SCOREBOARD -> ScoreboardHud.base();
            case KEYSTROKES -> KeystrokesHud.base();
            case FPS, CPS, REACH -> {
                HudText.Line l = previewLine(m);
                Font font = Minecraft.getInstance().font;
                yield new int[]{boxWidth(font, l.label(), l.value(), l.sample()), boxHeight(font)};
            }
            case TOTEMS, COMBO, COORDS, PING, DIRECTION, SPEED, CLOCK, SESSION -> InfoHud.base(m);
            default -> ArmorHud.base(m.armorPart);
        };
    }

    /** Positions this close to the right or bottom edge are measured from it. */
    private static final int EDGE = 64;

    static int fitX(int x, int w) {
        return fit(x, w, screenW());
    }

    static int fitY(int y, int h) {
        return fit(y, h, screenH());
    }

    /**
     * From the settings to the screen, and never off it (smaller window or bigger GUI scale than when it was saved).
     * Below 0 is the middle; just below FAR is the distance to the right or bottom edge.
     */
    static int fit(int v, int size, int screen) {
        int last = screen - size;
        int at = v < 0 ? last / 2 : v > Config.FAR - EDGE ? last - (Config.FAR - v) : v;
        return Math.max(0, Math.min(at, last));
    }

    /** The other way round. */
    static int keep(int at, int size, int screen) {
        int last = screen - size;
        int toEnd = last - at;
        return at == last / 2 ? -1 : toEnd < EDGE && toEnd < at ? Config.FAR - Math.max(0, toEnd) : Math.max(0, at);
    }

    private static int screenW() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    private static int screenH() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    /** Draws a module at any position, whether or not it is enabled, with placeholder values. */
    public static void drawPreview(GuiGraphics g, Module m, int x, int y) {
        switch (m) {
            case MEDIA -> mediaBox(g, Minecraft.getInstance().font, x, y, "Song title", "Artist", true, 0.4f, MediaPlayer.CAN_ALL, Config.get());
            case INVENTORY -> InventoryHud.draw(g, x, y, 0f, true);
            case POTIONS -> PotionHud.draw(g, x, y, true);
            case SCOREBOARD -> ScoreboardHud.drawPreview(g, x, y);
            case KEYSTROKES -> KeystrokesHud.draw(g, x, y);
            case FPS, CPS, REACH -> textBox(g, m, x, y, previewLine(m));
            case TOTEMS, COMBO, COORDS, PING, DIRECTION, SPEED, CLOCK, SESSION -> InfoHud.draw(g, m, x, y);
            default -> ArmorHud.draw(g, m, x, y, true);
        }
    }

    private static HudText.Line previewLine(Module m) {
        Config cfg = Config.get();
        if (m == Module.FPS) {
            int fps = Minecraft.getInstance().getFps();
            return new HudText.Line("FPS", Integer.toString(fps), "000", fpsColor(cfg, fps));
        }
        if (m == Module.REACH) {
            return new HudText.Line("Reach", ReachDisplay.text(), ReachDisplay.sample());
        }
        return new HudText.Line("CPS", cfg.cpsShowRight ? "0 | 0" : "0", cfg.cpsShowRight ? "00 | 00" : "00");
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

        gameBox(g, Module.FPS, new HudText.Line("FPS", Integer.toString(shownFps), "000", fpsColor(cfg, shownFps)));
    }

    private static void renderCps(GuiGraphics g, DeltaTracker delta) {
        Config cfg = Config.get();
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();

        if (!cfg.cpsEnabled) {
            if (!cfg.keysEnabled) {
                LEFT.clear();
                RIGHT.clear();
            }
            return;
        }
        if (mc.screen instanceof HudEditScreen) {
            return; // the editor draws the modules itself
        }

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
        gameBox(g, Module.CPS, new HudText.Line("CPS", value, sample));
    }

    private static void renderReach(GuiGraphics g, DeltaTracker delta) {
        Config cfg = Config.get();
        Minecraft mc = Minecraft.getInstance();
        if (cfg.reachEnabled && ReachDisplay.visible() && !(mc.screen instanceof HudEditScreen)) {
            gameBox(g, Module.REACH, new HudText.Line("Reach", ReachDisplay.text(), ReachDisplay.sample()));
        }
    }

    private static void prune(ArrayDeque<Long> q, long now) {
        while (!q.isEmpty() && now - q.peekFirst() > 1000L) {
            q.pollFirst();
        }
    }

    // ------------------------------------------------------------------ media player

    static final int ACCENT = 0xFF3D8BFF;
    private static final int DISABLED = 0x60F2F4F7;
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

    private static void renderMedia(GuiGraphics g, DeltaTracker delta) {
        Config cfg = Config.get();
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
        // While the bar is dragged it follows the mouse; the song only jumps when the button is let go.
        float progress = MediaControls.isScrubbing(t) ? MediaControls.mouseFraction(cfg) : MediaPlayer.progress(t);
        mediaBox(g, mc.font, getX(Module.MEDIA), getY(Module.MEDIA), t.title(), t.artist(), t.playing(), progress, t.controls(), cfg);
    }

    /** Small card like the media widget of Lunar Client: icon tile, title, artist, thin progress bar. See MediaLayout. */
    private static void mediaBox(GuiGraphics g, Font font, int x, int y, String title, String artist,
                                 boolean playing, float progress, int controls, Config cfg) {
        int[] size = size(Module.MEDIA);
        if (cfg.mediaBackground) {
            HudKit.box(g, x, y, size[0], size[1], 4, BG);
        }
        MediaLayout l = MediaLayout.now();
        HudKit.push(g, x, y, l.scale());
        Draw.roundRect(g, l.iconX(), l.iconY(), 20, 20, 4, 0x30FFFFFF);
        Draw.icon(g, l.iconX() + 4.5f, l.iconY() + 4.5f, playing ? WHITE : LABEL, playing ? Draw.NOTE : Draw.PAUSE);

        String ti = FIT_TITLE.get(font, title == null || title.isBlank() ? "Unknown" : title, l.textW());
        String ar = FIT_ARTIST.get(font, artist == null || artist.isBlank() ? "Unknown artist" : artist, l.textW());
        g.drawString(font, ti, l.textX() + (l.centered() ? (l.textW() - font.width(ti)) / 2 : 0), l.textY(), WHITE, true);
        g.drawString(font, ar, l.textX() + (l.centered() ? (l.textW() - font.width(ar)) / 2 : 0), l.textY() + 11, LABEL, true);

        // Media controls: previous, play/pause, next.
        for (int i = 0; i < 3; i++) {
            Draw.Icon icon = i == 0 ? Draw.PREVIOUS : (i == 2 ? Draw.NEXT : (playing ? Draw.PAUSE : Draw.PLAY));
            boolean usable = (controls & MediaControls.CONTROL[i]) != 0; // greyed out when the player refuses it
            int bx = l.buttonX(i);
            boolean hovered = usable && MediaControls.overButton(i, cfg);
            Draw.roundRect(g, bx, l.buttonY(), MediaLayout.BUTTON, MediaLayout.BUTTON, 3, hovered ? 0x38FFFFFF : 0x18FFFFFF);
            Draw.icon(g, bx + 1.5f, l.buttonY() + 1.5f, usable ? WHITE : DISABLED, icon);
        }

        if (cfg.mediaProgress) {
            g.fill(l.barX(), l.barY(), l.barX() + l.barW(), l.barY() + 2, 0x40FFFFFF);
            int fw = progress <= 0f ? 0 : Math.round(l.barW() * Math.min(1f, progress));
            if (fw > 0) {
                g.fill(l.barX(), l.barY(), l.barX() + fw, l.barY() + 2, ACCENT);
            }
        }
        HudKit.pop(g);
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

    /** The box at its place, in its size. */
    private static void gameBox(GuiGraphics g, Module m, HudText.Line l) {
        int[] own = shape(m);
        Font font = Minecraft.getInstance().font;
        int w = own != null ? own[0] : HudKit.scaled(boxWidth(font, l.label(), l.value(), l.sample()), scale(m));
        int h = own != null ? own[1] : HudKit.scaled(boxHeight(font), scale(m));
        int[] at = stored(m);
        textBox(g, m, fitX(at[0], w), fitY(at[1], h), l);
    }

    private static void textBox(GuiGraphics g, Module m, int x, int y, HudText.Line l) {
        Config c = Config.get();
        boolean background = m == Module.FPS ? c.fpsBackground : m == Module.CPS ? c.cpsBackground : c.reachBackground;
        int[] own = shape(m);
        if (own != null) {
            HudText.draw(g, x, y, own, List.of(l), background);
            return;
        }
        HudKit.push(g, x, y, scale(m));
        box(g, Minecraft.getInstance().font, 0, 0, l.label(), l.value(), l.sample(), l.color(), background);
        HudKit.pop(g);
    }

    /** One module box: grey label on the left, value on the right. */
    private static void box(GuiGraphics g, Font font, int x, int y, String label, String value,
                            String sample, int valueColor, boolean background) {
        int w = boxWidth(font, label, value, sample);
        int h = boxHeight(font);

        if (background) {
            HudKit.box(g, x, y, w, h, 3, BG);
        }
        int textY = y + PAD_Y;
        g.drawString(font, label, x + PAD_X, textY, LABEL, true);
        g.drawString(font, value, x + w - PAD_X - font.width(value), textY, valueColor, true);
    }
}
