package com.resurgence.client.ui;

/*
 * Colors and proportions of the dark theme follow WalksyLib's panel:
 * https://github.com/Walksy/WalksyLib
 * MIT License, Copyright (c) 2026 Walksy. See THIRD_PARTY_NOTICES.txt.
 */

import com.resurgence.client.Config;
import com.resurgence.client.Keybinds;
import com.resurgence.client.hud.ArmorHud;
import com.resurgence.client.hud.CrosshairShape;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class MenuScreen extends Screen {
    /** MODS is the grid with all the mods, VISUAL the same grid with only the visual ones; FPS and CPS are the settings pages opened from the gear. */
    private enum Page { MODS, FPS, CPS, CROSSHAIR, MEDIA, INVENTORY, POTIONS, ARMOR, ZOOM, FULLBRIGHT, DARK_MODE, VISUAL, THEMES }

    private enum Kind { TOGGLE, STEPPER, CYCLE }

    private record Entry(String section, String label, String desc, Kind kind,
                         BooleanSupplier getB, Consumer<Boolean> setB,
                         IntSupplier getI, IntConsumer setI, int min, int max, int step, String[] names) {
        static Entry toggle(String section, String label, String desc, BooleanSupplier get, Consumer<Boolean> set) {
            return new Entry(section, label, desc, Kind.TOGGLE, get, set, null, null, 0, 0, 0, null);
        }

        static Entry stepper(String section, String label, IntSupplier get, IntConsumer set) {
            return new Entry(section, label, "", Kind.STEPPER, null, null, get, set, 0, 4000, STEP, null);
        }

        static Entry stepper(String section, String label, IntSupplier get, IntConsumer set,
                             int min, int max, int step) {
            return new Entry(section, label, "", Kind.STEPPER, null, null, get, set, min, max, step, null);
        }

        /** Click to go to the next choice (wraps around). The value is the index into names. */
        static Entry cycle(String section, String label, String desc, String[] names,
                           IntSupplier get, IntConsumer set) {
            return new Entry(section, label, desc, Kind.CYCLE, null, null, get, set, 0, names.length - 1, 1, names);
        }

        int height() {
            return kind == Kind.STEPPER ? 28 : 38;
        }
    }

    private record Placed(Entry e, int x, int y, int w, int h, boolean first) {}

    private record SectionHead(String title, int y) {}

    private record CardBox(int y, int h) {}

    /** One card of the mod grid. To add a mod: add a Page, its entries below, and one line here. */
    private record ModDef(String name, Page page, Draw.Icon icon,
                          BooleanSupplier enabled, Consumer<Boolean> setEnabled) {}

    private static final List<ModDef> MODS = List.of(
            new ModDef("FPS", Page.FPS, Draw.BARS,
                    () -> Config.get().fpsEnabled, v -> Config.get().fpsEnabled = v),
            new ModDef("CPS", Page.CPS, Draw.MOUSE,
                    () -> Config.get().cpsEnabled, v -> Config.get().cpsEnabled = v),
            new ModDef("Crosshair", Page.CROSSHAIR, Draw.CROSSHAIR,
                    () -> Config.get().crosshairEnabled, v -> Config.get().crosshairEnabled = v),
            new ModDef("Media Player", Page.MEDIA, Draw.NOTE,
                    () -> Config.get().mediaEnabled, v -> Config.get().mediaEnabled = v),
            new ModDef("Inventory HUD", Page.INVENTORY, Draw.GRID,
                    () -> Config.get().invHudEnabled, v -> Config.get().invHudEnabled = v),
            new ModDef("Potion HUD", Page.POTIONS, Draw.FLASK,
                    () -> Config.get().potionHudEnabled, v -> Config.get().potionHudEnabled = v),
            new ModDef("Armor HUD", Page.ARMOR, Draw.SHIELD,
                    () -> Config.get().armorHudEnabled, v -> Config.get().armorHudEnabled = v),
            new ModDef("Zoom", Page.ZOOM, Draw.SEARCH,
                    () -> Config.get().zoomEnabled, v -> Config.get().zoomEnabled = v),
            new ModDef("Fullbright", Page.FULLBRIGHT, Draw.HALF_CIRCLE,
                    () -> Config.get().fullbrightEnabled, v -> Config.get().fullbrightEnabled = v),
            new ModDef("Dark Mode", Page.DARK_MODE, Draw.MOON,
                    () -> Config.get().darkModeEnabled, v -> Config.get().darkModeEnabled = v));

    /** The cards of the Visual category. */
    private static final List<Page> VISUAL_PAGES =
            List.of(Page.CROSSHAIR, Page.ZOOM, Page.FULLBRIGHT, Page.DARK_MODE);

    // Layout
    private static final int PANEL_R = 18;
    private static final int MARGIN = 14;
    private static final int TOP_Y = 10;
    private static final int BODY_TOP = 42;
    private static final int SEARCH_W = 160;
    private static final int SEARCH_H = 18;
    private static final int RESET_GAP = 8;
    private static final int SIDEBAR_MARGIN = 8;
    private static final int SIDEBAR_PAD = 10;
    private static final int SIDEBAR_R = 10;
    private static final int ITEM_H = 20;
    private static final int ITEM_GAP = 2;
    private static final int BACK_W = 26;
    private static final int CARD_R = 6;
    private static final int TRACK_W = 30;
    private static final int TRACK_H = 13;
    private static final int STEP = 4;

    // Mod grid (like the reference: 3 columns, green border = on, red border = off)
    private static final int GRID_COLS = 3;
    private static final int GRID_GAP = 10;
    private static final int MOD_H = 30;
    private static final int GEAR_W = 28;
    private static final int HEAD_H = 44;          // title block above the options of a settings page
    private static final int ON_BORDER = 0xD03FB76F;
    private static final int OFF_BORDER = 0xD0C4384A;

    // Open animation (tweak these to taste)
    private static final long ANIM_MS = 300L;     // total duration
    private static final int GHOSTS = 2;          // number of trailing copies (the "motion blur"); each one costs a full redraw
    private static final float GHOST_LAG = 0.12f; // how far each copy lags behind, in animation progress
    private static final float GHOST_WEIGHT = 0.35f; // opacity of the strongest trailing copy
    private static final float START_SCALE = 0.92f;
    private static final float SLIDE_PX = 18f;    // starts this many pixels lower and slides up

    private static Page lastPage = Page.MODS;

    private final long openedAt = System.currentTimeMillis();

    private Page page = lastPage;
    private String searchText = "";
    private int scroll = 0;
    private boolean pendingRebuild = false;
    private boolean keepSearchFocus = false;
    private EditBox searchBox;

    private int px, py, pw, ph;       // panel
    private int bodyX, bodyY, bodyW, bodyH;
    private int sx, sy, sw, sh;       // right sidebar (client name + Mods / Themes)
    private int searchX, searchY, searchW, resetX, resetW;
    private int contentH;

    private final List<Placed> placed = new ArrayList<>();
    private final List<SectionHead> heads = new ArrayList<>();
    private final List<CardBox> cards = new ArrayList<>();
    private final List<ModDef> shown = new ArrayList<>();

    public MenuScreen() {
        super(Component.literal("Resurgence Client"));
    }

    // ------------------------------------------------------------------ options per page

    private static List<Entry> entriesFor(Page p) {
        Config c = Config.get();
        List<Entry> l = new ArrayList<>();
        if (p == Page.FPS) {
            l.add(Entry.toggle("General", "Enabled", "Show the FPS counter in game",
                    () -> c.fpsEnabled, v -> c.fpsEnabled = v));
            l.add(Entry.toggle("General", "Color by value", "Green above 60, yellow above 30, red below",
                    () -> c.fpsColorByValue, v -> c.fpsColorByValue = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the counter",
                    () -> c.fpsBackground, v -> c.fpsBackground = v));
        } else if (p == Page.CPS) {
            l.add(Entry.toggle("General", "Enabled", "Show your clicks per second",
                    () -> c.cpsEnabled, v -> c.cpsEnabled = v));
            l.add(Entry.toggle("General", "Show right click", "Display it as left | right, like 6 | 3",
                    () -> c.cpsShowRight, v -> c.cpsShowRight = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the counter",
                    () -> c.cpsBackground, v -> c.cpsBackground = v));
        } else if (p == Page.CROSSHAIR) {
            l.add(Entry.toggle("General", "Enabled", "Use this crosshair instead of the vanilla one",
                    () -> c.crosshairEnabled, v -> c.crosshairEnabled = v));
            l.add(Entry.cycle("General", "Style", "Shape of the crosshair", CrosshairShape.STYLES,
                    () -> c.crosshairStyle, v -> c.crosshairStyle = v));
            l.add(Entry.cycle("General", "Color", "Normal color", CrosshairShape.COLOR_NAMES,
                    () -> c.crosshairColor, v -> c.crosshairColor = v));
            l.add(Entry.stepper("General", "Opacity (%)", () -> c.crosshairOpacity, v -> c.crosshairOpacity = v, 10, 100, 10));
            l.add(Entry.stepper("Shape", "Length", () -> c.crosshairSize, v -> c.crosshairSize = v, 1, 40, 1));
            l.add(Entry.stepper("Shape", "Thickness", () -> c.crosshairThickness, v -> c.crosshairThickness = v, 1, 8, 1));
            l.add(Entry.stepper("Shape", "Gap", () -> c.crosshairGap, v -> c.crosshairGap = v, 0, 30, 1));
            l.add(Entry.toggle("Shape", "Outline", "Thin dark border so it stays visible on any block",
                    () -> c.crosshairOutline, v -> c.crosshairOutline = v));
            l.add(Entry.toggle("Shape", "Center dot", "Add a dot in the middle",
                    () -> c.crosshairCenterDot, v -> c.crosshairCenterDot = v));
            l.add(Entry.toggle("Effects", "Color on target", "Change color while an entity is under the crosshair",
                    () -> c.crosshairDynamicColor, v -> c.crosshairDynamicColor = v));
            l.add(Entry.cycle("Effects", "Target color", "Color used on a target", CrosshairShape.COLOR_NAMES,
                    () -> c.crosshairEntityColor, v -> c.crosshairEntityColor = v));
            l.add(Entry.toggle("Effects", "Attack flash", "Short flash every time you swing",
                    () -> c.crosshairAttackFlash, v -> c.crosshairAttackFlash = v));
            l.add(Entry.cycle("Effects", "Flash color", "Color of the flash", CrosshairShape.COLOR_NAMES,
                    () -> c.crosshairFlashColor, v -> c.crosshairFlashColor = v));
        } else if (p == Page.MEDIA) {
            l.add(Entry.toggle("General", "Enabled", "Show the song that is playing (Windows, or Linux with playerctl)",
                    () -> c.mediaEnabled, v -> c.mediaEnabled = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the player",
                    () -> c.mediaBackground, v -> c.mediaBackground = v));
            l.add(Entry.toggle("General", "Progress bar", "Thin bar with the position in the song",
                    () -> c.mediaProgress, v -> c.mediaProgress = v));
            l.add(Entry.stepper("General", "Width", () -> c.mediaWidth, v -> c.mediaWidth = v, 120, 260, 10));
        } else if (p == Page.INVENTORY) {
            l.add(Entry.toggle("General", "Enabled", "Show your main inventory on screen",
                    () -> c.invHudEnabled, v -> c.invHudEnabled = v));
            l.add(Entry.toggle("General", "Mini mode", "Small items without slot tiles",
                    () -> c.invHudMini, v -> c.invHudMini = v));
            l.add(Entry.toggle("General", "Vertical", "3 columns instead of 3 rows",
                    () -> c.invHudVertical, v -> c.invHudVertical = v));
            l.add(Entry.toggle("General", "Animated", "Bounce items you just picked up",
                    () -> c.invHudAnimated, v -> c.invHudAnimated = v));
            l.add(Entry.toggle("General", "Hide when empty", "Show nothing while the inventory is empty",
                    () -> c.invHudHideWhenEmpty, v -> c.invHudHideWhenEmpty = v));
            l.add(Entry.toggle("General", "Show with F3", "Keep it while the debug screen is open",
                    () -> c.invHudShowWithDebug, v -> c.invHudShowWithDebug = v));
            appearance(l, () -> c.invHudScale, v -> c.invHudScale = v,
                    () -> c.invHudBackground, v -> c.invHudBackground = v,
                    () -> c.invHudOpacity, v -> c.invHudOpacity = v);
        } else if (p == Page.POTIONS) {
            l.add(Entry.toggle("General", "Enabled", "Show your active effects",
                    () -> c.potionHudEnabled, v -> c.potionHudEnabled = v));
            l.add(Entry.toggle("General", "Mini mode", "Icons with duration bars",
                    () -> c.potionHudMini, v -> c.potionHudMini = v));
            l.add(Entry.toggle("General", "Horizontal", "Effects side by side",
                    () -> c.potionHudHorizontal, v -> c.potionHudHorizontal = v));
            l.add(Entry.stepper("General", "Gap", () -> c.potionHudGap, v -> c.potionHudGap = v, -5, 5, 1));
            l.add(Entry.stepper("General", "Full bar (seconds)",
                    () -> c.potionHudBarSeconds, v -> c.potionHudBarSeconds = v, 10, 600, 10));
            l.add(Entry.toggle("General", "Show hidden", "Also show effects that hide their icon",
                    () -> c.potionHudShowHidden, v -> c.potionHudShowHidden = v));
            l.add(Entry.toggle("General", "All levels", "Numbers above level 9 instead of an infinity sign",
                    () -> c.potionHudAllLevels, v -> c.potionHudAllLevels = v));
            l.add(Entry.toggle("General", "Show with F3", "Keep it while the debug screen is open",
                    () -> c.potionHudShowWithDebug, v -> c.potionHudShowWithDebug = v));
            appearance(l, () -> c.potionHudScale, v -> c.potionHudScale = v,
                    () -> c.potionHudBackground, v -> c.potionHudBackground = v,
                    () -> c.potionHudOpacity, v -> c.potionHudOpacity = v);
            BuiltInRegistries.MOB_EFFECT.listElements()
                    .sorted(Comparator.comparing(h -> h.value().getDisplayName().getString()))
                    .forEach(h -> {
                        String id = h.getRegisteredName();
                        l.add(Entry.toggle("Hidden effects", h.value().getDisplayName().getString(), "Never show this effect",
                                () -> c.potionHudHiddenEffects.contains(id), v -> {
                                    c.potionHudHiddenEffects.remove(id);
                                    if (v) {
                                        c.potionHudHiddenEffects.add(id);
                                    }
                                }));
                    });
        } else if (p == Page.ZOOM) {
            l.add(Entry.toggle("General", "Enabled", "Enable the Zoom module",
                    () -> c.zoomEnabled, v -> c.zoomEnabled = v));
            l.add(Entry.stepper("General", "Initial zoom", () -> c.zoomInitial,
                    v -> c.zoomInitial = v, 1, 20, 1));
            l.add(Entry.cycle("General", "Key behaviour", "Hold or toggle zoom",
                    new String[]{"Hold", "Toggle"},
                    () -> c.zoomKeyBehaviour.ordinal(),
                    v -> c.zoomKeyBehaviour = com.resurgence.client.zoom.ZoomOptions.KeyBehaviour.values()[v]));
            l.add(Entry.toggle("General", "Scroll zoom", "Change zoom with the scroll wheel",
                    () -> c.zoomScroll, v -> c.zoomScroll = v));
            l.add(Entry.toggle("General", "Affect hand FOV", "Apply zoom to the held item",
                    () -> c.zoomAffectHandFov, v -> c.zoomAffectHandFov = v));
            l.add(Entry.toggle("General", "Retain steps", "Remember the previous zoom level",
                    () -> c.zoomRetainSteps, v -> c.zoomRetainSteps = v));
            l.add(Entry.stepper("Scroll", "Scroll steps", () -> c.zoomScrollSteps,
                    v -> c.zoomScrollSteps = v, 1, 30, 1));
            l.add(Entry.stepper("Scroll", "Zoom per step", () -> c.zoomPerStep,
                    v -> c.zoomPerStep = v, 10, 500, 10));
            l.add(Entry.stepper("Scroll", "Smoothness", () -> c.zoomScrollSmoothness,
                    v -> c.zoomScrollSmoothness = v, 0, 100, 5));
        } else if (p == Page.FULLBRIGHT) {
            l.add(Entry.toggle("General", "Enabled", "Enable Fullbright",
                    () -> c.fullbrightEnabled, v -> c.fullbrightEnabled = v));
            l.add(Entry.stepper("General", "Gamma", () -> c.fullbrightGamma,
                    v -> c.fullbrightGamma = v, 100, 1500, 100));
            l.add(Entry.toggle("General", "Hide darkness", "Remove the Darkness effect locally",
                    () -> c.fullbrightHideDarkness, v -> c.fullbrightHideDarkness = v));
            l.add(Entry.stepper("General", "Fog brightness", () -> c.fullbrightFog,
                    v -> c.fullbrightFog = v, 0, 100, 10));
        } else if (p == Page.DARK_MODE) {
            l.add(Entry.toggle("General", "Enabled", "Dark menus and inventories, by nebulr",
                    () -> c.darkModeEnabled, v -> c.darkModeEnabled = v));
        } else if (p == Page.ARMOR) {
            l.add(Entry.toggle("General", "Enabled", "Show your equipment",
                    () -> c.armorHudEnabled, v -> c.armorHudEnabled = v));
            l.add(Entry.toggle("General", "Move all", "Off = place every part on its own in Edit HUD",
                    () -> c.armorHudMoveAll, v -> c.armorHudMoveAll = v));
            l.add(Entry.cycle("Damage", "Durability", "How durability is written", ArmorHud.DURABILITY_TYPES,
                    () -> c.armorHudDurability, v -> c.armorHudDurability = v));
            l.add(Entry.toggle("Damage", "Bars", "Durability bar on the item icon",
                    () -> c.armorHudBars, v -> c.armorHudBars = v));
            l.add(Entry.stepper("Damage", "Hide above (%)",
                    () -> c.armorHudHideAbove, v -> c.armorHudHideAbove = v, 0, 100, 5));
            l.add(Entry.toggle("Parts", "Helmet", "", () -> c.armorHudHelmet, v -> c.armorHudHelmet = v));
            l.add(Entry.toggle("Parts", "Chestplate", "", () -> c.armorHudChestplate, v -> c.armorHudChestplate = v));
            l.add(Entry.toggle("Parts", "Leggings", "", () -> c.armorHudLeggings, v -> c.armorHudLeggings = v));
            l.add(Entry.toggle("Parts", "Boots", "", () -> c.armorHudBoots, v -> c.armorHudBoots = v));
            l.add(Entry.toggle("Parts", "Main hand", "", () -> c.armorHudMainHand, v -> c.armorHudMainHand = v));
            l.add(Entry.toggle("Parts", "Off hand", "", () -> c.armorHudOffHand, v -> c.armorHudOffHand = v));
            l.add(Entry.toggle("Parts", "Arrows", "Arrows left in your inventory",
                    () -> c.armorHudArrows, v -> c.armorHudArrows = v));
            l.add(Entry.toggle("Parts", "Free slots", "Empty inventory slots",
                    () -> c.armorHudFreeSlots, v -> c.armorHudFreeSlots = v));
            l.add(Entry.toggle("Options", "Item count", "Total of the held item in your inventory",
                    () -> c.armorHudItemCount, v -> c.armorHudItemCount = v));
            l.add(Entry.toggle("Options", "Arrows without weapon", "Count arrows even without a bow in hand",
                    () -> c.armorHudArrowsWithoutWeapon, v -> c.armorHudArrowsWithoutWeapon = v));
            l.add(Entry.toggle("Options", "Show empty", "Icons for empty equipment slots",
                    () -> c.armorHudShowEmpty, v -> c.armorHudShowEmpty = v));
            l.add(Entry.toggle("Options", "Show with F3", "Keep it while the debug screen is open",
                    () -> c.armorHudShowWithDebug, v -> c.armorHudShowWithDebug = v));
            appearance(l, () -> c.armorHudScale, v -> c.armorHudScale = v,
                    () -> c.armorHudBackground, v -> c.armorHudBackground = v,
                    () -> c.armorHudOpacity, v -> c.armorHudOpacity = v);
        }
        return l;
    }

    /** Scale and background options shared by the three inventory HUDs. */
    private static void appearance(List<Entry> l, IntSupplier getScale, IntConsumer setScale,
                                   BooleanSupplier getBg, Consumer<Boolean> setBg,
                                   IntSupplier getOpacity, IntConsumer setOpacity) {
        l.add(Entry.stepper("Appearance", "Scale (%)", getScale, setScale, 50, 200, 10));
        l.add(Entry.toggle("Appearance", "Background", "Panel behind the HUD", getBg, setBg));
        l.add(Entry.stepper("Appearance", "Background opacity (%)", getOpacity, setOpacity, 0, 100, 10));
    }

    private void layout() {
        placed.clear();
        heads.clear();
        cards.clear();
        shown.clear();
        String q = searchText.trim().toLowerCase();

        if (isGrid()) {
            for (ModDef m : MODS) {
                if (page == Page.VISUAL && !VISUAL_PAGES.contains(m.page())) {
                    continue;
                }
                if (q.isEmpty() || m.name().toLowerCase().contains(q)) {
                    shown.add(m);
                }
            }
            int rows = (shown.size() + GRID_COLS - 1) / GRID_COLS;
            contentH = rows == 0 ? 0 : rows * (MOD_H + GRID_GAP) - GRID_GAP;
            return;
        }
        if (page == Page.THEMES) {
            contentH = 0;
            return;
        }

        int startY = bodyY - scroll;
        int y = startY + HEAD_H;
        String cur = null;
        int cardTop = 0;
        boolean first = true;

        for (Entry e : entriesFor(page)) {
            if (!q.isEmpty() && !(e.label().toLowerCase().contains(q)
                    || e.desc().toLowerCase().contains(q)
                    || e.section().toLowerCase().contains(q))) {
                continue;
            }
            if (!e.section().equals(cur)) {
                if (cur != null) {
                    cards.add(new CardBox(cardTop, y - cardTop));
                    y += 14;
                }
                heads.add(new SectionHead(e.section(), y));
                y += 20;
                cardTop = y;
                cur = e.section();
                first = true;
            }
            placed.add(new Placed(e, bodyX, y, bodyW, e.height(), first));
            first = false;
            y += e.height();
        }
        if (cur != null) {
            cards.add(new CardBox(cardTop, y - cardTop));
            y += 6;
        }
        contentH = y - startY;
    }

    // grid geometry
    private int modW() {
        return (bodyW - GRID_GAP * (GRID_COLS - 1)) / GRID_COLS;
    }

    private int modX(int i) {
        return bodyX + (i % GRID_COLS) * (modW() + GRID_GAP);
    }

    private int modY(int i) {
        return bodyY - scroll + (i / GRID_COLS) * (MOD_H + GRID_GAP);
    }

    // ------------------------------------------------------------------ setup

    private boolean isGrid() {
        return page == Page.MODS || page == Page.VISUAL;
    }

    private boolean isSettingsPage() {
        return !isGrid() && page != Page.THEMES;
    }

    private int itemY(int index) {
        return sy + 48 + index * (ITEM_H + ITEM_GAP);
    }

    @Override
    protected void init() {
        Draw.clearTextCache(); // fresh widths after a resize or a resource/font reload
        pw = Math.min(this.width - 16, 760);
        ph = Math.min(this.height - 16, 420);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;

        // sidebar on the left: client name on top, then Mods and Themes
        sw = (int) Math.max(112, Math.min(150, pw * 0.2));
        sx = px + SIDEBAR_MARGIN;
        sy = py + SIDEBAR_MARGIN;
        sh = ph - SIDEBAR_MARGIN * 2;

        // content area to the right of the sidebar
        bodyX = sx + sw + 18;
        bodyY = py + BODY_TOP;
        bodyW = px + pw - MARGIN - bodyX - 6;      // a few pixels stay free for the scroll bar
        bodyH = py + ph - 12 - bodyY;

        searchW = Math.min(SEARCH_W, bodyW + 6);
        searchX = bodyX + bodyW + 6 - searchW;
        searchY = py + TOP_Y;
        resetW = Draw.width(this.font, SmallCaps.display("Reset")) + 20; // measured with the font it is drawn in
        resetX = searchX - RESET_GAP - resetW;

        // One renderable draws the whole look. Buttons below are invisible click areas.
        Renderable all = (g, mx, my, pt) -> drawAnimated(g, mx, my);
        this.addRenderableOnly(all);

        // sidebar items
        hot(sx + SIDEBAR_PAD, itemY(0), sw - SIDEBAR_PAD * 2, ITEM_H, () -> go(Page.MODS));
        hot(sx + SIDEBAR_PAD, itemY(1), sw - SIDEBAR_PAD * 2, ITEM_H, () -> go(Page.THEMES));
        hot(sx + SIDEBAR_PAD, itemY(2), sw - SIDEBAR_PAD * 2, ITEM_H,
                () -> Minecraft.getInstance().setScreen(new HudEditScreen()));
        hot(sx + SIDEBAR_PAD, itemY(3), sw - SIDEBAR_PAD * 2, ITEM_H, () -> go(Page.VISUAL));

        // back arrow (settings pages only): returns to the mod grid
        if (isSettingsPage()) {
            hot(bodyX, searchY, BACK_W, SEARCH_H, () -> go(Page.MODS));
        }

        // reset (only on settings pages and themes)
        if (!isGrid()) {
            hot(resetX, searchY, resetW, SEARCH_H, this::resetPage);
        }

        searchBox = new EditBox(this.font, searchX + 24, searchY + 5, searchW - 30, 10, Component.literal("Search"));
        searchBox.setBordered(false);
        searchBox.setMaxLength(24);
        searchBox.setHint(Component.literal(SmallCaps.of("Search")));
        // setValue first, responder after: setValue calls the responder, which would trigger
        // another rebuild, and so on every frame.
        searchBox.setValue(searchText);
        searchBox.setResponder(s -> {
            if (!s.equals(searchText)) {
                searchText = s;
                scroll = 0;
                requestRebuild();
            }
        });
        this.addRenderableWidget(searchBox);
        if (keepSearchFocus) {
            this.setFocused(searchBox);
            keepSearchFocus = false;
        }

        layout();
        int max = Math.max(0, contentH - bodyH);
        if (scroll > max) {
            scroll = max;
            layout();
        }

        if (page == Page.THEMES) {
            int tw = (bodyW - 12) / 2;
            int ty = bodyY + 20;
            for (int i = 0; i < Theme.ALL.length; i++) {
                Theme th = Theme.ALL[i];
                hot(bodyX + i * (tw + 12), ty, tw, 104, () -> {
                    Config.get().theme = th.id();
                    Config.save();
                });
            }
        } else if (isGrid()) {
            int w = modW();
            for (int i = 0; i < shown.size(); i++) {
                ModDef m = shown.get(i);
                int x = modX(i);
                int y = modY(i);
                // click on the card toggles the mod, click on the gear opens its settings
                hotBody(x, y, w - GEAR_W, MOD_H, () -> {
                    m.setEnabled().accept(!m.enabled().getAsBoolean());
                    Config.save();
                });
                hotBody(x + w - GEAR_W, y, GEAR_W, MOD_H, () -> go(m.page()));
            }
        } else {
            for (Placed p : placed) {
                Entry e = p.e();
                if (e.kind() == Kind.TOGGLE) {
                    hotBody(p.x(), p.y(), p.w(), p.h(), () -> {
                        e.setB().accept(!e.getB().getAsBoolean());
                        Config.save();
                    });
                } else if (e.kind() == Kind.CYCLE) {
                    hotBody(p.x(), p.y(), p.w(), p.h(), () -> {
                        int n = e.max() + 1;
                        e.setI().accept((e.getI().getAsInt() + 1) % n);
                        Config.save();
                    });
                } else {
                    int plusX = p.x() + p.w() - 12 - 14;
                    int minusX = plusX - 56;
                    hotBody(minusX, p.y() + 7, 14, 14, () -> step(e, -e.step()));
                    hotBody(plusX, p.y() + 7, 14, 14, () -> step(e, e.step()));
                }
            }
        }
    }

    private static void step(Entry e, int d) {
        int v = Math.max(e.min(), Math.min(e.max(), e.getI().getAsInt() + d));
        e.setI().accept(v);
        Config.save();
    }

    /** Invisible button used only to catch clicks (the look is drawn by drawAll). */
    private void hot(int x, int y, int w, int h, Runnable action) {
        if (w <= 0 || h <= 0) {
            return;
        }
        Button b = Button.builder(Component.empty(), btn -> action.run())
                .bounds(x, y, w, h)
                .build();
        b.setAlpha(0f);
        this.addWidget(b); // clickable but never rendered (addRenderableWidget would draw it every frame)
    }

    /** Same as hot(), but clipped to the scrolling area. */
    private void hotBody(int x, int y, int w, int h, Runnable action) {
        int y1 = Math.max(y, bodyY);
        int y2 = Math.min(y + h, bodyY + bodyH);
        if (y2 - y1 > 0) {
            hot(x, y1, w, y2 - y1, action);
        }
    }

    private void requestRebuild() {
        keepSearchFocus = searchBox != null && searchBox.isFocused();
        pendingRebuild = true;
    }

    private void go(Page p) {
        if (p != page) {
            page = p;
            lastPage = p;
            scroll = 0;
            searchText = "";
            requestRebuild();
        }
    }

    private void resetPage() {
        if (page == Page.FPS) {
            Config.resetFps();
        } else if (page == Page.CPS) {
            Config.resetCps();
        } else if (page == Page.CROSSHAIR) {
            Config.resetCrosshair();
        } else if (page == Page.MEDIA) {
            Config.resetMedia();
        } else if (page == Page.INVENTORY) {
            Config.resetInventoryHud();
        } else if (page == Page.POTIONS) {
            Config.resetPotionHud();
        } else if (page == Page.ARMOR) {
            Config.resetArmorHud();
        } else if (page == Page.ZOOM) {
            Config d = new Config();
            Config c = Config.get();
            c.zoomEnabled = d.zoomEnabled;
            c.zoomInitial = d.zoomInitial;
            c.zoomInTime = d.zoomInTime;
            c.zoomOutTime = d.zoomOutTime;
            c.zoomInTransition = d.zoomInTransition;
            c.zoomOutTransition = d.zoomOutTransition;
            c.zoomAffectHandFov = d.zoomAffectHandFov;
            c.zoomRetainSteps = d.zoomRetainSteps;
            c.zoomScroll = d.zoomScroll;
            c.zoomScrollSteps = d.zoomScrollSteps;
            c.zoomPerStep = d.zoomPerStep;
            c.zoomScrollSmoothness = d.zoomScrollSmoothness;
            c.zoomKeyBehaviour = d.zoomKeyBehaviour;
            c.zoomKeybindScrolling = d.zoomKeybindScrolling;
            c.zoomRelativeSensitivity = d.zoomRelativeSensitivity;
            c.zoomRelativeBobbing = d.zoomRelativeBobbing;
            c.zoomCinematic = d.zoomCinematic;
            c.zoomSpyglassBehaviour = d.zoomSpyglassBehaviour;
            c.zoomOverlayVisibility = d.zoomOverlayVisibility;
            c.zoomSoundBehaviour = d.zoomSoundBehaviour;
            c.zoomSecondaryAmount = d.zoomSecondaryAmount;
            c.zoomSecondaryInTime = d.zoomSecondaryInTime;
            c.zoomSecondaryOutTime = d.zoomSecondaryOutTime;
            c.zoomSecondaryHideHud = d.zoomSecondaryHideHud;
            Config.save();
        } else if (page == Page.FULLBRIGHT) {
            Config d = new Config();
            Config c = Config.get();
            c.fullbrightEnabled = d.fullbrightEnabled;
            c.fullbrightGamma = d.fullbrightGamma;
            c.fullbrightHideDarkness = d.fullbrightHideDarkness;
            c.fullbrightFog = d.fullbrightFog;
            Config.save();
        } else if (page == Page.DARK_MODE) {
            Config.get().darkModeEnabled = new Config().darkModeEnabled;
            Config.save();
        } else if (page == Page.THEMES) {
            Config.get().theme = "default";
            Config.save();
        }
    }

    // ------------------------------------------------------------------ open animation

    private static float ease(float p) {
        float q = 1f - p;
        return 1f - q * q * q; // ease-out cubic
    }

    private float progress() {
        return Math.min(1f, (System.currentTimeMillis() - openedAt) / (float) ANIM_MS);
    }

    /**
     * Opening animation with a fake motion blur: the menu is drawn several times, each copy a little
     * earlier in the animation and more transparent, which leaves a short smear behind the movement.
     */
    private void drawAnimated(GuiGraphics g, int mx, int my) {
        float p = progress();
        if (p >= 1f || !Config.get().menuAnimation) {
            drawAll(g, mx, my);
            return;
        }
        int ccx = px + pw / 2;
        int ccy = py + ph / 2;
        try {
            int ghosts = Draw.quality() >= 2 ? GHOSTS : Math.min(1, GHOSTS); // balanced quality: one trailing copy
            for (int i = ghosts; i >= 0; i--) { // oldest copy first, the real one last (on top)
                float gp = p - i * GHOST_LAG;
                if (gp < 0f || (i > 0 && Draw.quality() == 0)) {
                    continue; // the low quality has no trailing copies
                }
                float e = ease(gp);
                float weight = (i == 0) ? 1f : GHOST_WEIGHT * (1f - (float) i / (ghosts + 1));
                Draw.alpha = e * weight;
                Draw.skipText = i > 0; // faint trailing copies don't need text
                float scale = START_SCALE + (1f - START_SCALE) * e;
                float dy = (1f - e) * SLIDE_PX;

                var pose = g.pose();
                pose.pushMatrix();
                pose.translate((float) ccx, ccy + dy);
                pose.scale(scale, scale);
                pose.translate((float) -ccx, (float) -ccy);
                if (i == 0) {
                    drawAll(g, mx, my);
                } else {
                    drawGhost(g);
                }
                pose.popMatrix();
            }
        } finally {
            Draw.alpha = 1f;
            Draw.skipText = false;
        }
    }

    // ------------------------------------------------------------------ drawing

    /**
     * Trailing copy of the open animation: only the two big surfaces. A full copy is thousands of
     * rectangles, and the faint smear behind the movement does not need the cards, rims and shadow.
     */
    private void drawGhost(GuiGraphics g) {
        Theme t = Theme.byId(Config.get().theme);
        Draw.roundRect(g, px, py, pw, ph, PANEL_R, t.panelBg());
        Draw.roundRect(g, sx, sy, sw, sh, SIDEBAR_R, t.sidebarBg());
    }

    private void drawAll(GuiGraphics g, int mx, int my) {
        Theme t = Theme.byId(Config.get().theme);
        drawFrame(g, t);
        drawSidebar(g, t, mx, my);
        drawTopRight(g, t, mx, my);
        if (page == Page.THEMES) {
            drawThemes(g, t, mx, my);
        } else if (isGrid()) {
            drawGrid(g, t, mx, my);
        } else {
            drawEntries(g, t, mx, my);
        }
    }

    /** Neutral border of a surface: lit glass edge on the glass theme, thin smooth line on the others. */
    private static void border(GuiGraphics g, Theme t, int x, int y, int w, int h, int r, int color) {
        if (t.glass()) {
            if (Draw.quality() > 0) { // the low quality keeps only the border of the main panel
                Draw.rim(g, x, y, w, h, r, color, 0.9f);
            }
        } else {
            Draw.roundOutline(g, x, y, w, h, r, color);
        }
    }

    private void drawFrame(GuiGraphics g, Theme t) {
        if (t.glass()) {
            // ReGlass look: soft shadow around the glass, then the glass, a sheen on top and a lit rim
            Draw.shadow(g, px, py, pw, ph, PANEL_R, 16f, 0.30f, 2f);
        }
        Draw.roundRect(g, px, py, pw, ph, PANEL_R, t.panelBg());
        if (t.glass()) {
            Draw.gradient(g, px + PANEL_R, py + 1, px + pw - PANEL_R, py + 26, 0x26FFFFFF, 0x00FFFFFF);
            Draw.rim(g, px, py, pw, ph, PANEL_R, t.panelBorder(), 1.0f);
            if (Draw.quality() >= 2) {
                Draw.rim(g, px + 1, py + 1, pw - 2, ph - 2, PANEL_R - 1, 0x30FFFFFF, 0.75f); // fresnel glow
            }
        } else {
            Draw.roundOutline(g, px, py, pw, ph, PANEL_R, t.panelBorder());
        }
    }

    private void drawSidebar(GuiGraphics g, Theme t, int mx, int my) {
        Draw.roundRect(g, sx, sy, sw, sh, SIDEBAR_R, t.sidebarBg());
        border(g, t, sx, sy, sw, sh, SIDEBAR_R, t.sidebarBorder());

        // client name
        scaledText(g, Component.literal(SmallCaps.display("Resurgence")).withStyle(ChatFormatting.BOLD),
                sx + SIDEBAR_PAD + 2, sy + 12, 1.25f, t.text());
        text(g, "Client", sx + SIDEBAR_PAD + 2, sy + 27, t.muted());
        Draw.fill(g, sx + SIDEBAR_PAD, sy + 40, sx + sw - SIDEBAR_PAD, sy + 41, t.divider());

        sideItem(g, t, mx, my, itemY(0), "Mods", Draw.WINDOW,
                page != Page.THEMES && page != Page.VISUAL);
        sideItem(g, t, mx, my, itemY(1), "Themes", Draw.HALF_CIRCLE, page == Page.THEMES);
        sideItem(g, t, mx, my, itemY(2), "Edit HUD", Draw.MOVE, false);
        sideItem(g, t, mx, my, itemY(3), "Visual", Draw.MOON, page == Page.VISUAL);
    }

    private void sideItem(GuiGraphics g, Theme t, int mx, int my, int y, String label,
                          Draw.Icon icon, boolean selected) {
        int x = sx + SIDEBAR_PAD;
        int w = sw - SIDEBAR_PAD * 2;
        if (selected) {
            Draw.roundRect(g, x, y, w, ITEM_H, 6, t.itemSelected());
            if (t.glass() && Draw.quality() >= 2) {
                Draw.rim(g, x, y, w, ITEM_H, 6, 0x60FFFFFF, 0.9f);
            }
        } else if (Draw.in(mx, my, x, y, w, ITEM_H)) {
            Draw.roundRect(g, x, y, w, ITEM_H, 6, t.itemHover());
        }
        int color = selected ? t.itemSelectedText() : t.text();
        Draw.icon(g, x + 8, y + 5, color, icon);
        textFit(g, label, x + 8 + 11 + 7, y + 6, color, w - (8 + 11 + 7) - 6);
    }

    private void drawTopRight(GuiGraphics g, Theme t, int mx, int my) {
        // back arrow
        if (isSettingsPage()) {
            Draw.roundRect(g, bodyX, searchY, BACK_W, SEARCH_H, SEARCH_H / 2, t.pill());
            if (Draw.in(mx, my, bodyX, searchY, BACK_W, SEARCH_H)) {
                Draw.roundRect(g, bodyX, searchY, BACK_W, SEARCH_H, SEARCH_H / 2, 0x20FFFFFF);
            }
            border(g, t, bodyX, searchY, BACK_W, SEARCH_H, SEARCH_H / 2, t.cardBorder());
            Draw.icon(g, bodyX + (BACK_W - 11) / 2, searchY + 4, t.text(), Draw.ARROW_LEFT);
        }

        // reset pill
        if (!isGrid()) {
            Draw.roundRect(g, resetX, searchY, resetW, SEARCH_H, SEARCH_H / 2, t.pill());
            if (Draw.in(mx, my, resetX, searchY, resetW, SEARCH_H)) {
                Draw.roundRect(g, resetX, searchY, resetW, SEARCH_H, SEARCH_H / 2, 0x20FFFFFF);
            }
            border(g, t, resetX, searchY, resetW, SEARCH_H, SEARCH_H / 2, t.cardBorder());
            ctext(g, "Reset", resetX + resetW / 2, searchY + 5, t.text());
        }

        // search field
        Draw.roundRect(g, searchX, searchY, searchW, SEARCH_H, SEARCH_H / 2, t.field());
        border(g, t, searchX, searchY, searchW, SEARCH_H, SEARCH_H / 2, t.cardBorder());
        Draw.icon(g, searchX + 9, searchY + 4, t.muted(), Draw.SEARCH);
    }

    private void drawGrid(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        int w = modW();
        for (int i = 0; i < shown.size(); i++) {
            ModDef m = shown.get(i);
            int x = modX(i);
            int y = modY(i);
            if (!visible(y, MOD_H)) {
                continue;
            }
            boolean on = m.enabled().getAsBoolean();

            Draw.roundRect(g, x, y, w, MOD_H, CARD_R, t.cardBg());
            boolean overCard = mouseInBody && Draw.in(mx, my, x, y, w, MOD_H);
            if (overCard) {
                Draw.roundRect(g, x, y, w, MOD_H, CARD_R, 0x10FFFFFF);
                if (mx >= x + w - GEAR_W) {
                    Draw.fill(g, x + w - GEAR_W + 1, y + 1, x + w - 3, y + MOD_H - 1, 0x12FFFFFF);
                }
            }
            if (overCard && t.glass()) {
                Draw.rim(g, x, y, w, MOD_H, CARD_R, 0x70FFFFFF, 1.2f);
            }
            Draw.roundOutline(g, x, y, w, MOD_H, CARD_R, on ? ON_BORDER : OFF_BORDER);

            Draw.icon(g, x + 10, y + (MOD_H - 11) / 2, t.muted(), m.icon());
            textFit(g, m.name(), x + 10 + 11 + 8, y + (MOD_H - 8) / 2, t.text(), w - (10 + 11 + 8) - GEAR_W - 4);

            Draw.fill(g, x + w - GEAR_W, y + 6, x + w - GEAR_W + 1, y + MOD_H - 6, t.divider());
            Draw.icon(g, x + w - GEAR_W + (GEAR_W - 11) / 2, y + (MOD_H - 11) / 2, t.text(), Draw.GEAR);
        }
        if (shown.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, bodyY + 24, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g);
    }

    /** False for something that is entirely above or below the scrolling area (nothing to draw, all fills saved). */
    private boolean visible(int y, int h) {
        return y + h > bodyY && y < bodyY + bodyH;
    }

    private void drawScrollBar(GuiGraphics g) {
        int max = contentH - bodyH;
        if (max > 0) {
            int thumbH = Math.max(16, bodyH * bodyH / contentH);
            int thumbY = bodyY + (bodyH - thumbH) * scroll / max;
            Draw.roundRect(g, bodyX + bodyW + 3, thumbY, 2, thumbH, 1, 0x50FFFFFF);
        }
    }

    private void drawEntries(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);

        // title block (scrolls with the page)
        String title;
        String desc;
        switch (page) {
            case FPS -> { title = "FPS Display"; desc = "Show your frame rate on screen."; }
            case CROSSHAIR -> { title = "Crosshair"; desc = "Shape, color and hit effects of your crosshair."; }
            case MEDIA -> { title = "Media Player"; desc = "Show the song you are listening to."; }
            case INVENTORY -> { title = "Inventory HUD"; desc = "See your inventory while you play."; }
            case POTIONS -> { title = "Potion HUD"; desc = "Active effects and time left."; }
            case ARMOR -> { title = "Armor HUD"; desc = "Equipment, durability, arrows and free slots."; }
            case ZOOM -> { title = "Zoom"; desc = "Customize your zoom behaviour and controls."; }
            case FULLBRIGHT -> { title = "Fullbright"; desc = "Adjust gamma, darkness and fog brightness."; }
            case DARK_MODE -> { title = "Dark Mode"; desc = "Default Dark Mode textures, no reload needed."; }
            default -> { title = "CPS"; desc = "Show how many times per second you click."; }
        }
        int hy = bodyY - scroll;
        Component c = Component.literal(SmallCaps.display(title)).withStyle(ChatFormatting.BOLD);
        scaledText(g, c, bodyX, hy, 1.7f, t.text());
        int titleW = (int) (Draw.width(this.font, c) * 1.7f);
        text(g, "By Resurgence", bodyX + titleW + 8, hy + 5, t.muted()); // same baseline as the big title
        textFit(g, desc, bodyX, hy + 21, t.muted(), bodyW - (page == Page.CROSSHAIR ? 50 : 0));
        if (page == Page.CROSSHAIR) {
            drawCrosshairPreview(g, t, bodyX + bodyW - 40, hy + 2);
        }

        for (CardBox cb : cards) {
            if (visible(cb.y(), cb.h())) {
                card(g, t, bodyX, cb.y(), bodyW, cb.h());
            }
        }
        for (SectionHead h : heads) {
            if (!visible(h.y(), 20)) {
                continue;
            }
            scaledText(g, Component.literal(SmallCaps.display(h.title())).withStyle(ChatFormatting.BOLD),
                    bodyX, h.y(), 1.25f, t.text());
        }
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        for (Placed p : placed) {
            if (visible(p.y(), p.h())) {
                drawRow(g, t, p, mx, my, mouseInBody);
            }
        }
        if (placed.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, bodyY + HEAD_H + 24, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g);
    }

    /** Live preview of the crosshair in a 36x36 box (drawn in real pixels, clipped to the box). */
    private void drawCrosshairPreview(GuiGraphics g, Theme t, int x, int y) {
        Config c = Config.get();
        Draw.roundRect(g, x, y, 36, 36, 6, 0xA0000000);
        border(g, t, x, y, 36, 36, 6, t.cardBorder());
        float s = Draw.guiScale();
        g.enableScissor(x + 1, y + 1, x + 35, y + 35);
        int body = CrosshairShape.withOpacity(CrosshairShape.color(c.crosshairColor), c.crosshairOpacity);
        int outline = CrosshairShape.withOpacity(0xE6000000, c.crosshairOpacity);
        CrosshairShape.draw(g, CrosshairShape.of(c), Math.round((x + 18) * s), Math.round((y + 18) * s), s, body, outline);
        g.disableScissor();
    }

    private void card(GuiGraphics g, Theme t, int x, int y, int w, int h) {
        Draw.roundRect(g, x, y, w, h, CARD_R, t.cardBg());
        if (t.glass()) {
            Draw.gradient(g, x + CARD_R, y + 1, x + w - CARD_R, y + 10, 0x1CFFFFFF, 0x00FFFFFF);
        }
        border(g, t, x, y, w, h, CARD_R, t.cardBorder());
    }

    private void drawRow(GuiGraphics g, Theme t, Placed p, int mx, int my, boolean mouseInBody) {
        Entry e = p.e();
        int x = p.x();
        int y = p.y();
        int w = p.w();
        int h = p.h();

        if (!p.first()) {
            Draw.fill(g, x + 12, y, x + w - 12, y + 1, t.divider());
        }

        if (e.kind() == Kind.TOGGLE) {
            if (mouseInBody && Draw.in(mx, my, x, y, w, h)) {
                Draw.fill(g, x + 3, y + 1, x + w - 3, y + h - 1, 0x0CFFFFFF);
            }
            int textW = w - 12 - TRACK_W - 12 - 10;
            textFit(g, e.label(), x + 12, y + 9, t.text(), textW);
            textFit(g, e.desc(), x + 12, y + 22, t.muted(), textW);

            boolean on = e.getB().getAsBoolean();
            int tx = x + w - 12 - TRACK_W;
            int ty = y + (h - TRACK_H) / 2;
            Draw.roundRect(g, tx, ty, TRACK_W, TRACK_H, TRACK_H / 2, on ? t.accent() : t.toggleOff());
            int knobW = 16;
            int knobH = TRACK_H - 2;
            int kx = on ? tx + TRACK_W - 1 - knobW : tx + 1;
            if (t.glass() && Draw.quality() >= 1) {
                Draw.rim(g, tx, ty, TRACK_W, TRACK_H, TRACK_H / 2, 0x50FFFFFF, 0.75f);
            }
            Draw.roundRect(g, kx, ty + 1, knobW, knobH, knobH / 2, t.knob());
        } else if (e.kind() == Kind.CYCLE) {
            if (mouseInBody && Draw.in(mx, my, x, y, w, h)) {
                Draw.fill(g, x + 3, y + 1, x + w - 3, y + h - 1, 0x0CFFFFFF);
            }
            String value = e.names()[Math.max(0, Math.min(e.max(), e.getI().getAsInt()))];
            int pillW = Draw.width(this.font, value) + 20;
            int pillX = x + w - 12 - pillW;
            int pillY = y + (h - 16) / 2;
            textFit(g, e.label(), x + 12, y + 9, t.text(), pillX - (x + 12) - 10);
            textFit(g, e.desc(), x + 12, y + 22, t.muted(), pillX - (x + 12) - 10);
            Draw.roundRect(g, pillX, pillY, pillW, 16, 8, t.pill());
            ctext(g, value, pillX + pillW / 2, pillY + 4, t.text());
        } else {
            int plusX = x + w - 12 - 14;
            int minusX = plusX - 56;
            textFit(g, e.label(), x + 12, y + 10, t.text(), minusX - (x + 12) - 8);
            circleButton(g, t, mx, my, mouseInBody, minusX, y + 7, false);
            circleButton(g, t, mx, my, mouseInBody, plusX, y + 7, true);
            ctext(g, Integer.toString(e.getI().getAsInt()), minusX + 14 + 21, y + 10, t.text());
        }
    }

    private void circleButton(GuiGraphics g, Theme t, int mx, int my, boolean mouseInBody,
                              int x, int y, boolean plus) {
        Draw.roundRect(g, x, y, 14, 14, 7, t.pill());
        if (mouseInBody && Draw.in(mx, my, x, y, 14, 14)) {
            Draw.roundRect(g, x, y, 14, 14, 7, 0x24FFFFFF);
        }
        Draw.icon(g, x + 1.5f, y + 1.5f, t.text(), plus ? Draw.PLUS : Draw.MINUS);
    }

    private void drawThemes(GuiGraphics g, Theme t, int mx, int my) {
        scaledText(g, Component.literal(SmallCaps.display("Menu theme")).withStyle(ChatFormatting.BOLD),
                bodyX, bodyY, 1.25f, t.text());

        int tw = (bodyW - 12) / 2;
        int ty = bodyY + 20;
        for (int i = 0; i < Theme.ALL.length; i++) {
            Theme th = Theme.ALL[i];
            int x = bodyX + i * (tw + 12);
            boolean selected = th.id().equals(t.id());

            Draw.roundRect(g, x, ty, tw, 104, CARD_R + 2, t.cardBg());
            if (!selected && Draw.in(mx, my, x, ty, tw, 104)) {
                Draw.roundRect(g, x, ty, tw, 104, CARD_R + 2, 0x0CFFFFFF);
            }
            if (selected) {
                Draw.roundOutline(g, x, ty, tw, 104, CARD_R + 2, t.accent(), 2f);
            } else {
                border(g, t, x, ty, tw, 104, CARD_R + 2, t.cardBorder());
            }

            preview(g, th, x + 7, ty + 7, tw - 14, 58);
            Draw.string(g, this.font, Component.literal(SmallCaps.display(th.name())).withStyle(ChatFormatting.BOLD),
                    x + 9, ty + 73, t.text());
            textFit(g, th.description(), x + 9, ty + 87, t.muted(), tw - 18);
        }
    }

    /** Tiny mock-up of the menu in the colors of a theme. */
    private void preview(GuiGraphics g, Theme th, int x, int y, int w, int h) {
        Draw.roundRect(g, x, y, w, h, 5, 0xFF0D1015);
        Draw.roundRect(g, x + 3, y + 3, w - 6, h - 6, 4, th.panelBg());
        if (th.glass()) {
            Draw.gradient(g, x + 7, y + 4, x + w - 7, y + 14, 0x26FFFFFF, 0x00FFFFFF);
        }
        // sidebar on the left
        int sbw = w / 4;
        Draw.roundRect(g, x + 6, y + 6, sbw, h - 12, 3, th.sidebarBg());
        Draw.roundRect(g, x + 8, y + 9, sbw - 4, 6, 2, th.itemSelected());
        // two mod cards with the gear divider
        int ox = x + 6 + sbw + 5;
        int areaW = w - (ox - x) - 7;
        int cw = (areaW - 6) / 2;
        for (int i = 0; i < 2; i++) {
            int cx = ox + i * (cw + 6);
            Draw.roundRect(g, cx, y + 10, cw, 14, 3, th.cardBg());
            Draw.roundOutline(g, cx, y + 10, cw, 14, 3, i == 0 ? ON_BORDER : OFF_BORDER);
            Draw.fill(g, cx + cw - 9, y + 13, cx + cw - 8, y + 21, th.divider());
        }
        // toggle row
        Draw.roundRect(g, ox, y + 30, areaW, 14, 3, th.cardBg());
        int tx = ox + areaW - 19;
        Draw.roundRect(g, tx, y + 34, 14, 7, 3, th.accent());
        Draw.roundRect(g, tx + 8, y + 35, 5, 5, 2, th.knob());
        Draw.roundOutline(g, x, y, w, h, 5, 0x22FFFFFF);
    }

    // ------------------------------------------------------------------ text helpers (all small caps)

    private void text(GuiGraphics g, String s, int x, int y, int color) {
        Draw.string(g, this.font, SmallCaps.display(s), x, y, color);
    }

    /** Like text(), but cut with "..." when it is wider than maxW. */
    private void textFit(GuiGraphics g, String s, int x, int y, int color, int maxW) {
        Draw.string(g, this.font, Draw.fit(this.font, SmallCaps.display(s), maxW), x, y, color);
    }

    private void ctext(GuiGraphics g, String s, int centerX, int y, int color) {
        String c = SmallCaps.display(s);
        Draw.string(g, this.font, c, centerX - Draw.width(this.font, c) / 2, y, color);
    }

    /** Draws text bigger than the vanilla size (used for titles and section headers). */
    private void scaledText(GuiGraphics g, Component c, int x, int y, float scale, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate((float) x, (float) y);
        pose.scale(scale, scale);
        Draw.string(g, this.font, c, 0, 0, color);
        pose.popMatrix();
    }

    // ------------------------------------------------------------------ screen behavior

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (pendingRebuild) {
            pendingRebuild = false;
            this.rebuildWidgets();
        }
        if (searchBox != null) {
            searchBox.visible = progress() >= 0.6f; // its hint text can't fade, so it appears near the end
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, contentH - bodyH);
        if (page != Page.THEMES && max > 0) {
            int ns = (int) Math.max(0, Math.min(max, scroll - scrollY * 14));
            if (ns != scroll) {
                scroll = ns;
                requestRebuild();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean typing = searchBox != null && searchBox.isFocused();
        if (!typing && Keybinds.OPEN != null && Keybinds.OPEN.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
 