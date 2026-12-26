package com.resurgence.client.ui;

/*
 * Colors and proportions of the dark theme follow WalksyLib's panel:
 * https://github.com/Walksy/WalksyLib
 * MIT License, Copyright (c) 2026 Walksy. See THIRD_PARTY_NOTICES.txt.
 */

import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.account.Accounts;
import com.resurgence.client.cosmetics.CosmeticPreview;
import com.resurgence.client.cosmetics.Capes;
import com.resurgence.client.cosmetics.Cosmetics;
import com.resurgence.client.hosting.Hosting;
import com.resurgence.client.modules.ReplayLink;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.modules.TournamentMode;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;
import com.resurgence.client.Keybinds;
import com.resurgence.client.Profiles;
import com.resurgence.client.glass.Glass;
import com.resurgence.client.glass.Material;
import com.resurgence.client.hud.ArmorHud;
import com.resurgence.client.hud.AttackReach;
import com.resurgence.client.hud.CrosshairHud;
import com.resurgence.client.hud.CrosshairMarks;
import com.resurgence.client.hud.CrosshairShape;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.hud.InfoHud;
import com.resurgence.client.modules.HitboxStyle;
import com.resurgence.client.modules.Hitboxes;
import com.resurgence.client.modules.MotionBlur;
import com.resurgence.client.modules.Session;
import com.resurgence.client.media.FilePicker;
import com.resurgence.client.media.MediaSource;
import com.resurgence.client.modules.ShieldImage;
import com.resurgence.client.modules.ShieldStatus;
import com.resurgence.client.sky.PackSkies;
import com.resurgence.client.sky.Sky;
import com.resurgence.client.sky.SkyPreset;
import com.resurgence.client.styles.AwerialCodes;
import com.resurgence.client.styles.StyleCategory;
import com.resurgence.client.styles.StyleLibrary;
import com.resurgence.client.styles.Styles;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;

import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public class MenuScreen extends Screen {
    /** MODS is the grid with all the mods; FPS and CPS are the settings pages opened from the gear. */
    enum Page { MODS, FPS, CPS, CROSSHAIR, MEDIA, INVENTORY, POTIONS, ARMOR, ZOOM, FULLBRIGHT,
        REACH, SCOREBOARD, MOTION_BLUR, NIGHT_VISION, FOG, LOW_FIRE, LOW_SHIELD,
        ITEM_SCALE, OVERLAYS, BOAT_MAP, RIPTIDE_SHIELD, GAMEMODE_SWITCHER, WINDOW_BORDER,
        TOTEM_COUNTER, COMBO, COORDS, CHAT_TIMESTAMPS, KEYSTROKES, PING,
        DIRECTION, SPEED, CLOCK, SESSION, HITBOXES, SIDE_SHIELD, SHIELD_STATUS, SHIELD_IMAGE, STYLES, STYLE, STYLE_OPTIONS, STYLE_CODES, VISUALS, WORLD, DEATHS,
        COSMETICS, CAPE, SELF, HOST, PROFILES, ACCOUNTS, STREAMER, TOURNAMENT, FLASHBACK, THEMES }

    /** The moving part of a toggle on the glass themes. */
    private static final Material KNOB = new Material(0xEEFFFFFF, 0.6f, 0.5f, 1f, 0.8f, 1f, 0f);

    enum Kind { TOGGLE, STEPPER, CYCLE, ACTION, COLOR, TEXT }

    record Entry(String section, String label, String desc, Kind kind,
                         BooleanSupplier getB, Consumer<Boolean> setB,
                         IntSupplier getI, IntConsumer setI, int min, int max, int step, String[] names,
                         Supplier<String> live, Runnable run, Consumer<String> setS) {
        Entry(String section, String label, String desc, Kind kind, BooleanSupplier getB, Consumer<Boolean> setB,
              IntSupplier getI, IntConsumer setI, int min, int max, int step, String[] names) {
            this(section, label, desc, kind, getB, setB, getI, setI, min, max, step, names, null, null, null);
        }

        /** Something to type. @param hint what is there while it is empty; max = letters */
        static Entry text(String section, String label, String desc, String hint, int max, Supplier<String> get, Consumer<String> set) {
            return new Entry(section, label, desc, Kind.TEXT, null, null, null, null, 0, max, 0, new String[] {hint}, get, null, set);
        }

        /** A button; the line below the name is asked for again every frame. */
        static Entry action(String section, String label, Supplier<String> live, String button, Runnable run) {
            return new Entry(section, label, "", Kind.ACTION, null, null, null, null, 0, 0, 0, new String[] {button}, live, run, null);
        }

        static Entry toggle(String section, String label, String desc, BooleanSupplier get, Consumer<Boolean> set) {
            return new Entry(section, label, desc, Kind.TOGGLE, get, set, null, null, 0, 0, 0, null);
        }

        static Entry stepper(String section, String label, IntSupplier get, IntConsumer set,
                             int min, int max, int step) {
            return new Entry(section, label, "", Kind.STEPPER, null, null, get, set, min, max, step, null);
        }

        /** All choices next to each other if there is room, or else in a list. The value is the index into names. */
        static Entry cycle(String section, String label, String desc, String[] names,
                           IntSupplier get, IntConsumer set) {
            return new Entry(section, label, desc, Kind.CYCLE, null, null, get, set, 0, names.length - 1, 1, names);
        }

        /** Opens the color picker; min is the color "Default" brings back. */
        static Entry color(String section, String label, String desc, IntSupplier get, IntConsumer set, int normal) {
            return new Entry(section, label, desc, Kind.COLOR, null, null, get, set, normal, 0, 0, null);
        }

        int height() {
            return kind == Kind.STEPPER ? 28 : 38;
        }
    }

    /** A card of the Visuals page: a ready-made sky, one from a pack, or the normal one. */
    private record SkyTile(String choice, String name, SkyPreset preset, Identifier picture, int x, int y) {}

    /** A card of the Cosmetics page; no id = nothing on the back. */
    private record WearTile(String id, String name, int x, int y) {}

    /** A card of the Accounts page; null = the one to add another. */
    private record AccountCard(Accounts.Account account, int x, int y) {}

    private record Placed(Entry e, int x, int y, int w, int h, boolean first) {}

    private record SectionHead(String title, int y) {}

    private record CardBox(int y, int h) {}

    /** One card of the mod grid. To add a mod: add a Page, its entries below, one line here, and its settings to Profiles. */
    private record ModDef(String name, Category category, Page page, Draw.Icon icon,
                          BooleanSupplier enabled, Consumer<Boolean> setEnabled) {}

    /** Where a mod is in the grid. View is what you see of the game; the Visuals page has the sky and the weather. */
    enum Category {
        HUD("HUD"), COMBAT("Combat"), VIEW("View"), TOOLS("Tools");

        final String label;

        Category(String label) {
            this.label = label;
        }
    }

    /** A card of the grid. */
    private record ModCard(ModDef mod, int x, int y) {}

    /** The one that is shown, null: all of them. Kept for the next time. */
    private static Category category;

    private static final List<ModDef> MODS = List.of(
            new ModDef("FPS", Category.HUD, Page.FPS, Draw.BARS,
                    () -> Config.get().fpsEnabled, v -> Config.get().fpsEnabled = v),
            new ModDef("CPS", Category.HUD, Page.CPS, Draw.MOUSE,
                    () -> Config.get().cpsEnabled, v -> Config.get().cpsEnabled = v),
            new ModDef("Crosshair", Category.COMBAT, Page.CROSSHAIR, Draw.CROSSHAIR,
                    () -> Config.get().crosshairEnabled, v -> Config.get().crosshairEnabled = v),
            new ModDef("Media Player", Category.HUD, Page.MEDIA, Draw.NOTE,
                    () -> Config.get().mediaEnabled, v -> Config.get().mediaEnabled = v),
            new ModDef("Inventory HUD", Category.HUD, Page.INVENTORY, Draw.GRID,
                    () -> Config.get().invHudEnabled, v -> Config.get().invHudEnabled = v),
            new ModDef("Potion HUD", Category.HUD, Page.POTIONS, Draw.FLASK,
                    () -> Config.get().potionHudEnabled, v -> Config.get().potionHudEnabled = v),
            new ModDef("Armor HUD", Category.HUD, Page.ARMOR, Draw.SHIELD,
                    () -> Config.get().armorHudEnabled, v -> Config.get().armorHudEnabled = v),
            new ModDef("Zoom", Category.VIEW, Page.ZOOM, Draw.SEARCH,
                    () -> Config.get().zoomEnabled, v -> Config.get().zoomEnabled = v),
            new ModDef("Fullbright", Category.VIEW, Page.FULLBRIGHT, Draw.HALF_CIRCLE,
                    () -> Config.get().fullbrightEnabled, v -> Config.get().fullbrightEnabled = v),
            new ModDef("Reach Display", Category.HUD, Page.REACH, Draw.RULER,
                    () -> Config.get().reachEnabled, v -> Config.get().reachEnabled = v),
            new ModDef("Scoreboard", Category.HUD, Page.SCOREBOARD, Draw.LIST,
                    () -> Config.get().scoreboardEnabled, v -> Config.get().scoreboardEnabled = v),
            new ModDef("Motion Blur", Category.VIEW, Page.MOTION_BLUR, Draw.SPEED,
                    () -> Config.get().motionBlurEnabled, v -> Config.get().motionBlurEnabled = v),
            new ModDef("No Night Vision", Category.VIEW, Page.NIGHT_VISION, Draw.NO_EYE,
                    () -> Config.get().nightVisionEnabled, v -> Config.get().nightVisionEnabled = v),
            new ModDef("Fog", Category.VIEW, Page.FOG, Draw.CLOUD,
                    () -> Config.get().fogEnabled, v -> Config.get().fogEnabled = v),
            new ModDef("Low Fire", Category.VIEW, Page.LOW_FIRE, Draw.FLAME,
                    () -> Config.get().lowFireEnabled, v -> Config.get().lowFireEnabled = v),
            new ModDef("Low Shield", Category.VIEW, Page.LOW_SHIELD, Draw.SHIELD,
                    () -> Config.get().lowShieldEnabled, v -> Config.get().lowShieldEnabled = v),
            new ModDef("Item Scaling", Category.VIEW, Page.ITEM_SCALE, Draw.SCALE,
                    () -> Config.get().itemScaleEnabled, v -> Config.get().itemScaleEnabled = v),
            new ModDef("Overlays", Category.VIEW, Page.OVERLAYS, Draw.LAYERS,
                    () -> Config.get().overlaysEnabled, v -> Config.get().overlaysEnabled = v),
            new ModDef("Boat Map", Category.TOOLS, Page.BOAT_MAP, Draw.MAP,
                    () -> Config.get().boatMapEnabled, v -> Config.get().boatMapEnabled = v),
            new ModDef("Riptide Shield Fix", Category.COMBAT, Page.RIPTIDE_SHIELD, Draw.TRIDENT,
                    () -> Config.get().riptideShieldEnabled, v -> Config.get().riptideShieldEnabled = v),
            new ModDef("Gamemode Switcher", Category.TOOLS, Page.GAMEMODE_SWITCHER, Draw.SWITCH,
                    () -> Config.get().gamemodeSwitcherEnabled, v -> Config.get().gamemodeSwitcherEnabled = v),
            new ModDef("Dark Window Border", Category.TOOLS, Page.WINDOW_BORDER, Draw.WINDOW,
                    () -> Config.get().windowBorderEnabled, v -> Config.get().windowBorderEnabled = v),
            new ModDef("Totem Counter", Category.HUD, Page.TOTEM_COUNTER, Draw.TOTEM,
                    () -> Config.get().totemEnabled, v -> Config.get().totemEnabled = v),
            new ModDef("Combo Counter", Category.HUD, Page.COMBO, Draw.SWORDS,
                    () -> Config.get().comboEnabled, v -> Config.get().comboEnabled = v),
            new ModDef("Coordinates", Category.HUD, Page.COORDS, Draw.PIN,
                    () -> Config.get().coordsEnabled, v -> Config.get().coordsEnabled = v),
            new ModDef("Chat Timestamps", Category.TOOLS, Page.CHAT_TIMESTAMPS, Draw.CHAT,
                    () -> Config.get().chatTimestampsEnabled, v -> Config.get().chatTimestampsEnabled = v),
            new ModDef("Keystrokes", Category.HUD, Page.KEYSTROKES, Draw.KEYS,
                    () -> Config.get().keysEnabled, v -> Config.get().keysEnabled = v),
            new ModDef("Ping", Category.HUD, Page.PING, Draw.SIGNAL,
                    () -> Config.get().pingEnabled, v -> Config.get().pingEnabled = v),
            new ModDef("Direction", Category.HUD, Page.DIRECTION, Draw.COMPASS,
                    () -> Config.get().directionEnabled, v -> Config.get().directionEnabled = v),
            new ModDef("Speedometer", Category.HUD, Page.SPEED, Draw.GAUGE,
                    () -> Config.get().speedEnabled, v -> Config.get().speedEnabled = v),
            new ModDef("Clock", Category.HUD, Page.CLOCK, Draw.CLOCK,
                    () -> Config.get().clockEnabled, v -> Config.get().clockEnabled = v),
            new ModDef("Session Timer", Category.HUD, Page.SESSION, Draw.HOURGLASS,
                    () -> Config.get().sessionEnabled, v -> Config.get().sessionEnabled = v),
            new ModDef("Custom Hitboxes", Category.COMBAT, Page.HITBOXES, Draw.CUBE,
                    () -> Config.get().hitboxEnabled, v -> Config.get().hitboxEnabled = v),
            new ModDef("Side Shield", Category.VIEW, Page.SIDE_SHIELD, Draw.SIDE_SHIELD,
                    () -> Config.get().sideShieldEnabled, v -> Config.get().sideShieldEnabled = v),
            new ModDef("Shield Status", Category.COMBAT, Page.SHIELD_STATUS, Draw.SHIELD_CHECK,
                    () -> Config.get().shieldStatusEnabled, v -> Config.get().shieldStatusEnabled = v),
            new ModDef("Streamer Mode", Category.TOOLS, Page.STREAMER, Draw.CAMERA,
                    () -> Config.get().streamerEnabled, v -> {
                        Config.get().streamerEnabled = v;
                        StreamerMode.refresh();
                    }),
            new ModDef("Tournament Mode", Category.TOOLS, Page.TOURNAMENT, Draw.TROPHY,
                    TournamentMode::active, v -> {
                        TournamentMode.set(v);
                        StreamerMode.refresh();
                    }),
            // Green = it is recording.
            new ModDef("Host World", Category.TOOLS, Page.HOST, Draw.GLOBE, Hosting::active, v -> Hosting.toggle()),
            new ModDef("Flashback", Category.TOOLS, Page.FLASHBACK, Draw.REPLAY, ReplayLink::recording, v -> ReplayLink.toggle()));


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

    // Mod grid (like the reference: up to 3 columns, green border = on, red border = off)
    private static final int GRID_COLS = 3;       // fewer when the names would not fit (small window)
    private static final int MOD_MIN_W = 115;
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

    // Styles tab
    private static final int TILE_H = 44;
    private static final int TILE_PIC = 36;

    /** A card of the Styles tab: a category (style is null) or one of its styles. */
    private record Tile(StyleCategory category, String style, String name, String from, int x, int y) {}

    private record Note(String text, int y) {}

    private static Page lastPage = Page.MODS;
    /** The category that Page.STYLE shows. */
    private static StyleCategory styleCategory = StyleCategory.CRYSTAL;

    private final long openedAt = System.currentTimeMillis();

    private Page page = lastPage;
    private String searchText = "";
    private int scroll = 0;
    private ReplayLink.State replayState = ReplayLink.state();
    private boolean pendingRebuild = false;
    private boolean rebuilding = false;
    private boolean keepSearchFocus = false;
    private int searchCursor = 0;
    private EditBox searchBox;

    private int px, py, pw, ph;       // panel
    private int bodyX, bodyY, bodyW, bodyH;
    private int sx, sy, sw, sh;       // right sidebar (client name + Mods / Themes)
    private int searchX, searchY, searchW, resetX, resetW, applyX, applyW;
    private int contentH;

    private final List<Placed> placed = new ArrayList<>();
    private final List<SectionHead> heads = new ArrayList<>();
    private final List<CardBox> cards = new ArrayList<>();
    private final List<ModCard> shown = new ArrayList<>();
    private final List<Tile> tiles = new ArrayList<>();
    private final List<Note> notes = new ArrayList<>();
    private StyleLibrary styles = new StyleLibrary();
    private int stylesVersion;
    private int codesVersion = AwerialCodes.version();
    private final List<SkyTile> skies = new ArrayList<>();
    private int skiesVersion;
    private final List<WearTile> wear = new ArrayList<>();
    private final List<AccountCard> people = new ArrayList<>();
    private Object hostState;
    private int accountsVersion;
    /** The account whose cross was pressed once; the second time removes it. */
    private UUID removing;

    public MenuScreen() {
        super(Component.literal("Resurgence Client"));
    }

    /** The screen to go back to, or null for the game (outside of a world: the main screen). */
    private Screen parent;

    /** The menu over another screen, which comes back when it is closed. */
    public static MenuScreen over(Screen parent) {
        MenuScreen m = new MenuScreen();
        m.parent = parent;
        return m;
    }

    /** The menu, opened at the accounts. */
    static MenuScreen accounts(Screen parent) {
        lastPage = Page.ACCOUNTS;
        return over(parent);
    }

    /** The menu, opened at the page for hosting. */
    public static MenuScreen hosting(Screen parent) {
        lastPage = Page.HOST;
        return over(parent);
    }

    // ------------------------------------------------------------------ options per page

    private static List<Entry> entriesFor(Page p) {
        Config d = new Config(); // for the "Default" of the color picker
        Config c = Config.get();
        List<Entry> l = new ArrayList<>();
        if (p == Page.VISUALS) {
            skyEntries(l, c);
        } else if (p == Page.WORLD) {
            Options.world(l, c);
        } else if (p == Page.DEATHS) {
            Options.deaths(l, c);
        } else if (p == Page.COSMETICS) {
            Options.cosmetics(l, c);
        } else if (p == Page.CAPE) {
            Options.cape(l, c, d);
        } else if (p == Page.STREAMER) {
            Options.streamer(l, c);
        } else if (p == Page.TOURNAMENT) {
            Options.tournament(l, c);
        } else if (p == Page.FLASHBACK) {
            Options.flashback(l);
        } else if (p == Page.SELF) {
            Options.self(l, c, d);
        } else if (p == Page.STYLE_OPTIONS) {
            Options.styleOptions(l, c);
        } else if (p == Page.STYLE_CODES) {
            Options.styleCodes(l);
        } else if (p == Page.HOST) {
            Options.host(l, c);
        } else if (p == Page.THEMES) {
            Options.title(l, c);
            String s = "Glass in the game";
            l.add(Entry.toggle(s, "Hotbar", "A pane of glass, and a selector that glides",
                    () -> c.glassHotbar, v -> c.glassHotbar = v));
            l.add(Entry.toggle(s, "Containers", "Inventory, chests, furnaces and the rest",
                    () -> c.glassContainers, v -> c.glassContainers = v));
            l.add(Entry.toggle(s, "Buttons and sliders", "In every screen of the game",
                    () -> c.glassButtons, v -> c.glassButtons = v));
            l.add(Entry.toggle(s, "Tooltips", "The box with the name of an item",
                    () -> c.glassTooltips, v -> c.glassTooltips = v));
            l.add(Entry.toggle(s, "HUDs", "The boxes behind the HUDs of this client",
                    () -> c.glassHuds, v -> c.glassHuds = v));
            s = "Look of the glass";
            l.add(Entry.cycle(s, "Quality", "High adds colors to the bent edges, low has no shadows",
                    new String[] {"Low", "Balanced", "High"}, () -> c.glassQuality, v -> c.glassQuality = v));
            l.add(Entry.stepper(s, "Frost (%)", () -> c.glassFrost, v -> c.glassFrost = v, 0, 200, 10));
            l.add(Entry.stepper(s, "Bending at the edges (%)", () -> c.glassRefraction, v -> c.glassRefraction = v, 0, 200, 10));
        } else if (p == Page.FPS) {
            l.add(Entry.toggle("General", "Enabled", "Show the FPS counter in game",
                    () -> c.fpsEnabled, v -> c.fpsEnabled = v));
            l.add(Entry.toggle("General", "Color by value", "Green above 60, yellow above 30, red below",
                    () -> c.fpsColorByValue, v -> c.fpsColorByValue = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the counter",
                    () -> c.fpsBackground, v -> c.fpsBackground = v));
            l.add(size("General", Hud.Module.FPS));
        } else if (p == Page.CPS) {
            l.add(Entry.toggle("General", "Enabled", "Show your clicks per second",
                    () -> c.cpsEnabled, v -> c.cpsEnabled = v));
            l.add(Entry.toggle("General", "Show right click", "Display it as left | right, like 6 | 3",
                    () -> c.cpsShowRight, v -> c.cpsShowRight = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the counter",
                    () -> c.cpsBackground, v -> c.cpsBackground = v));
            l.add(size("General", Hud.Module.CPS));
        } else if (p == Page.CROSSHAIR) {
            l.add(Entry.toggle("General", "Enabled", "Use this crosshair instead of the vanilla one",
                    () -> c.crosshairEnabled, v -> c.crosshairEnabled = v));
            l.add(Entry.cycle("General", "Style", "Shape of the crosshair", CrosshairShape.STYLES,
                    () -> c.crosshairStyle, v -> c.crosshairStyle = v));
            l.add(Entry.action("General", "Editor", () -> "Draw your own, 32 x 32 pixels", "Open",
                    () -> Minecraft.getInstance().setScreen(new CrosshairScreen(new MenuScreen()))));
            l.add(Entry.stepper("General", "Pixel size of the drawing", () -> c.crosshairPixel, v -> c.crosshairPixel = v, 1, 8, 1));
            l.add(Entry.color("General", "Color", "Normal color, not for a drawing",
                    () -> c.crosshairColor, v -> c.crosshairColor = v, d.crosshairColor));
            l.add(Entry.stepper("General", "Opacity (%)", () -> c.crosshairOpacity, v -> c.crosshairOpacity = v, 10, 100, 10));
            l.add(Entry.stepper("Shape", "Length", () -> c.crosshairSize, v -> c.crosshairSize = v, 1, 40, 1));
            l.add(Entry.stepper("Shape", "Thickness", () -> c.crosshairThickness, v -> c.crosshairThickness = v, 1, 8, 1));
            l.add(Entry.stepper("Shape", "Gap", () -> c.crosshairGap, v -> c.crosshairGap = v, 0, 30, 1));
            l.add(Entry.toggle("Shape", "Outline", "Thin dark border so it stays visible on any block",
                    () -> c.crosshairOutline, v -> c.crosshairOutline = v));
            l.add(Entry.toggle("Shape", "Center dot", "Add a dot in the middle",
                    () -> c.crosshairCenterDot, v -> c.crosshairCenterDot = v));
            l.add(Entry.cycle("Attack indicator", "Marks in reach", "Around the crosshair, while a click would hit something", CrosshairMarks.KINDS,
                    () -> c.crosshairReachMark, v -> c.crosshairReachMark = v));
            l.add(Entry.toggle("Attack indicator", "Color in reach", "The crosshair changes its color",
                    () -> c.crosshairDynamicColor, v -> c.crosshairDynamicColor = v));
            l.add(Entry.color("Attack indicator", "Indicator color", "For the marks and the crosshair",
                    () -> c.crosshairEntityColor, v -> c.crosshairEntityColor = v, d.crosshairEntityColor));
            l.add(Entry.cycle("Attack indicator", "Show for", "The reach is the real one of you and your weapon", AttackReach.WHO,
                    () -> c.crosshairReachWho, v -> c.crosshairReachWho = v));
            l.add(Entry.toggle("Attack indicator", "Only when charged", "Wait until the weapon hits with its full strength",
                    () -> c.crosshairReachCharged, v -> c.crosshairReachCharged = v));
            l.add(Entry.toggle("Effects", "Attack flash", "Short flash every time you swing",
                    () -> c.crosshairAttackFlash, v -> c.crosshairAttackFlash = v));
            l.add(Entry.color("Effects", "Flash color", "Color of the flash",
                    () -> c.crosshairFlashColor, v -> c.crosshairFlashColor = v, d.crosshairFlashColor));
        } else if (p == Page.MEDIA) {
            l.add(Entry.toggle("General", "Enabled", "Show the song that is playing (Windows, or Linux with playerctl)",
                    () -> c.mediaEnabled, v -> c.mediaEnabled = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the player",
                    () -> c.mediaBackground, v -> c.mediaBackground = v));
            l.add(size("General", Hud.Module.MEDIA));
            l.add(Entry.toggle("General", "Progress bar", "Thin bar with the position in the song",
                    () -> c.mediaProgress, v -> c.mediaProgress = v));
            l.add(Entry.stepper("General", "Width", () -> c.mediaWidth, v -> normal(Hud.Module.MEDIA, () -> c.mediaWidth = v), 120, 260, 10));
        } else if (p == Page.INVENTORY) {
            l.add(Entry.toggle("General", "Enabled", "Show your main inventory on screen",
                    () -> c.invHudEnabled, v -> c.invHudEnabled = v));
            l.add(Entry.toggle("General", "Mini mode", "Small items without slot tiles",
                    () -> c.invHudMini, v -> c.invHudMini = v));
            l.add(Entry.toggle("General", "Vertical", "3 columns instead of 3 rows",
                    () -> c.invHudVertical, v -> normal(Hud.Module.INVENTORY, () -> c.invHudVertical = v)));
            l.add(Entry.toggle("General", "Animated", "Bounce items you just picked up",
                    () -> c.invHudAnimated, v -> c.invHudAnimated = v));
            l.add(Entry.toggle("General", "Hide when empty", "Show nothing while the inventory is empty",
                    () -> c.invHudHideWhenEmpty, v -> c.invHudHideWhenEmpty = v));
            l.add(Entry.toggle("General", "Show with F3", "Keep it while the debug screen is open",
                    () -> c.invHudShowWithDebug, v -> c.invHudShowWithDebug = v));
            appearance(l, Hud.Module.INVENTORY,
                    () -> c.invHudBackground, v -> c.invHudBackground = v,
                    () -> c.invHudOpacity, v -> c.invHudOpacity = v);
        } else if (p == Page.POTIONS) {
            l.add(Entry.toggle("General", "Enabled", "Show your active effects",
                    () -> c.potionHudEnabled, v -> c.potionHudEnabled = v));
            l.add(Entry.toggle("General", "Mini mode", "Icons with duration bars",
                    () -> c.potionHudMini, v -> c.potionHudMini = v));
            l.add(Entry.toggle("General", "Horizontal", "Effects side by side",
                    () -> c.potionHudHorizontal, v -> normal(Hud.Module.POTIONS, () -> c.potionHudHorizontal = v)));
            l.add(Entry.stepper("General", "Gap", () -> c.potionHudGap, v -> c.potionHudGap = v, -5, 5, 1));
            l.add(Entry.stepper("General", "Full bar (seconds)",
                    () -> c.potionHudBarSeconds, v -> c.potionHudBarSeconds = v, 10, 600, 10));
            l.add(Entry.toggle("General", "Show hidden", "Also show effects that hide their icon",
                    () -> c.potionHudShowHidden, v -> c.potionHudShowHidden = v));
            l.add(Entry.toggle("General", "All levels", "Numbers above level 9 instead of an infinity sign",
                    () -> c.potionHudAllLevels, v -> c.potionHudAllLevels = v));
            l.add(Entry.toggle("General", "Show with F3", "Keep it while the debug screen is open",
                    () -> c.potionHudShowWithDebug, v -> c.potionHudShowWithDebug = v));
            appearance(l, Hud.Module.POTIONS,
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
            l.add(Entry.stepper("General", "Level", () -> c.fullbrightLevel, v -> c.fullbrightLevel = v, 1, 15, 1));
        } else if (p == Page.REACH) {
            l.add(Entry.toggle("General", "Enabled", "Distance of the last entity you attacked",
                    () -> c.reachEnabled, v -> c.reachEnabled = v));
            l.add(Entry.stepper("General", "Decimals", () -> c.reachDecimals, v -> c.reachDecimals = v, 0, 3, 1));
            l.add(Entry.stepper("General", "Hide after (seconds, 0 = never)", () -> c.reachHideAfter, v -> c.reachHideAfter = v, 0, 60, 1));
            l.add(Entry.toggle("General", "Background", "Dark box behind the number",
                    () -> c.reachBackground, v -> c.reachBackground = v));
            l.add(size("General", Hud.Module.REACH));
        } else if (p == Page.SCOREBOARD) {
            l.add(Entry.toggle("General", "Enabled", "Movable sidebar; off = the vanilla one",
                    () -> c.scoreboardEnabled, v -> c.scoreboardEnabled = v));
            l.add(Entry.toggle("General", "Hide scoreboard", "Show no sidebar at all",
                    () -> c.scoreboardHide, v -> c.scoreboardHide = v));
            l.add(Entry.toggle("General", "Numbers", "The red score on the right",
                    () -> c.scoreboardNumbers, v -> c.scoreboardNumbers = v));
            l.add(Entry.toggle("General", "Text shadow", "Shadow behind the text",
                    () -> c.scoreboardShadow, v -> c.scoreboardShadow = v));
            appearance(l, Hud.Module.SCOREBOARD,
                    () -> c.scoreboardBackground, v -> c.scoreboardBackground = v,
                    () -> c.scoreboardOpacity, v -> c.scoreboardOpacity = v);
        } else if (p == Page.MOTION_BLUR) {
            l.add(Entry.toggle("General", "Enabled", "Blur the world while you move",
                    () -> c.motionBlurEnabled, v -> c.motionBlurEnabled = v));
            l.add(Entry.cycle("General", "Algorithm", "Velocity adds no input lag", MotionBlur.ALGORITHMS,
                    () -> c.motionBlurAlgorithm, v -> c.motionBlurAlgorithm = v));
            l.add(Entry.stepper("General", "Strength (%)", () -> c.motionBlurStrength, v -> c.motionBlurStrength = v, 0, 200, 10));
            l.add(Entry.toggle("Velocity", "Refresh rate scaling", "Stronger when the FPS exceed your monitor",
                    () -> c.motionBlurRefreshScaling, v -> c.motionBlurRefreshScaling = v));
            l.add(Entry.cycle("Velocity", "Profile", "Weighted is smoother, and a bit blurrier", MotionBlur.PROFILES,
                    () -> c.motionBlurProfile, v -> c.motionBlurProfile = v));
        } else if (p == Page.NIGHT_VISION) {
            l.add(Entry.toggle("General", "Enabled", "Night Vision does not brighten the world",
                    () -> c.nightVisionEnabled, v -> c.nightVisionEnabled = v));
        } else if (p == Page.FOG) {
            l.add(Entry.toggle("General", "Enabled", "Hide the kinds of fog that are off below",
                    () -> c.fogEnabled, v -> c.fogEnabled = v));
            l.add(Entry.toggle("Show fog", "Atmospheric", "Fog of the distance and the Nether",
                    () -> c.fogAtmospheric, v -> c.fogAtmospheric = v));
            l.add(Entry.toggle("Show fog", "Water", "",
                    () -> c.fogWater, v -> c.fogWater = v));
            l.add(Entry.toggle("Show fog", "Lava", "",
                    () -> c.fogLava, v -> c.fogLava = v));
            l.add(Entry.toggle("Show fog", "Powder snow", "",
                    () -> c.fogPowderSnow, v -> c.fogPowderSnow = v));
            l.add(Entry.toggle("Show fog", "Blindness", "Fog of the effect",
                    () -> c.fogBlindness, v -> c.fogBlindness = v));
            l.add(Entry.toggle("Show fog", "Darkness", "Fog of the effect",
                    () -> c.fogDarkness, v -> c.fogDarkness = v));
        } else if (p == Page.LOW_FIRE) {
            l.add(Entry.toggle("General", "Enabled", "Move the fire on your screen",
                    () -> c.lowFireEnabled, v -> c.lowFireEnabled = v));
            l.add(Entry.stepper("General", "Offset", () -> c.lowFireOffset, v -> c.lowFireOffset = v, -100, 100, 5));
        } else if (p == Page.LOW_SHIELD) {
            l.add(Entry.toggle("General", "Enabled", "Move the shield in your hand",
                    () -> c.lowShieldEnabled, v -> c.lowShieldEnabled = v));
            l.add(Entry.stepper("General", "Offset", () -> c.lowShieldOffset, v -> c.lowShieldOffset = v, -100, 100, 5));
        } else if (p == Page.ITEM_SCALE) {
            l.add(Entry.toggle("General", "Enabled", "Make items smaller in your hand",
                    () -> c.itemScaleEnabled, v -> c.itemScaleEnabled = v));
            itemScales(l, c);
        } else if (p == Page.OVERLAYS) {
            l.add(Entry.toggle("General", "Enabled", "Use the options below",
                    () -> c.overlaysEnabled, v -> c.overlaysEnabled = v));
            l.add(Entry.toggle("Show", "Pumpkin", "Carved pumpkin on your head",
                    () -> c.overlaysPumpkin, v -> c.overlaysPumpkin = v));
            l.add(Entry.toggle("Show", "Spyglass", "Frame around the spyglass",
                    () -> c.overlaysSpyglass, v -> c.overlaysSpyglass = v));
            l.add(Entry.toggle("Show", "Elder guardian", "The ghost that jumps at the screen",
                    () -> c.overlaysElderGuardian, v -> c.overlaysElderGuardian = v));
            l.add(Entry.stepper("Totem", "Totem size (%)", () -> c.overlaysTotemSize, v -> c.overlaysTotemSize = v, 5, 100, 5));
        } else if (p == Page.BOAT_MAP) {
            l.add(Entry.toggle("General", "Enabled", "Keep the map in your hand visible while rowing",
                    () -> c.boatMapEnabled, v -> c.boatMapEnabled = v));
        } else if (p == Page.RIPTIDE_SHIELD) {
            l.add(Entry.toggle("General", "Enabled", "A riptide spin does not move your shield",
                    () -> c.riptideShieldEnabled, v -> c.riptideShieldEnabled = v));
        } else if (p == Page.GAMEMODE_SWITCHER) {
            l.add(Entry.toggle("General", "Enabled", "F3+F4 and F3+N without operator; the server must allow it",
                    () -> c.gamemodeSwitcherEnabled, v -> c.gamemodeSwitcherEnabled = v));
        } else if (p == Page.WINDOW_BORDER) {
            l.add(Entry.toggle("General", "Enabled", "Dark title bar of the game window (Windows 11)",
                    () -> c.windowBorderEnabled, v -> c.windowBorderEnabled = v));
        } else if (p == Page.TOTEM_COUNTER) {
            l.add(Entry.toggle("General", "Enabled", "Show how many totems you carry",
                    () -> c.totemEnabled, v -> c.totemEnabled = v));
            l.add(Entry.toggle("General", "Hide without totems", "Show nothing when you have none",
                    () -> c.totemHideEmpty, v -> c.totemHideEmpty = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the module",
                    () -> c.totemBackground, v -> c.totemBackground = v));
            l.add(size("General", Hud.Module.TOTEMS));
        } else if (p == Page.COMBO) {
            l.add(Entry.toggle("General", "Enabled", "Count the hits that did damage",
                    () -> c.comboEnabled, v -> c.comboEnabled = v));
            l.add(Entry.stepper("General", "Reset after (seconds, 0 = never)", () -> c.comboReset, v -> c.comboReset = v, 0, 30, 1));
            l.add(Entry.toggle("General", "Hide without combo", "Show nothing at zero",
                    () -> c.comboHideEmpty, v -> c.comboHideEmpty = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the module",
                    () -> c.comboBackground, v -> c.comboBackground = v));
            l.add(size("General", Hud.Module.COMBO));
        } else if (p == Page.COORDS) {
            l.add(Entry.toggle("General", "Enabled", "Show your position",
                    () -> c.coordsEnabled, v -> c.coordsEnabled = v));
            l.add(Entry.toggle("General", "One line", "X, Y and Z next to each other",
                    () -> c.coordsOneLine, v -> normal(Hud.Module.COORDS, () -> c.coordsOneLine = v)));
            l.add(Entry.toggle("General", "Decimals", "One digit after the point",
                    () -> c.coordsDecimals, v -> c.coordsDecimals = v));
            l.add(Entry.toggle("General", "Nether position", "The matching place in the other dimension",
                    () -> c.coordsOther, v -> c.coordsOther = v));
            l.add(Entry.toggle("General", "Biome", "Name of the biome you are in",
                    () -> c.coordsBiome, v -> c.coordsBiome = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the module",
                    () -> c.coordsBackground, v -> c.coordsBackground = v));
            l.add(size("General", Hud.Module.COORDS));
        } else if (p == Page.CHAT_TIMESTAMPS) {
            l.add(Entry.toggle("General", "Enabled", "Applies to new messages",
                    () -> c.chatTimestampsEnabled, v -> c.chatTimestampsEnabled = v));
            l.add(Entry.toggle("General", "24 hours", "Off = AM and PM",
                    () -> c.chatTimestamps24h, v -> c.chatTimestamps24h = v));
            l.add(Entry.toggle("General", "Seconds", "Also show the seconds",
                    () -> c.chatTimestampsSeconds, v -> c.chatTimestampsSeconds = v));
        } else if (p == Page.KEYSTROKES) {
            l.add(Entry.toggle("General", "Enabled", "Show your movement keys and clicks",
                    () -> c.keysEnabled, v -> c.keysEnabled = v));
            l.add(Entry.toggle("Keys", "Mouse buttons", "Left and right click",
                    () -> c.keysMouse, v -> c.keysMouse = v));
            l.add(Entry.toggle("Keys", "CPS", "Clicks per second under the mouse buttons",
                    () -> c.keysCps, v -> c.keysCps = v));
            l.add(Entry.toggle("Keys", "Space bar", "",
                    () -> c.keysSpace, v -> c.keysSpace = v));
            l.add(size("Appearance", Hud.Module.KEYSTROKES));
            l.add(Entry.stepper("Appearance", "Background opacity (%)", () -> c.keysOpacity, v -> c.keysOpacity = v, 0, 100, 10));
        } else if (p == Page.PING) {
            l.add(Entry.toggle("General", "Enabled", "The value of the player list (Tab)",
                    () -> c.pingEnabled, v -> c.pingEnabled = v));
            l.add(Entry.toggle("General", "Color by value", "Green, yellow or red",
                    () -> c.pingColor, v -> c.pingColor = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the module",
                    () -> c.pingBackground, v -> c.pingBackground = v));
            l.add(size("General", Hud.Module.PING));
        } else if (p == Page.DIRECTION) {
            l.add(Entry.toggle("General", "Enabled", "Show the direction you look at",
                    () -> c.directionEnabled, v -> c.directionEnabled = v));
            l.add(Entry.cycle("General", "Style", "Sliding compass or the name", InfoHud.DIRECTION_STYLES,
                    () -> c.directionStyle, v -> normal(Hud.Module.DIRECTION, () -> c.directionStyle = v)));
            l.add(Entry.toggle("General", "Degrees", "0 = north, 90 = east",
                    () -> c.directionDegrees, v -> c.directionDegrees = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the module",
                    () -> c.directionBackground, v -> c.directionBackground = v));
            l.add(size("General", Hud.Module.DIRECTION));
        } else if (p == Page.SPEED) {
            l.add(Entry.toggle("General", "Enabled", "On foot, riding or flying",
                    () -> c.speedEnabled, v -> c.speedEnabled = v));
            l.add(Entry.cycle("General", "Unit", "One block is one meter", InfoHud.SPEED_UNITS,
                    () -> c.speedUnit, v -> c.speedUnit = v));
            l.add(Entry.toggle("General", "Vertical speed", "Also count falling and climbing",
                    () -> c.speedVertical, v -> c.speedVertical = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the module",
                    () -> c.speedBackground, v -> c.speedBackground = v));
            l.add(size("General", Hud.Module.SPEED));
        } else if (p == Page.CLOCK) {
            l.add(Entry.toggle("General", "Enabled", "Show the time",
                    () -> c.clockEnabled, v -> c.clockEnabled = v));
            l.add(Entry.cycle("General", "Time", "Of your PC or of the world", InfoHud.CLOCK_SOURCES,
                    () -> c.clockSource, v -> c.clockSource = v));
            l.add(Entry.toggle("General", "24 hours", "Off = AM and PM",
                    () -> c.clock24h, v -> c.clock24h = v));
            l.add(Entry.toggle("General", "Seconds", "Real time only",
                    () -> c.clockSeconds, v -> c.clockSeconds = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the module",
                    () -> c.clockBackground, v -> c.clockBackground = v));
            l.add(size("General", Hud.Module.CLOCK));
        } else if (p == Page.SESSION) {
            l.add(Entry.toggle("General", "Enabled", "Show your play time",
                    () -> c.sessionEnabled, v -> c.sessionEnabled = v));
            l.add(Entry.cycle("General", "Count from", "Start of the game, or joining this world", Session.SINCE,
                    () -> c.sessionSince, v -> c.sessionSince = v));
            l.add(Entry.toggle("General", "Background", "Dark box behind the module",
                    () -> c.sessionBackground, v -> c.sessionBackground = v));
            l.add(size("General", Hud.Module.SESSION));
        } else if (p == Page.HITBOXES) {
            l.add(Entry.toggle("General", "Enabled", "Replaces the hitboxes of F3+B",
                    () -> c.hitboxEnabled, v -> c.hitboxEnabled = v));
            l.add(Entry.cycle("General", "Show", "Always, or switched with F3+B", Hitboxes.SHOW,
                    () -> c.hitboxShow, v -> c.hitboxShow = v));
            l.add(Entry.toggle("General", "Your own hitbox", "Only seen in third person",
                    () -> c.hitboxSelf, v -> c.hitboxSelf = v));
            l.add(Entry.toggle("General", "Players only while gliding", "Hide players that do not fly with elytra",
                    () -> c.hitboxGliding, v -> c.hitboxGliding = v));
            l.add(Entry.toggle("General", "Team colors", "Lines in the color of the player's team",
                    () -> c.hitboxTeams, v -> c.hitboxTeams = v));
            hitboxStyle(l, c);
        } else if (p == Page.SIDE_SHIELD) {
            l.add(Entry.toggle("General", "Enabled", "The shield lies on its side and covers less, no reload needed",
                    () -> c.sideShieldEnabled, v -> c.sideShieldEnabled = v));
            l.add(Entry.toggle("General", "Smooth", "Glide between resting and blocking",
                    () -> c.sideShieldSmooth, v -> c.sideShieldSmooth = v));
            l.add(Entry.stepper("General", "Time (ms)", () -> c.sideShieldTime, v -> c.sideShieldTime = v, 40, 500, 20));
        } else if (p == Page.SHIELD_IMAGE) {
            l.add(Entry.toggle("General", "Enabled", "Your own picture, GIF or video on the shield. Only you see it",
                    () -> c.shieldImageEnabled, v -> c.shieldImageEnabled = v));
            l.add(Entry.cycle("General", "Shields of", "Whose shields get the picture", ShieldImage.PLAYERS,
                    () -> c.shieldImagePlayers, v -> c.shieldImagePlayers = v));
            source(l, "Picture", false);
            l.add(Entry.cycle("Look", "Fit", "Fill cuts off what does not fit", ShieldImage.FITS, () -> c.shieldImageFit, v -> c.shieldImageFit = v));
            l.add(Entry.stepper("Look", "Cut: left to right (%)", () -> c.shieldImageAcross, v -> c.shieldImageAcross = v, 0, 100, 5));
            l.add(Entry.stepper("Look", "Cut: top to bottom (%)", () -> c.shieldImageDown, v -> c.shieldImageDown = v, 0, 100, 5));
            l.add(Entry.stepper("Look", "Opacity (%)", () -> c.shieldImageOpacity, v -> c.shieldImageOpacity = v, 10, 100, 10));
            l.add(Entry.toggle("Look", "Cover the rim", "Shield Status only shows on the edges then",
                    () -> c.shieldImageFull, v -> c.shieldImageFull = v));
            l.add(Entry.toggle("Look", "Inside too", "The side you see in first person",
                    () -> c.shieldImageInside, v -> c.shieldImageInside = v));
            l.add(Entry.toggle("While disabled", "Another picture", "After it was hit with an axe",
                    () -> c.shieldImageOther, v -> c.shieldImageOther = v));
            source(l, "While disabled", true);
        } else if (p == Page.SHIELD_STATUS) {
            l.add(Entry.toggle("General", "Enabled", "Colors shields by what they can do",
                    () -> c.shieldStatusEnabled, v -> c.shieldStatusEnabled = v));
            l.add(Entry.cycle("General", "Shields of", "Whose shields get a color", ShieldStatus.PLAYERS,
                    () -> c.shieldStatusPlayers, v -> c.shieldStatusPlayers = v));
            l.add(Entry.toggle("General", "Fade", "From disabled back to ready as the cooldown ends",
                    () -> c.shieldStatusFade, v -> c.shieldStatusFade = v));
            l.add(Entry.toggle("General", "Gray shield", "Shows the colors as they are, without the brown of the wood",
                    () -> c.shieldStatusGray, v -> c.shieldStatusGray = v));
            l.add(Entry.toggle("Ready", "Ready", "While it can block", () -> c.shieldStatusReady, v -> c.shieldStatusReady = v));
            l.add(Entry.color("Ready", "Color", "Palette, RGB or rainbow", () -> c.shieldStatusReadyColor, v -> c.shieldStatusReadyColor = v, d.shieldStatusReadyColor));
            l.add(Entry.toggle("Disabled", "Disabled", "After it was hit with an axe", () -> c.shieldStatusDisabled, v -> c.shieldStatusDisabled = v));
            l.add(Entry.color("Disabled", "Color", "Palette, RGB or rainbow", () -> c.shieldStatusDisabledColor, v -> c.shieldStatusDisabledColor = v, d.shieldStatusDisabledColor));
            l.add(Entry.toggle("Raising", "Raising", "Going up, not blocking yet", () -> c.shieldStatusRaising, v -> c.shieldStatusRaising = v));
            l.add(Entry.color("Raising", "Color", "Palette, RGB or rainbow", () -> c.shieldStatusRaisingColor, v -> c.shieldStatusRaisingColor = v, d.shieldStatusRaisingColor));
            l.add(Entry.toggle("Blocking", "Blocking", "While it blocks", () -> c.shieldStatusBlocking, v -> c.shieldStatusBlocking = v));
            l.add(Entry.color("Blocking", "Color", "Palette, RGB or rainbow", () -> c.shieldStatusBlockingColor, v -> c.shieldStatusBlockingColor = v, d.shieldStatusBlockingColor));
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
            appearance(l, Hud.Module.ARMOR,
                    () -> c.armorHudBackground, v -> c.armorHudBackground = v,
                    () -> c.armorHudOpacity, v -> c.armorHudOpacity = v);
        }
        return l;
    }

    /** The rows that choose a file or link for the shield. */
    private static void skyEntries(List<Entry> l, Config c) {
        String s = "Look";
        l.add(Entry.stepper(s, "Color shift (degrees)", () -> c.skyHue, v -> c.skyHue = v, 0, 350, 10));
        l.add(Entry.stepper(s, "Saturation (%)", () -> c.skySaturation, v -> c.skySaturation = v, 0, 200, 10));
        l.add(Entry.stepper(s, "Brightness (%)", () -> c.skyBrightness, v -> c.skyBrightness = v, 10, 200, 10));
        l.add(Entry.stepper(s, "Opacity (%)", () -> c.skyOpacity, v -> c.skyOpacity = v, 10, 100, 10));
        l.add(Entry.toggle(s, "Fog in the color of the sky", "Far land melts into the horizon. Ready-made skies only",
                () -> c.skyFog, v -> c.skyFog = v));
        l.add(Entry.cycle(s, "Detail", "Of the ready-made skies: lower is faster", Sky.DETAIL, () -> c.skyDetail, v -> c.skyDetail = v));
        s = "Movement";
        l.add(Entry.stepper(s, "Animation speed (%)", () -> c.skySpeed, v -> c.skySpeed = v, 0, 500, 25));
        l.add(Entry.stepper(s, "Spin (degrees a minute)", () -> c.skySpin, v -> c.skySpin = v, 0, 720, 30));
        l.add(Entry.stepper(s, "Color cycle (% of a turn a minute)", () -> c.skyCycle, v -> c.skyCycle = v, 0, 600, 25));
        l.add(Entry.stepper(s, "Direction (degrees)", () -> c.skyTurn, v -> c.skyTurn = v, 0, 350, 10));
        l.add(Entry.stepper(s, "Tilt (degrees)", () -> c.skyTilt, v -> c.skyTilt = v, 0, 180, 5));
        l.add(Entry.toggle(s, "Shooting stars", "Over any of the ready-made skies", () -> c.skyShooting, v -> c.skyShooting = v));
        s = "When and where";
        l.add(Entry.cycle(s, "Time", "Of the ready-made skies: they fade in and out", Sky.WHEN, () -> c.skyWhen, v -> c.skyWhen = v));
        l.add(Entry.toggle(s, "Fade in the rain", "Rain brings the normal grey sky back", () -> c.skyRain, v -> c.skyRain = v));
        l.add(Entry.toggle(s, "Overworld", "And worlds that look like it", () -> c.skyOverworld, v -> c.skyOverworld = v));
        l.add(Entry.toggle(s, "The End", "Instead of the grey static", () -> c.skyEnd, v -> c.skyEnd = v));
        l.add(Entry.toggle(s, "The Nether", "It has no sky of its own", () -> c.skyNether, v -> c.skyNether = v));
        s = "On top of it";
        l.add(Entry.toggle(s, "Sun", "The sun of the game", () -> c.skySun, v -> c.skySun = v));
        l.add(Entry.toggle(s, "Moon", "The moon of the game", () -> c.skyMoon, v -> c.skyMoon = v));
        l.add(Entry.toggle(s, "Stars", "The stars of the game", () -> c.skyStars, v -> c.skyStars = v));
    }

    private static void source(List<Entry> l, String section, boolean other) {
        l.add(Entry.action(section, "File", () -> ShieldImage.status(other), "Choose", () -> FilePicker.open("Picture for the shield", s -> setSource(other, s))));
        l.add(Entry.action(section, "Link or path", () -> "Copy it, then paste it here: PNG, JPG, GIF, MP4", "Paste",
                () -> setSource(other, Minecraft.getInstance().keyboardHandler.getClipboard())));
        l.add(Entry.action(section, "Remove", () -> "Forget this picture", "Remove", () -> setSource(other, "")));
    }

    private static void setSource(boolean other, String text) {
        Config c = Config.get();
        String s = MediaSource.clean(text);
        if (other) {
            c.shieldImageOtherSource = s;
            c.shieldImageOther |= !s.isEmpty();
        } else {
            c.shieldImageSource = s;
        }
        c.shieldImageEnabled |= !s.isEmpty();
        Config.save();
    }

    /** Files dragged from the desktop onto the page of Shield Image, of the cape, or of the background of the main screen. */
    @Override
    public void onFilesDrop(List<Path> files) {
        if (page == Page.SHIELD_IMAGE && !files.isEmpty()) {
            setSource(false, files.getFirst().toString());
        } else if (page == Page.CAPE && !files.isEmpty()) {
            Options.setCape(files.getFirst().toString());
        } else if (page == Page.SELF && !files.isEmpty()) {
            Options.setSkin(files.getFirst().toString());
        } else if (page == Page.THEMES && !files.isEmpty()) {
            TitleMenu.choose(files.getFirst().toString());
        } else {
            super.onFilesDrop(files);
        }
    }

    /** Which kind of entity the options below belong to. */
    private static int hitboxKind = 0;

    private static void hitboxStyle(List<Entry> l, Config c) {
        Supplier<HitboxStyle> s = () -> Hitboxes.style(hitboxKind);
        Supplier<HitboxStyle> edit = () -> Hitboxes.edit(hitboxKind);
        HitboxStyle look = new HitboxStyle();
        l.add(Entry.cycle("Style", "Entities", "Everything below is for these", Hitboxes.KINDS,
                () -> hitboxKind, v -> hitboxKind = v));
        l.add(Entry.toggle("Style", "Show", "Default off = only entities with their own style",
                () -> c.hitboxStyles[hitboxKind].show, v -> c.hitboxStyles[hitboxKind].show = v));
        l.add(Entry.toggle("Style", "Own style", "Off = like Default; changing a color turns it on",
                () -> hitboxKind == 0 || c.hitboxStyles[hitboxKind].own, v -> Hitboxes.setOwn(hitboxKind, v)));
        l.add(Entry.toggle("Lines", "Lines", "Edges of the box", () -> s.get().lines, v -> edit.get().lines = v));
        l.add(Entry.stepper("Lines", "Width (tenths of a pixel)", () -> s.get().lineWidth, v -> edit.get().lineWidth = v, 5, 100, 5));
        l.add(Entry.color("Lines", "Color", "Palette, RGB or rainbow", () -> s.get().lineColor, v -> edit.get().lineColor = v, look.lineColor));
        l.add(Entry.toggle("Lines", "Gradient", "Second color towards the top", () -> s.get().lineGradient, v -> edit.get().lineGradient = v));
        l.add(Entry.color("Lines", "Top color", "Palette, RGB or rainbow", () -> s.get().lineGradientColor, v -> edit.get().lineGradientColor = v, look.lineGradientColor));
        l.add(Entry.toggle("Fill", "Fill", "Color the sides", () -> s.get().fill, v -> edit.get().fill = v));
        l.add(Entry.stepper("Fill", "Opacity (%)", () -> s.get().fillOpacity, v -> edit.get().fillOpacity = v, 5, 100, 5));
        l.add(Entry.color("Fill", "Color", "Palette, RGB or rainbow", () -> s.get().fillColor, v -> edit.get().fillColor = v, look.fillColor));
        l.add(Entry.toggle("Fill", "Gradient", "Second color towards the top", () -> s.get().fillGradient, v -> edit.get().fillGradient = v));
        l.add(Entry.color("Fill", "Top color", "Palette, RGB or rainbow", () -> s.get().fillGradientColor, v -> edit.get().fillGradientColor = v, look.fillGradientColor));
        l.add(Entry.toggle("Highlights", "Hurt", "While it takes damage", () -> s.get().hurt, v -> edit.get().hurt = v));
        l.add(Entry.color("Highlights", "Hurt color", "Palette, RGB or rainbow", () -> s.get().hurtColor, v -> edit.get().hurtColor = v, look.hurtColor));
        l.add(Entry.toggle("Highlights", "Targeted", "While your crosshair is on it", () -> s.get().targeted, v -> edit.get().targeted = v));
        l.add(Entry.color("Highlights", "Targeted color", "Palette, RGB or rainbow", () -> s.get().targetedColor, v -> edit.get().targetedColor = v, look.targetedColor));
        l.add(Entry.toggle("Highlights", "In range", "While you can reach it", () -> s.get().inRange, v -> edit.get().inRange = v));
        l.add(Entry.color("Highlights", "In range color", "Palette, RGB or rainbow", () -> s.get().inRangeColor, v -> edit.get().inRangeColor = v, look.inRangeColor));
        l.add(Entry.toggle("Look direction", "Look direction", "Line where the entity is looking", () -> s.get().look, v -> edit.get().look = v));
        l.add(Entry.stepper("Look direction", "Length (tenths of a block)", () -> s.get().lookLength, v -> edit.get().lookLength = v, 5, 100, 5));
        l.add(Entry.color("Look direction", "Color", "Palette, RGB or rainbow", () -> s.get().lookColor, v -> edit.get().lookColor = v, look.lookColor));
        l.add(Entry.toggle("Look direction", "Arrow", "Point at the end", () -> s.get().lookArrow, v -> edit.get().lookArrow = v));
        l.add(Entry.toggle("Eye height", "Eye height", "Thin box at the eyes", () -> s.get().eyes, v -> edit.get().eyes = v));
        l.add(Entry.toggle("Eye height", "Filled", "", () -> s.get().eyesFill, v -> edit.get().eyesFill = v));
        l.add(Entry.color("Eye height", "Color", "Palette, RGB or rainbow", () -> s.get().eyesColor, v -> edit.get().eyesColor = v, look.eyesColor));
        l.add(Entry.toggle("Vanish", "Vanish when close", "Less clutter in a fight", () -> s.get().vanish, v -> edit.get().vanish = v));
        l.add(Entry.stepper("Vanish", "Distance (blocks)", () -> s.get().vanishDistance, v -> edit.get().vanishDistance = v, 1, 30, 1));
        l.add(Entry.toggle("Vanish", "Fade", "Disappear little by little", () -> s.get().vanishFade, v -> edit.get().vanishFade = v));
    }

    /** The items in your hands, then every other item that already has a size of its own. */
    private static void itemScales(List<Entry> l, Config c) {
        Set<String> ids = new LinkedHashSet<>();
        var player = Minecraft.getInstance().player;
        if (player != null) {
            for (ItemStack s : List.of(player.getMainHandItem(), player.getOffhandItem())) {
                if (!s.isEmpty()) {
                    ids.add(s.getItem().getDescriptionId());
                }
            }
        }
        int held = ids.size();
        ids.addAll(c.itemScales.keySet());
        int i = 0;
        for (String id : ids) {
            l.add(Entry.stepper(i++ < held ? "In your hands (%)" : "Other items (%)", Component.translatable(id).getString(),
                    () -> c.itemScale(id), v -> c.setItemScale(id, v), 5, 100, 5));
        }
    }

    /** For a setting about the normal shape of a module: it brings that shape back. */
    private static void normal(Hud.Module m, Runnable change) {
        Hud.storeShape(m, null);
        change.run();
    }

    /** The size of a HUD module; Edit HUD changes the same value with the mouse. */
    private static Entry size(String section, Hud.Module m) {
        return Entry.stepper(section, "Scale (%)", () -> Hud.scale(m), v -> Hud.setScale(m, v), Hud.MIN_SCALE, Hud.MAX_SCALE, 10);
    }

    /** Scale and background options shared by the HUDs with a panel. */
    private static void appearance(List<Entry> l, Hud.Module m,
                                   BooleanSupplier getBg, Consumer<Boolean> setBg,
                                   IntSupplier getOpacity, IntConsumer setOpacity) {
        l.add(size("Appearance", m));
        l.add(Entry.toggle("Appearance", "Background", "Panel behind the HUD", getBg, setBg));
        l.add(Entry.stepper("Appearance", "Background opacity (%)", getOpacity, setOpacity, 0, 100, 10));
    }

    private Page entriesPage;
    private List<Entry> entries = List.of();

    /** The options of the open page: built once, not again for every scroll step and typed letter. */
    private List<Entry> entries() {
        if (entriesPage != page) {
            entriesPage = page;
            entries = entriesFor(page);
        }
        return entries;
    }

    private void layout() {
        placed.clear();
        heads.clear();
        cards.clear();
        shown.clear();
        tiles.clear();
        skies.clear();
        wear.clear();
        people.clear();
        profiles.clear();
        notes.clear();
        String q = searchText.trim().toLowerCase(Locale.ROOT);

        if (page == Page.MODS) {
            int top = bodyY - scroll;
            int y = top + 26;
            for (Category c : Category.values()) {
                List<ModDef> l = MODS.stream().filter(m -> m.category() == c && (category == null || category == c || !q.isEmpty())
                        && (m.name().toLowerCase(Locale.ROOT).contains(q) || c.label.toLowerCase(Locale.ROOT).contains(q))).toList();
                if (l.isEmpty()) {
                    continue;
                }
                heads.add(new SectionHead(c.label, y));
                y += 18;
                for (int i = 0; i < l.size(); i++) {
                    shown.add(new ModCard(l.get(i), modX(i), y + i / gridCols() * (MOD_H + GRID_GAP)));
                }
                y += (l.size() + gridCols() - 1) / gridCols() * (MOD_H + GRID_GAP) + 4;
            }
            contentH = y - top - GRID_GAP;
            return;
        }
        if (isStylesPage()) {
            layoutStyles(q);
            return;
        }

        int startY = bodyY - scroll;
        int y = switch (page) {
            case THEMES -> startY + THEMES_H;
            case VISUALS -> layoutSkies(q, startY + HEAD_H + TABS_H);
            case WORLD, DEATHS, SHIELD_IMAGE, STYLE_OPTIONS, STYLE_CODES -> startY + HEAD_H + TABS_H;
            case COSMETICS, CAPE -> layoutWear(q, startY + HEAD_H + TABS_H);
            case SELF -> startY + HEAD_H + TABS_H + (showsSelf(q) ? SELF_H + GRID_GAP : 0);
            case ACCOUNTS -> layoutPeople(q, startY + HEAD_H);
            case PROFILES -> layoutProfiles(q, startY + HEAD_H);
            default -> startY + HEAD_H;
        };
        String cur = null;
        int cardTop = 0;
        boolean first = true;

        for (Entry e : entries()) {
            if (!q.isEmpty() && !(e.label().toLowerCase(Locale.ROOT).contains(q)
                    || e.desc().toLowerCase(Locale.ROOT).contains(q)
                    || e.section().toLowerCase(Locale.ROOT).contains(q))) {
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

    // the cards of the skies
    private static final int SKY_H = 70;
    private static final int SKY_MIN_W = 100;

    private int skyCols() {
        return Math.max(2, Math.min(4, (bodyW + GRID_GAP) / (SKY_MIN_W + GRID_GAP)));
    }

    private int skyW() {
        return (bodyW - GRID_GAP * (skyCols() - 1)) / skyCols();
    }

    private int layoutSkies(String q, int y) {
        List<SkyTile> l = new ArrayList<>();
        l.add(new SkyTile("", "Normal sky", null, null, 0, 0));
        for (SkyPreset p : SkyPreset.values()) {
            l.add(new SkyTile(p.id(), p.label, p, null, 0, 0));
        }
        y = skyRows("Sky", l, q, y);
        List<PackSkies.Found> own = PackSkies.found();
        if (own != null && !own.isEmpty()) {
            return skyRows("From your resource packs", own.stream()
                    .map(f -> new SkyTile(f.choice(), f.name(), null, f.picture(), 0, 0)).toList(), q, y);
        }
        if (q.isEmpty()) {
            notes.add(new Note(own == null ? "Looking through your resource packs..."
                    : "None of your resource packs has a sky (OptiFine format)", y + 2));
            y += 22;
        }
        return y;
    }

    private int skyRows(String title, List<SkyTile> list, String q, int y) {
        int n = 0;
        for (SkyTile t : list) {
            if (q.isEmpty() || t.name().toLowerCase(Locale.ROOT).contains(q)) {
                skies.add(new SkyTile(t.choice(), t.name(), t.preset(), t.picture(),
                        bodyX + n % skyCols() * (skyW() + GRID_GAP), y + 20 + n / skyCols() * (SKY_H + GRID_GAP)));
                n++;
            }
        }
        if (n == 0) {
            return y;
        }
        heads.add(new SectionHead(title, y));
        return y + 20 + (n + skyCols() - 1) / skyCols() * (SKY_H + GRID_GAP) + 4;
    }

    // the parts of Visuals and of Cosmetics
    private static final int TABS_H = 26;

    private record Tab(String name, Page page) {}

    private static final List<Tab> VISUAL_TABS = List.of(new Tab("Sky", Page.VISUALS), new Tab("Weather, time and light", Page.WORLD), new Tab("Death animations", Page.DEATHS));
    private static final List<Tab> WEAR_TABS = List.of(new Tab("Weapons", Page.COSMETICS), new Tab("Cape", Page.CAPE), new Tab("Shield", Page.SHIELD_IMAGE), new Tab("You", Page.SELF));

    private static final List<Tab> STYLE_TABS = List.of(new Tab("Textures", Page.STYLES), new Tab("Sizes and animations", Page.STYLE_OPTIONS), new Tab("Codes", Page.STYLE_CODES));

    private List<Tab> tabs() {
        return isStyleTab() ? STYLE_TABS : isVisualsPage() ? VISUAL_TABS : isWearPage() ? WEAR_TABS : List.of();
    }

    /** The pages of the Styles tab next to each other; STYLE is behind the first one. */
    private boolean isStyleTab() {
        return page == Page.STYLES || page == Page.STYLE_OPTIONS || page == Page.STYLE_CODES;
    }

    private boolean isWearPage() {
        return page == Page.COSMETICS || page == Page.CAPE || page == Page.SHIELD_IMAGE || page == Page.SELF;
    }

    private boolean isVisualsPage() {
        return page == Page.VISUALS || page == Page.WORLD || page == Page.DEATHS;
    }

    private int tabW(int i) {
        return Draw.width(this.font, SmallCaps.display(tabs().get(i).name())) + 20;
    }

    private int tabX(int i) {
        int x = bodyX;
        for (int k = 0; k < i; k++) {
            x += tabW(k) + 6;
        }
        return x;
    }

    // the cards of the cosmetics
    private static final int WEAR_H = 96;

    private boolean showsPlayer() {
        return Minecraft.getInstance().player != null && bodyW >= 330;
    }

    /** Where the player stands who shows it all, on the right. */
    private int playerW() {
        return showsPlayer() ? 104 : 0;
    }

    private int wearCols() {
        return Math.max(2, Math.min(4, (bodyW - playerW() + GRID_GAP) / (86 + GRID_GAP)));
    }

    private int wearW() {
        return (bodyW - playerW() - GRID_GAP * (wearCols() - 1)) / wearCols();
    }

    private int layoutWear(String q, int y) {
        List<WearTile> l = new ArrayList<>();
        if (page == Page.CAPE) {
            l.add(new WearTile("", "The one you have", 0, 0));
            for (int i = 0; i < Capes.PATTERNS.length; i++) {
                l.add(new WearTile("" + i, Capes.PATTERNS[i], 0, 0));
            }
        } else {
            l.add(new WearTile("", "Nothing", 0, 0));
            Cosmetics.READY_MADE.forEach(e -> l.add(new WearTile(e.id(), e.name(), 0, 0)));
            Cosmetics.own().forEach(e -> l.add(new WearTile(e.id(), e.name(), 0, 0)));
        }
        int n = 0;
        for (WearTile t : l) {
            if (q.isEmpty() || t.name().toLowerCase(Locale.ROOT).contains(q)) {
                wear.add(new WearTile(t.id(), t.name(), bodyX + n % wearCols() * (wearW() + GRID_GAP), y + 20 + n / wearCols() * (WEAR_H + GRID_GAP)));
                n++;
            }
        }
        if (n == 0) {
            return y;
        }
        heads.add(new SectionHead(page == Page.CAPE ? "Your cape" : "On your back", y));
        int rows = (n + wearCols() - 1) / wearCols() * (WEAR_H + GRID_GAP);
        return y + 20 + (showsPlayer() ? Math.max(rows, WEAR_H * 2 + GRID_GAP * 2) : rows) + 4;
    }

    // the cards of the accounts
    private static final int PERSON_H = 40;

    private int personCols() {
        return bodyW >= 330 ? 2 : 1;
    }

    private int personW() {
        return (bodyW - GRID_GAP * (personCols() - 1)) / personCols();
    }

    private int layoutPeople(String q, int y) {
        List<Accounts.Account> l = new ArrayList<>(Accounts.all());
        l.removeIf(a -> !q.isEmpty() && !a.name().toLowerCase(Locale.ROOT).contains(q));
        if (q.isEmpty()) {
            l.add(null);
        }
        for (int i = 0; i < l.size(); i++) {
            people.add(new AccountCard(l.get(i), bodyX + i % personCols() * (personW() + GRID_GAP), y + i / personCols() * (PERSON_H + GRID_GAP)));
        }
        return y + (l.size() + personCols() - 1) / personCols() * (PERSON_H + GRID_GAP) + 20; // a line for what is going on
    }

    /** The cards of the themes with their title, above the options of the Themes page. */
    private static final int THEMES_H = 20 + (Theme.ALL.length + 2) / 3 * (104 + 12) + 4;

    private int themeW() {
        return (bodyW - 12 * 2) / 3;
    }

    private int themeX(int i) {
        return bodyX + i % 3 * (themeW() + 12);
    }

    private int themeY(int i) {
        return bodyY - scroll + 20 + i / 3 * (104 + 12);
    }

    private boolean hasApply() {
        return isStylesPage() || page == Page.STYLE_OPTIONS;
    }

    private boolean isStylesPage() {
        return page == Page.STYLES || page == Page.STYLE;
    }

    private void layoutStyles(String q) {
        int top = bodyY - scroll;
        int y = top + HEAD_H;
        if (page == Page.STYLES) {
            y = tileRows(categories(StyleCategory.values()), q, y + TABS_H);
            List<StyleCategory> items = styles.items();
            if (items == null) {
                notes.add(new Note("Looking for more items in your resource packs...", y + 2));
                y += 14;
            } else {
                int end = tileRows(categories(items), q, y + 20);
                if (end > y + 20) {
                    heads.add(new SectionHead("More items from your packs", y));
                    y = end;
                }
            }
        } else {
            StyleCategory c = styleCategory;
            y = tileRows(tilesOf(c, List.of(Styles.NONE)), q, y);
            y = styleSection("Bauloo Styles", c, Styles.bundled(c), q, y);
            List<Styles.Style> colors = new ArrayList<>(Styles.colors(c));
            if (!colors.isEmpty()) {
                colors.add(new Styles.Style(ownColor(c), "Your own color", "Click to choose it"));
            }
            y = styleSection("Colors", c, colors, q, y);
            List<Styles.Style> own = styles.packs(c);
            if (own != null && !own.isEmpty()) {
                y = styleSection("From your resource packs", c, own, q, y);
            } else if (q.isEmpty()) {
                notes.add(new Note(own == null ? "Looking through your resource packs..."
                        : "None of your resource packs has textures for this", y + 2));
                y += 14;
            }
        }
        contentH = y - top;
    }

    private static List<Tile> categories(java.util.Collection<StyleCategory> l) {
        return l.stream().map(c -> new Tile(c, null, c.label, "", 0, 0)).toList();
    }

    private static List<Tile> tilesOf(StyleCategory c, List<Styles.Style> styles) {
        return styles.stream().map(s -> new Tile(c, s.id(), s.name(), s.from(), 0, 0)).toList();
    }

    /** The color:#rrggbb that was chosen, or one to begin with. */
    private static String ownColor(StyleCategory c) {
        String s = Styles.chosen(c);
        return s.startsWith("color:#") ? s : "color:#9d7bff";
    }

    private int styleSection(String title, StyleCategory c, List<Styles.Style> list, String q, int y) {
        int end = tileRows(tilesOf(c, list), q, y + 20);
        if (end == y + 20) {
            return y; // nothing left of it
        }
        heads.add(new SectionHead(title, y));
        return end;
    }

    /** Places the cards that match the search and returns where the next thing goes. */
    private int tileRows(List<Tile> list, String q, int y) {
        int n = 0;
        for (Tile t : list) {
            if (q.isEmpty() || t.name().toLowerCase(Locale.ROOT).contains(q)) {
                tiles.add(new Tile(t.category(), t.style(), t.name(), t.from(), modX(n), y + n / gridCols() * (TILE_H + GRID_GAP)));
                n++;
            }
        }
        return y + (n + gridCols() - 1) / gridCols() * (TILE_H + GRID_GAP);
    }

    // grid geometry
    private int gridCols() {
        return Math.max(1, Math.min(GRID_COLS, (bodyW + GRID_GAP) / (MOD_MIN_W + GRID_GAP)));
    }

    private int modW() {
        return (bodyW - GRID_GAP * (gridCols() - 1)) / gridCols();
    }

    private int modX(int i) {
        return bodyX + (i % gridCols()) * (modW() + GRID_GAP);
    }

    /** The categories above the grid; the first one is all of them. */
    private int chipX(int i) {
        int[] w = new int[Category.values().length + 1];
        int all = 0;
        for (int k = 0; k < w.length; k++) {
            w[k] = Draw.width(this.font, SmallCaps.display(chipName(k)));
            all += w[k];
        }
        int gap = 4;
        int pad = Math.max(3, Math.min(11, (bodyW - all - gap * (w.length - 1)) / (w.length * 2)));
        int x = bodyX;
        for (int k = 0; k < i; k++) {
            x += w[k] + pad * 2 + gap;
        }
        return x;
    }

    private static String chipName(int i) {
        return i == 0 ? "All" : Category.values()[i - 1].label;
    }

    /** What the grid shows, for the profiles and the search it is all of them. */
    private int chipNow() {
        return category == null || !searchText.isBlank() ? 0 : category.ordinal() + 1;
    }

    private void drawChips(GuiGraphics g, Theme t, int mx, int my, boolean mouseInBody) {
        int y = bodyY - scroll;
        if (!visible(y, 18)) {
            return;
        }
        for (int i = 0; i <= Category.values().length; i++) {
            int x = chipX(i);
            int w = chipX(i + 1) - 4 - x;
            boolean now = i == chipNow();
            Draw.roundRect(g, x, y, w, 18, 9, now ? t.accent() : t.pill());
            if (!now && mouseInBody && Draw.in(mx, my, x, y, w, 18)) {
                Draw.roundRect(g, x, y, w, 18, 9, t.veil(0x20));
            }
            ctext(g, chipName(i), x + w / 2, y + 5, now ? t.accentText() : t.text());
        }
    }

    // ------------------------------------------------------------------ profiles

    /** A card of the Profiles page; null = the one to make another. */
    private record ProfileCard(String name, int x, int y) {}

    private final List<ProfileCard> profiles = new ArrayList<>();
    private int profilesVersion;
    /** The profile whose name is being typed, "" for a new one, null if there is none. */
    private String naming;
    private String nameTyped = "";
    private String profileRemoving;

    private int layoutProfiles(String q, int y) {
        List<String> l = new ArrayList<>(Profiles.names());
        l.removeIf(n -> !n.toLowerCase(Locale.ROOT).contains(q));
        if (q.isEmpty() && Profiles.names().size() < Profiles.MOST) {
            l.add(null);
        }
        for (int i = 0; i < l.size(); i++) {
            profiles.add(new ProfileCard(l.get(i), bodyX + i % personCols() * (personW() + GRID_GAP), y + i / personCols() * (PERSON_H + GRID_GAP)));
        }
        return y + (l.size() + personCols() - 1) / personCols() * (PERSON_H + GRID_GAP) + 10;
    }

    private void nameProfile(String profile) {
        profileRemoving = null;
        naming = profile;
        nameTyped = profile;
    }

    private void nameDone() {
        if (naming.isEmpty() ? Profiles.create(nameTyped) : Profiles.rename(naming, nameTyped)) {
            naming = null;
        }
    }

    private void profileButtons() {
        for (ProfileCard p : profiles) {
            if (p.name() == null) {
                hotBody(p.x(), p.y(), personW(), PERSON_H, () -> nameProfile(""));
                continue;
            }
            hotBody(p.x(), p.y(), personW() - 44, PERSON_H, () -> {
                naming = null;
                profileRemoving = null;
                Profiles.use(p.name());
            });
            hotBody(p.x() + personW() - 44, p.y(), 22, PERSON_H, () -> nameProfile(p.name()));
            hotBody(p.x() + personW() - 22, p.y(), 22, PERSON_H, () -> {
                naming = null;
                if (p.name().equals(profileRemoving)) {
                    profileRemoving = null;
                    Profiles.remove(p.name());
                } else {
                    profileRemoving = p.name();
                }
            });
        }
    }

    private void drawProfiles(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);
        drawHead(g, t, "Profiles", "Changes belong to the one in use.");
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        int w = personW();
        for (ProfileCard p : profiles) {
            int x = p.x();
            int y = p.y();
            if (!visible(y, PERSON_H)) {
                continue;
            }
            boolean add = p.name() == null;
            boolean active = !add && p.name().equals(Profiles.active());
            boolean over = mouseInBody && Draw.in(mx, my, x, y, w, PERSON_H);
            boolean now = naming != null && naming.equals(add ? "" : p.name());
            Draw.roundRect(g, x, y, w, PERSON_H, CARD_R, t.cardBg());
            if (over) {
                Draw.roundRect(g, x, y, w, PERSON_H, CARD_R, t.veil(0x10));
            }
            Draw.roundOutline(g, x, y, w, PERSON_H, CARD_R, now ? t.accent() : active ? ON_BORDER : t.cardBorder());
            Draw.roundRect(g, x + 8, y + 8, 24, 24, 6, t.pill());
            Draw.icon(g, x + 14.5f, y + 14.5f, t.text(), add ? Draw.PLUS : Draw.LAYERS);
            int textW = w - 48 - (add ? 0 : 40);
            if (now) {
                String wrong = nameTyped.isBlank() ? null : Profiles.problem(nameTyped, add ? null : p.name());
                text(g, tail(nameTyped + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : " "), textW), x + 40, y + 11, t.text());
                textFit(g, wrong != null ? wrong : "Type a name, then Enter", x + 40, y + 23, wrong != null ? OFF_BORDER | 0xFF000000 : t.muted(), textW);
            } else {
                boolean sure = !add && p.name().equals(profileRemoving);
                textFit(g, add ? "New profile" : p.name(), x + 40, y + 11, t.text(), textW);
                textFit(g, add ? "Begins as your settings are now" : sure ? "Press the cross again" : active ? "In use" : "Click to use it",
                        x + 40, y + 23, t.muted(), textW);
            }
            if (!add) {
                Draw.icon(g, x + w - 39, y + (PERSON_H - 11) / 2f, over && mx >= x + w - 44 && mx < x + w - 22 ? t.text() : t.muted(), Draw.PENCIL);
                Draw.icon(g, x + w - 18, y + (PERSON_H - 11) / 2f, p.name().equals(profileRemoving) ? OFF_BORDER | 0xFF000000
                        : over && mx >= x + w - 22 ? t.text() : t.muted(), Draw.CROSS);
            }
        }
        if (profiles.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, bodyY - scroll + HEAD_H + 24, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g, t);
    }

    /** The end of a text that is too long. */
    private String tail(String s, int w) {
        while (s.length() > 1 && Draw.width(this.font, SmallCaps.display(s)) > w) {
            s = s.substring(1);
        }
        return s;
    }

    private int profilePillW() {
        return Math.min(searchX - RESET_GAP - bodyX, Draw.width(this.font, SmallCaps.display(profilePill())) + 34);
    }

    private static String profilePill() {
        return Profiles.active().isEmpty() ? "Profiles" : Profiles.active();
    }

    // ------------------------------------------------------------------ setup

    private boolean isSettingsPage() {
        return page != Page.MODS && page != Page.THEMES && !isStyleTab() && !isWearPage() && page != Page.ACCOUNTS && !isVisualsPage();
    }

    /** A line of the sidebar. Edit HUD comes after these. */
    private record SideItem(String name, Draw.Icon icon, Page page) {}

    private static final List<SideItem> SIDE = List.of(
            new SideItem("Mods", Draw.WINDOW, Page.MODS), new SideItem("Styles", Draw.PALETTE, Page.STYLES),
            new SideItem("Visuals", Draw.CLOUD, Page.VISUALS), new SideItem("Cosmetics", Draw.SWORD, Page.COSMETICS),
            new SideItem("Themes", Draw.HALF_CIRCLE, Page.THEMES), new SideItem("Accounts", Draw.PERSON, Page.ACCOUNTS));

    private boolean hasReset() {
        return page != Page.MODS && page != Page.ACCOUNTS && page != Page.FLASHBACK && page != Page.PROFILES && page != Page.STYLE_CODES;
    }

    private int sideNow() {
        return switch (page) {
            case STYLES, STYLE, STYLE_OPTIONS, STYLE_CODES -> 1;
            case VISUALS, WORLD, DEATHS -> 2;
            case COSMETICS, CAPE, SHIELD_IMAGE, SELF -> 3;
            case THEMES -> 4;
            case ACCOUNTS -> 5;
            default -> 0;
        };
    }

    private int itemY(int index) {
        return sy + 48 + index * itemStep();
    }

    /** Closer together in a small window: the pages, Edit HUD and Dark Mode have to fit. */
    private int itemStep() {
        return Math.min(ITEM_H + ITEM_GAP, (sh - 48 - 4) / (SIDE.size() + 2));
    }

    private int itemH() {
        return Math.min(ITEM_H, itemStep());
    }

    /** Dark Mode is no page: a switch at the bottom, where everybody sees it. */
    private int darkY() {
        return Math.max(itemY(SIDE.size() + 1), sy + sh - 8 - itemH());
    }

    @Override
    protected void init() {
        if (!rebuilding) {
            Draw.clearTextCache(); // fresh widths after a resize or a resource/font reload, not after every scroll
        }
        pw = Math.min(this.width - 16, 760);
        ph = Math.min(this.height - 16, 420);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;

        // sidebar on the left: client name on top, then the pages
        sw = (int) Math.max(112, Math.min(150, pw * 0.2));
        sx = px + SIDEBAR_MARGIN;
        sy = py + SIDEBAR_MARGIN;
        sh = ph - SIDEBAR_MARGIN * 2;

        // content area to the right of the sidebar
        bodyX = sx + sw + 18;
        bodyY = py + BODY_TOP;
        bodyW = px + pw - MARGIN - bodyX - 6;      // a few pixels stay free for the scroll bar
        bodyH = py + ph - 12 - bodyY;

        resetW = Draw.width(this.font, SmallCaps.display("Reset")) + 20; // measured with the font it is drawn in
        applyW = Draw.width(this.font, SmallCaps.display("Apply")) + 20;
        searchW = Math.min(SEARCH_W, bodyW + 6);
        if (hasApply()) { // back, apply and reset have to fit in front of it
            searchW = Math.max(50, Math.min(searchW, bodyW + 6 - BACK_W - applyW - resetW - RESET_GAP * 3));
        }
        if (page == Page.MODS) { // the profile is in front of it
            searchW = Math.max(80, Math.min(searchW, bodyW + 6 - 100 - RESET_GAP));
        }
        searchX = bodyX + bodyW + 6 - searchW;
        searchY = py + TOP_Y;
        resetX = searchX - RESET_GAP - resetW;
        applyX = resetX - RESET_GAP - applyW;

        // One renderable draws the whole look. Buttons below are invisible click areas.
        Renderable all = (g, mx, my, pt) -> drawAnimated(g, mx, my);
        this.addRenderableOnly(all);

        // sidebar items
        for (int i = 0; i < SIDE.size(); i++) {
            Page p = SIDE.get(i).page();
            hot(sx + SIDEBAR_PAD, itemY(i), sw - SIDEBAR_PAD * 2, itemH(), () -> go(p));
        }
        hot(sx + SIDEBAR_PAD, itemY(SIDE.size()), sw - SIDEBAR_PAD * 2, itemH(),
                () -> Minecraft.getInstance().setScreen(new HudEditScreen()));
        hot(sx + SIDEBAR_PAD, darkY(), sw - SIDEBAR_PAD * 2, itemH(), () -> {
            Config.get().darkModeEnabled = !Config.get().darkModeEnabled;
            Config.save();
        });

        // back arrow (settings pages only): returns to the mod grid
        if (isSettingsPage()) {
            hot(bodyX, searchY, BACK_W, SEARCH_H, () -> go(page == Page.STYLE ? Page.STYLES : Page.MODS));
        }

        if (page == Page.MODS) {
            hot(bodyX, searchY, profilePillW(), SEARCH_H, () -> go(Page.PROFILES));
        }

        // reset (only on settings pages and themes)
        if (hasReset()) {
            hot(resetX, searchY, resetW, SEARCH_H, this::resetPage);
        }
        if (hasApply()) {
            hot(applyX, searchY, applyW, SEARCH_H, Styles::apply);
        }

        searchBox = new EditBox(this.font, searchX + 24, searchY + 5, searchW - 30, 10, Component.literal("Search"));
        searchBox.setBordered(false);
        searchBox.setMaxLength(24);
        searchBox.setHint(UiFont.apply(Component.literal(SmallCaps.display("Search"))));
        Theme theme = Theme.byId(Config.get().theme);
        if (theme.glass() || theme.light()) {
            searchBox.setTextColor(theme.text() | 0xFF000000);
            searchBox.setTextShadow(false);
            searchBox.setHint(UiFont.apply(Component.literal(SmallCaps.display("Search")).withStyle(st -> st.withColor(theme.muted() & 0xFFFFFF).withShadowColor(0))));
        }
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
            searchBox.setCursorPosition(searchCursor); // setValue moved it to the end
            searchBox.setHighlightPos(searchCursor);
            keepSearchFocus = false;
        }

        layout();
        int max = Math.max(0, contentH - bodyH);
        if (scroll > max) {
            scroll = max;
            layout();
        }

        if (page == Page.THEMES) {
            for (int i = 0; i < Theme.ALL.length; i++) {
                Theme th = Theme.ALL[i];
                hotBody(themeX(i), themeY(i), themeW(), 104, () -> {
                    Config.get().theme = th.id();
                    Config.save();
                    requestRebuild(); // the search field has colors of its own
                });
            }
        }
        for (int i = 0; i < tabs().size(); i++) {
            Page to = tabs().get(i).page();
            hotBody(tabX(i), bodyY - scroll + HEAD_H - 4, tabW(i), 18, () -> go(to));
        }
        for (WearTile t : wear) {
            hotBody(t.x(), t.y(), wearW(), WEAR_H, () -> {
                Config c = Config.get();
                if (page == Page.CAPE) {
                    c.capeEnabled = !t.id().isEmpty();
                    c.capePattern = t.id().isEmpty() ? c.capePattern : Integer.parseInt(t.id());
                } else {
                    c.cosmeticBack = t.id();
                }
                Config.save();
            });
        }
        profileButtons();
        for (AccountCard p : people) {
            Accounts.Account a = p.account();
            if (a == null) {
                hotBody(p.x(), p.y(), personW(), PERSON_H, () -> {
                    if (Accounts.waiting() != null) {
                        Accounts.cancel();
                    } else {
                        Accounts.add();
                    }
                });
                continue;
            }
            int cross = a.launcher() ? 0 : 24;
            hotBody(p.x(), p.y(), personW() - cross, PERSON_H, () -> Accounts.use(a.id()));
            hotBody(p.x() + personW() - cross, p.y(), cross, PERSON_H, () -> {
                if (a.id().equals(removing)) {
                    removing = null;
                    Accounts.remove(a.id());
                } else {
                    removing = a.id();
                }
            });
        }
        for (SkyTile t : skies) {
            hotBody(t.x(), t.y(), skyW(), SKY_H, () -> {
                Config.get().skyChoice = t.choice();
                Config.save();
            });
        }
        if (isStylesPage()) {
            for (Tile t : tiles) {
                hotBody(t.x(), t.y(), modW(), TILE_H, () -> {
                    if (t.style() == null) {
                        styleCategory = t.category();
                        go(Page.STYLE);
                    } else if (t.style().startsWith("color:#")) {
                        minecraft.setScreen(new ColorScreen(this, t.category().label + " color", () -> 0xFF000000 | Integer.parseInt(ownColor(t.category()).substring(7), 16),
                                v -> Config.get().styles.put(t.category().id(), String.format(Locale.ROOT, "color:#%06x", Colors.argb(v) & 0xFFFFFF)), 0xFF9D7BFF, false));
                    } else {
                        Styles.choose(t.category(), t.style());
                    }
                });
            }
        } else if (page == Page.MODS) {
            int w = modW();
            for (int i = 0; i <= Category.values().length; i++) {
                Category to = i == 0 ? null : Category.values()[i - 1];
                hotBody(chipX(i), bodyY - scroll, chipX(i + 1) - 4 - chipX(i), 18, () -> {
                    category = to;
                    scroll = 0;
                    searchText = "";
                    requestRebuild();
                });
            }
            for (ModCard card : shown) {
                ModDef m = card.mod();
                int x = card.x();
                int y = card.y();
                // click on the card toggles the mod, click on the gear opens its settings
                hotBody(x, y, w - GEAR_W, MOD_H, () -> {
                    if (m.page() == Page.HOST) {
                        go(m.page()); // nobody opens a world by accident
                        return;
                    }
                    if (m.page() == Page.FLASHBACK && ReplayLink.state() != ReplayLink.State.READY && !ReplayLink.recording()) {
                        go(m.page()); // which says what is missing
                        return;
                    }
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
                } else if (e.kind() == Kind.ACTION) {
                    hotBody(p.x(), p.y(), p.w(), p.h(), () -> {
                        e.run().run();
                        if (page == Page.HOST) { // the lines may be others now
                            entriesPage = null;
                            requestRebuild();
                        }
                    });
                } else if (e.kind() == Kind.COLOR) {
                    hotBody(p.x(), p.y(), p.w(), p.h(), () -> this.minecraft.setScreen(new ColorScreen(this,
                            e.label().equals("Color") ? e.section() + " color" : e.label(), e.getI(), e.setI(), e.min(), true)));
                } else if (e.kind() == Kind.CYCLE) {
                    int[] at = segments(e, p.w());
                    if (at == null) {
                        hotBody(p.x(), p.y(), p.w(), p.h(), () -> openList(p));
                    }
                    for (int i = 0; at != null && i < e.names().length; i++) {
                        int n = i;
                        hotBody(p.x() + p.w() - 12 - at[e.names().length] + at[i], p.y() + (p.h() - 18) / 2, at[i + 1] - at[i], 18, () -> choose(e, n));
                    }
                }
            }
        }
    }

    private static void choose(Entry e, int value) {
        e.setI().accept(value);
        Config.save();
    }

    // ------------------------------------------------------------------ numbers: a slider, and a field to type into

    private static final int NUMBER_W = 34;
    private static final int KNOB_W = 10;

    /** The slider that is being dragged, or whose number is being typed. */
    private Entry held;
    private Entry typing;
    private String typed = "";

    private static boolean same(Entry a, Entry b) { // the lines may have been made anew in between
        return a != null && b != null && a.label().equals(b.label()) && a.section().equals(b.section());
    }

    /** As long as the name leaves it. */
    private int sliderW(Placed p) {
        int free = p.w() - 12 - NUMBER_W - 6 - 12 - 10 - Draw.width(this.font, SmallCaps.display(p.e().label()));
        return Math.max(60, Math.min(Math.min(150, p.w() * 2 / 5), free));
    }

    private int sliderX(Placed p) {
        return p.x() + p.w() - 12 - NUMBER_W - 6 - sliderW(p);
    }

    /** @param fine every number, not only the steps */
    static int valueAt(double part, int min, int max, int step, boolean fine) {
        double v = Math.max(0, Math.min(1, part)) * (max - min);
        long n = fine ? Math.round(v) : Math.round(v / step) * step;
        if (!fine && part >= 1) { // the end is not always a whole number of steps away
            n = max - min;
        }
        return (int) Math.min(max, min + n);
    }

    private void slide(Entry e, double mouseX) {
        for (Placed p : placed) {
            if (same(e, p.e())) {
                double part = (mouseX - sliderX(p) - KNOB_W / 2.0) / (sliderW(p) - KNOB_W);
                int v = valueAt(part, e.min(), e.max(), e.step(), minecraft.hasShiftDown());
                if (v != p.e().getI().getAsInt()) {
                    p.e().setI().accept(v);
                }
            }
        }
    }

    /** What was typed counts, as close as it is allowed. */
    private void stopTyping(boolean keep) {
        if (typing != null && typing.kind() == Kind.TEXT) {
            Entry e = typing;
            typing = null; // a changed page is built again
            if (keep && !typed.equals(e.live().get())) {
                e.setS().accept(typed);
                Config.save();
                entriesPage = null;
                requestRebuild();
            }
        } else if (typing != null && keep && typed.matches("-?\\d{1,6}")) {
            choose(typing, Math.max(typing.min(), Math.min(typing.max(), Integer.parseInt(typed))));
        }
        typing = null;
        typed = "";
    }

    private Placed sliderAt(double mx, double my, boolean number) {
        if (!in(mx, my, bodyX, bodyY, bodyW, bodyH)) {
            return null;
        }
        for (Placed p : placed) {
            int x = number ? p.x() + p.w() - 12 - NUMBER_W : sliderX(p);
            if (p.e().kind() == Kind.STEPPER && in(mx, my, x - 3, p.y() + 2, (number ? NUMBER_W : sliderW(p)) + 6, p.h() - 4)) {
                return p;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ choices

    /** Where each choice begins, and the whole width at the end; null: too much for one line. */
    private int[] segments(Entry e, int rowW) {
        int n = e.names().length;
        if (n > 4) {
            return null;
        }
        int[] at = new int[n + 1];
        for (int i = 0; i < n; i++) {
            at[i + 1] = at[i] + Draw.width(this.font, SmallCaps.display(e.names()[i])) + 14;
        }
        return at[n] > (rowW - 24) * 11 / 20 ? null : at;
    }

    private static final int LINE_H = 16;

    private Entry list;
    private int listX, listY, listW, listH, listScroll;

    private void openList(Placed p) {
        list = p.e();
        listW = 60;
        for (String s : list.names()) {
            listW = Math.max(listW, Draw.width(this.font, SmallCaps.display(s)) + 34);
        }
        int max = ph - 24;
        listH = Math.min(max - max % LINE_H, list.names().length * LINE_H) + 8;
        listX = p.x() + p.w() - 12 - listW;
        int now = list.getI().getAsInt();
        listScroll = Math.max(0, Math.min(list.names().length * LINE_H + 8 - listH, now * LINE_H - listH / 2 + LINE_H / 2));
        listY = Math.max(py + 8, Math.min(py + ph - 8 - listH, p.y() + p.h() / 2 - LINE_H / 2 - 4 - now * LINE_H + listScroll));
    }

    private void drawList(GuiGraphics g, Theme t, int mx, int my) {
        if (list == null) {
            return;
        }
        Draw.roundRect(g, listX, listY, listW, listH, 8, solid(t));
        Draw.roundOutline(g, listX, listY, listW, listH, 8, t.cardBorder());
        g.enableScissor(listX + 1, listY + 4, listX + listW - 1, listY + listH - 4);
        int now = list.getI().getAsInt();
        for (int i = 0; i < list.names().length; i++) {
            int y = listY + 4 + i * LINE_H - listScroll;
            if (i == now) {
                Draw.roundRect(g, listX + 4, y, listW - 8, LINE_H, 6, t.accent());
            } else if (listLine(mx, my) == i) {
                Draw.roundRect(g, listX + 4, y, listW - 8, LINE_H, 6, t.veil(0x18));
            }
            text(g, list.names()[i], listX + 12, y + 4, i == now ? t.accentText() : t.text());
        }
        g.disableScissor();
    }

    /** Opaque, whatever the theme: there is text below it. */
    private static int solid(Theme t) {
        boolean light = (t.text() >> 8 & 255) < 128;
        return light ? 0xFAF2F4F7 : 0xFA24262C;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return Draw.in((int) Math.floor(mx), (int) Math.floor(my), x, y, w, h);
    }

    private int listLine(double mx, double my) {
        return in(mx, my, listX, listY + 4, listW, listH - 8) ? (int) ((my - listY - 4 + listScroll) / LINE_H) : -1;
    }

    // ------------------------------------------------------------------ mouse

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (list != null) {
            int i = listLine(e.x(), e.y());
            if (i >= 0 && i < list.names().length) {
                choose(list, i);
            }
            list = null;
            return true;
        }
        stopTyping(true);
        if (e.button() == 0) {
            Placed p = sliderAt(e.x(), e.y(), false);
            if (p != null) {
                setFocused(null);
                held = p.e();
                slide(held, e.x());
                return true;
            }
            p = sliderAt(e.x(), e.y(), true);
            if (p != null) {
                setFocused(null);
                typing = p.e();
                typed = "";
                return true;
            }
            for (Placed f : placed) {
                if (f.e().kind() == Kind.TEXT && in(e.x(), e.y(), bodyX, bodyY, bodyW, bodyH) && in(e.x(), e.y(), f.x(), f.y(), f.w(), f.h())) {
                    setFocused(null);
                    typing = f.e();
                    typed = f.e().live().get();
                    return true;
                }
            }
        }
        return super.mouseClicked(e, twice);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (held != null) {
            slide(held, e.x());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (held != null) {
            held = null;
            Config.save();
            return true;
        }
        return super.mouseReleased(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (naming != null && !searching()) {
            if (nameTyped.length() < Profiles.NAME_LENGTH && e.isAllowedChatCharacter()) {
                nameTyped += e.codepointAsString();
            }
            return true;
        }
        if (typing == null) {
            return super.charTyped(e);
        }
        if (typing.kind() == Kind.TEXT) {
            if (typed.length() < typing.max() && e.isAllowedChatCharacter()) {
                typed += e.codepointAsString();
            }
            return true;
        }
        if (typed.length() < 6 && (e.codepoint() >= '0' && e.codepoint() <= '9' || e.codepoint() == '-' && typed.isEmpty() && typing.min() < 0)) {
            typed += (char) e.codepoint();
        }
        return true;
    }

    private boolean searching() {
        return searchBox != null && searchBox.isFocused();
    }

    /** For the test: goes to a page, as a click would; null = only which one is open. */
    public String open(String name) {
        if (name != null) {
            go(Page.valueOf(name));
        }
        return page.name();
    }

    /** For the test: section and name of the first slider of the page. */
    public String[] slider() {
        return placed.stream().map(Placed::e).filter(e -> e.kind() == Kind.STEPPER).map(e -> new String[] {e.section(), e.label()}).findFirst().orElse(null);
    }

    /** For the test: where to click for something that has a name; it is scrolled to first. */
    public int[] spot(String kind, String name, int part) {
        for (int tries = 0; tries < 60; tries++) {
            int[] at = find(kind, name, part);
            if (at == null || kind.equals("line") || kind.equals("dark") || kind.equals("pill") || at[1] >= bodyY + 8 && at[1] <= bodyY + bodyH - 8) {
                return at;
            }
            mouseScrolled(bodyX + 5, bodyY + 5, 0, at[1] < bodyY + 8 ? 1 : -1);
            layout();
            requestRebuild();
        }
        return null;
    }

    private int[] find(String kind, String name, int part) {
        switch (kind) {
            case "pill" -> {
                return new int[] {bodyX + 10, searchY + SEARCH_H / 2};
            }
            case "chip" -> {
                return new int[] {chipX(part) + 6, bodyY - scroll + 9};
            }
            case "dark" -> {
                return new int[] {sx + SIDEBAR_PAD + 20, darkY() + itemH() / 2};
            }
            case "line" -> {
                return list == null ? null : new int[] {listX + 20, listY + 4 + part * LINE_H - listScroll + LINE_H / 2};
            }
            case "mod" -> {
                for (ModCard c : shown) {
                    if (c.mod().name().equals(name)) {
                        return new int[] {c.x() + (part == 0 ? 20 : modW() - GEAR_W / 2), c.y() + MOD_H / 2};
                    }
                }
            }
            case "profile" -> {
                for (ProfileCard p : profiles) {
                    if (name.equals(p.name() == null ? "" : p.name())) {
                        return new int[] {p.x() + (part == 0 ? 20 : personW() - (part == 1 ? 33 : 11)), p.y() + PERSON_H / 2};
                    }
                }
            }
            default -> {
                for (Placed p : placed) {
                    if (p.e().label().equals(name)) {
                        int[] at = p.e().kind() == Kind.CYCLE ? segments(p.e(), p.w()) : null;
                        return new int[] {p.x() + p.w() - 12 + (at == null ? -8 : -at[at.length - 1] + at[part] + 6), p.y() + p.h() / 2};
                    }
                }
            }
        }
        return null;
    }

    /** For the test: the slider of an option at a part of its way (0 to 1), or its number (-1). */
    public int[] optionAt(String section, String label, double part) {
        for (Placed p : placed) {
            if (p.e().label().equals(label) && p.e().section().equals(section)) {
                return new int[] {part < 0 ? p.x() + p.w() - 12 - NUMBER_W / 2 : sliderX(p) + KNOB_W / 2 + (int) Math.round(part * (sliderW(p) - KNOB_W)), p.y() + p.h() / 2};
            }
        }
        return null;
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
            removing = null;
            naming = null;
            profileRemoving = null;
            stopTyping(true);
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
            Config.resetModule("fullbright");
        } else if (page == Page.REACH) {
            Config.resetModule("reach");
        } else if (page == Page.SCOREBOARD) {
            Config.resetModule("scoreboard");
        } else if (page == Page.MOTION_BLUR) {
            Config.resetModule("motionBlur");
        } else if (page == Page.NIGHT_VISION) {
            Config.resetModule("nightVision");
        } else if (page == Page.FOG) {
            Config.resetModule("fog");
        } else if (page == Page.LOW_FIRE) {
            Config.resetModule("lowFire");
        } else if (page == Page.LOW_SHIELD) {
            Config.resetModule("lowShield");
        } else if (page == Page.ITEM_SCALE) {
            Config.resetModule("itemScale");
        } else if (page == Page.OVERLAYS) {
            Config.resetModule("overlays");
        } else if (page == Page.BOAT_MAP) {
            Config.resetModule("boatMap");
        } else if (page == Page.RIPTIDE_SHIELD) {
            Config.resetModule("riptideShield");
        } else if (page == Page.GAMEMODE_SWITCHER) {
            Config.resetModule("gamemodeSwitcher");
        } else if (page == Page.WINDOW_BORDER) {
            Config.resetModule("windowBorder");
        } else if (page == Page.TOTEM_COUNTER) {
            Config.resetModule("totem");
        } else if (page == Page.COMBO) {
            Config.resetModule("combo");
        } else if (page == Page.COORDS) {
            Config.resetModule("coords");
        } else if (page == Page.CHAT_TIMESTAMPS) {
            Config.resetModule("chatTimestamps");
        } else if (page == Page.KEYSTROKES) {
            Config.resetModule("keys");
        } else if (page == Page.PING) {
            Config.resetModule("ping");
        } else if (page == Page.DIRECTION) {
            Config.resetModule("direction");
        } else if (page == Page.SPEED) {
            Config.resetModule("speed");
        } else if (page == Page.CLOCK) {
            Config.resetModule("clock");
        } else if (page == Page.SESSION) {
            Config.resetModule("session");
        } else if (page == Page.HITBOXES) {
            Config.resetModule("hitbox");
        } else if (page == Page.SIDE_SHIELD) {
            Config.resetModule("sideShield");
        } else if (page == Page.SHIELD_IMAGE) {
            Config.resetModule("shieldImage");
        } else if (page == Page.SHIELD_STATUS) {
            Config.resetModule("shieldStatus");
        } else if (page == Page.STYLES) {
            Config.get().styles.clear();
            Config.save();
        } else if (page == Page.STYLE_OPTIONS) {
            Config.resetModule("texture");
        } else if (page == Page.STYLE) {
            Styles.choose(styleCategory, "");
        } else if (page == Page.VISUALS) {
            Config.resetModule("sky");
        } else if (page == Page.WORLD) {
            Config.resetModule("local");
        } else if (page == Page.DEATHS) {
            Config.resetModule("death");
        } else if (page == Page.COSMETICS) {
            Config.resetModule("cosmetic");
        } else if (page == Page.SELF) {
            Config.resetModule("self");
            StreamerMode.refresh();
        } else if (page == Page.HOST) {
            Config.resetModule("host");
            Hosting.changed();
            entriesPage = null;
            requestRebuild();
        } else if (page == Page.CAPE) {
            Config.resetModule("cape");
        } else if (page == Page.STREAMER) {
            Config.resetModule("streamer");
            StreamerMode.refresh();
        } else if (page == Page.TOURNAMENT) {
            TournamentMode.set(false); // first gives back what was paused
            Config.resetModule("tournament");
            StreamerMode.refresh();
        } else if (page == Page.THEMES) {
            Config.resetModule("title");
            Config.get().theme = "default";
            Config.resetModule("glass");
            requestRebuild();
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
            // balanced quality: one trailing copy; glass cannot leave a trail, it would be another pane
            int ghosts = Theme.byId(Config.get().theme).glass() ? 0 : Draw.quality() >= 2 ? GHOSTS : Math.min(1, GHOSTS);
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

    private double mouseAtX;
    private double mouseAtY;

    private void drawAll(GuiGraphics g, int mx, int my) {
        mouseAtX = mx;
        mouseAtY = my;
        drawPages(g, mx, my);
        drawList(g, Theme.byId(Config.get().theme), mx, my);
    }

    private void drawPages(GuiGraphics g, int mx, int my) {
        Theme t = Theme.byId(Config.get().theme);
        drawFrame(g, t);
        drawSidebar(g, t, mx, my);
        drawTopRight(g, t, mx, my);
        if (page == Page.THEMES) {
            drawThemes(g, t, mx, my);
        } else if (page == Page.VISUALS) {
            drawSkies(g, t, mx, my);
        } else if (page == Page.SELF) {
            drawSelf(g, t, mx, my);
        } else if (page == Page.COSMETICS || page == Page.CAPE) {
            drawWear(g, t, mx, my);
        } else if (page == Page.PROFILES) {
            drawProfiles(g, t, mx, my);
        } else if (page == Page.ACCOUNTS) {
            drawPeople(g, t, mx, my);
        } else if (isStylesPage()) {
            drawStyles(g, t, mx, my);
        } else if (page == Page.MODS) {
            drawGrid(g, t, mx, my);
        } else {
            drawEntries(g, t, mx, my);
        }
    }

    /** A small round surface: a piece of glass on the glass themes, a fill with a thin line on the others. */
    private static void pill(GuiGraphics g, Theme t, int x, int y, int w, int h, int color, boolean over) {
        if (t.glass()) {
            Glass.draw(g, x, y, w, h, h / 2f, t.glassLook().control(), Draw.alpha);
        } else {
            Draw.roundRect(g, x, y, w, h, h / 2, color);
        }
        if (over) {
            Draw.roundRect(g, x, y, w, h, h / 2, t.veil(0x20));
        }
        if (!t.glass()) {
            Draw.roundOutline(g, x, y, w, h, h / 2, t.cardBorder());
        }
    }

    private void drawFrame(GuiGraphics g, Theme t) {
        if (t.glass()) {
            Glass.draw(g, px, py, pw, ph, PANEL_R, t.glassLook().panel(), Draw.alpha);
        } else {
            Draw.roundRect(g, px, py, pw, ph, PANEL_R, t.panelBg());
            Draw.roundOutline(g, px, py, pw, ph, PANEL_R, t.panelBorder());
        }
    }

    // ------------------------------------------------------------------ liquid movement (glass themes)

    /** Position and speed of everything that moves, by name. */
    private final Map<String, float[]> springs = new HashMap<>();
    private long springTime;
    private float springStep;

    /** Where something is on its way to the target: a spring that goes a little too far, like in WalksyLib. */
    private float spring(Theme t, String name, float target) {
        float[] s = springs.computeIfAbsent(name, k -> new float[] {target, 0f});
        if (!t.glass()) {
            s[0] = target;
            s[1] = 0f;
            return target;
        }
        for (float left = springStep; left > 0f; left -= 0.004f) {
            float dt = Math.min(left, 0.004f);
            s[1] += ((target - s[0]) * 520f - s[1] * 33f) * dt; // 23 rad/s, 0.72 of the critical damping
            s[0] += s[1] * dt;
        }
        return s[0];
    }

    private void drawSidebar(GuiGraphics g, Theme t, int mx, int my) {
        Draw.roundRect(g, sx, sy, sw, sh, SIDEBAR_R, t.sidebarBg());
        Draw.roundOutline(g, sx, sy, sw, sh, SIDEBAR_R, t.sidebarBorder());
        int now = sideNow();
        if (t.glass()) { // one drop of glass that flows to the page
            float y = spring(t, "sidebar", itemY(now));
            float stretch = Math.min(5f, Math.abs(springs.get("sidebar")[1]) * 0.012f);
            Glass.draw(g, sx + SIDEBAR_PAD + stretch * 0.4f, y - stretch, sw - SIDEBAR_PAD * 2 - stretch * 0.8f, itemH() + stretch * 2,
                    7, t.glassLook().control(), Draw.alpha);
        }

        // client name
        scaledText(g, Component.literal(SmallCaps.display("Resurgence")).withStyle(ChatFormatting.BOLD),
                sx + SIDEBAR_PAD + 2, sy + 12, 1.25f, t.text());
        text(g, "Client", sx + SIDEBAR_PAD + 2, sy + 27, t.muted());
        Draw.fill(g, sx + SIDEBAR_PAD, sy + 40, sx + sw - SIDEBAR_PAD, sy + 41, t.divider());

        for (int i = 0; i < SIDE.size(); i++) {
            sideItem(g, t, mx, my, itemY(i), SIDE.get(i).name(), SIDE.get(i).icon(), now == i);
        }
        sideItem(g, t, mx, my, itemY(SIDE.size()), "Edit HUD", Draw.MOVE, false);

        boolean dark = Config.get().darkModeEnabled;
        int x = sx + SIDEBAR_PAD;
        int w = sw - SIDEBAR_PAD * 2;
        if (Draw.in(mx, my, x, darkY(), w, itemH())) {
            Draw.roundRect(g, x, darkY(), w, itemH(), 6, t.itemHover());
        }
        int tx = x + w - 19;
        int ty = darkY() + (itemH() - 9) / 2;
        Draw.icon(g, x + 8, darkY() + (itemH() - 10) / 2, t.text(), Draw.MOON);
        textFit(g, "Dark Mode", x + 22, darkY() + (itemH() - 8) / 2, t.text(), w - 22 - 20);
        Draw.roundRect(g, tx, ty, 18, 9, 4, dark ? t.accent() : t.toggleOff());
        Draw.roundRect(g, dark ? tx + 9 : tx + 1, ty + 1, 8, 7, 3, t.knob());
    }

    private void sideItem(GuiGraphics g, Theme t, int mx, int my, int y, String label,
                          Draw.Icon icon, boolean selected) {
        int x = sx + SIDEBAR_PAD;
        int w = sw - SIDEBAR_PAD * 2;
        if (selected) {
            if (!t.glass()) {
                Draw.roundRect(g, x, y, w, itemH(), 6, t.itemSelected());
            }
        } else if (Draw.in(mx, my, x, y, w, itemH())) {
            Draw.roundRect(g, x, y, w, itemH(), 6, t.itemHover());
        }
        int color = selected ? t.itemSelectedText() : t.text();
        Draw.icon(g, x + 8, y + (itemH() - 10) / 2, color, icon);
        textFit(g, label, x + 8 + 11 + 7, y + (itemH() - 8) / 2, color, w - (8 + 11 + 7) - 6);
    }

    private void drawTopRight(GuiGraphics g, Theme t, int mx, int my) {
        // back arrow
        if (isSettingsPage()) {
            pill(g, t, bodyX, searchY, BACK_W, SEARCH_H, t.pill(), Draw.in(mx, my, bodyX, searchY, BACK_W, SEARCH_H));
            Draw.icon(g, bodyX + (BACK_W - 11) / 2, searchY + 4, t.text(), Draw.ARROW_LEFT);
        }

        if (page == Page.MODS) {
            int w = profilePillW();
            pill(g, t, bodyX, searchY, w, SEARCH_H, t.pill(), Draw.in(mx, my, bodyX, searchY, w, SEARCH_H));
            Draw.icon(g, bodyX + 9, searchY + 4, t.muted(), Draw.LAYERS);
            textFit(g, profilePill(), bodyX + 24, searchY + 5, t.text(), w - 32);
        }

        // reset pill
        if (hasReset()) {
            pill(g, t, resetX, searchY, resetW, SEARCH_H, t.pill(), Draw.in(mx, my, resetX, searchY, resetW, SEARCH_H));
            ctext(g, "Reset", resetX + resetW / 2, searchY + 5, t.text());
        }

        // apply pill, only while there is something to apply
        if (hasApply() && Styles.pending()) {
            Draw.roundRect(g, applyX, searchY, applyW, SEARCH_H, SEARCH_H / 2, t.accent());
            if (Draw.in(mx, my, applyX, searchY, applyW, SEARCH_H)) {
                Draw.roundRect(g, applyX, searchY, applyW, SEARCH_H, SEARCH_H / 2, 0x20FFFFFF);
            }
            ctext(g, "Apply", applyX + applyW / 2, searchY + 5, 0xFFFFFFFF);
        }

        // search field
        pill(g, t, searchX, searchY, searchW, SEARCH_H, t.field(), false);
        Draw.icon(g, searchX + 9, searchY + 4, t.muted(), Draw.SEARCH);
    }

    private void drawGrid(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        int w = modW();
        drawChips(g, t, mx, my, mouseInBody);
        for (SectionHead h : heads) {
            if (visible(h.y(), 18)) {
                scaledText(g, Component.literal(SmallCaps.display(h.title())).withStyle(ChatFormatting.BOLD), bodyX, h.y() + 1, 1.1f, t.text());
            }
        }
        for (ModCard card : shown) {
            ModDef m = card.mod();
            int x = card.x();
            int y = card.y();
            if (!visible(y, MOD_H)) {
                continue;
            }
            boolean on = m.enabled().getAsBoolean();

            Draw.roundRect(g, x, y, w, MOD_H, CARD_R, t.cardBg());
            boolean overCard = mouseInBody && Draw.in(mx, my, x, y, w, MOD_H);
            if (overCard) {
                Draw.roundRect(g, x, y, w, MOD_H, CARD_R, t.veil(0x10));
                if (mx >= x + w - GEAR_W) {
                    Draw.fill(g, x + w - GEAR_W + 1, y + 1, x + w - 3, y + MOD_H - 1, t.veil(0x12));
                }
            }
            Draw.roundOutline(g, x, y, w, MOD_H, CARD_R, on ? ON_BORDER : OFF_BORDER);

            Draw.icon(g, x + 10, y + (MOD_H - 11) / 2, t.muted(), m.icon());
            textFit(g, m.name(), x + 10 + 11 + 8, y + (MOD_H - 8) / 2, t.text(), w - (10 + 11 + 8) - GEAR_W - 4);

            Draw.fill(g, x + w - GEAR_W, y + 6, x + w - GEAR_W + 1, y + MOD_H - 6, t.divider());
            Draw.icon(g, x + w - GEAR_W + (GEAR_W - 11) / 2, y + (MOD_H - 11) / 2, t.text(), Draw.GEAR);
        }
        if (shown.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, bodyY + 48, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g, t);
    }

    private void drawStyles(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);
        int hy = bodyY - scroll;
        if (visible(hy, HEAD_H)) {
            boolean all = page == Page.STYLES;
            scaledText(g, Component.literal(SmallCaps.display(all ? "Styles" : styleCategory.label)).withStyle(ChatFormatting.BOLD),
                    bodyX, hy, 1.7f, t.text());
            textFit(g, Styles.pending() ? "Your choice loads with Apply, or when you close the menu."
                    : all ? "Another look for each thing: ready-made, recolored or out of your own packs."
                    : "Choose one. It lies on top of your resource packs.", bodyX, hy + 21, t.muted(), bodyW);
        }
        drawTabs(g, t, mx, my);
        for (SectionHead h : heads) {
            if (visible(h.y(), 20)) {
                scaledText(g, Component.literal(SmallCaps.display(h.title())).withStyle(ChatFormatting.BOLD), bodyX, h.y(), 1.25f, t.text());
            }
        }
        for (Note n : notes) {
            if (visible(n.y(), 10)) {
                textFit(g, n.text(), bodyX, n.y(), t.muted(), bodyW);
            }
        }
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        int w = modW();
        for (Tile tile : tiles) {
            if (visible(tile.y(), TILE_H)) {
                drawTile(g, t, tile, w, mouseInBody && Draw.in(mx, my, tile.x(), tile.y(), w, TILE_H));
            }
        }
        if (tiles.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, hy + HEAD_H + 24, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g, t);
    }

    private void drawSkies(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);
        int hy = bodyY - scroll;
        String choice = Config.get().skyChoice;
        if (visible(hy, HEAD_H)) {
            scaledText(g, Component.literal(SmallCaps.display("Visuals")).withStyle(ChatFormatting.BOLD), bodyX, hy, 1.7f, t.text());
            textFit(g, SkyPreset.byId(choice) != null && Sky.shaderPack() ? "Your shader pack draws its own sky: turn it off to see this one."
                    : "Another sky: ready-made and moving, or out of your own resource packs.", bodyX, hy + 21, t.muted(), bodyW);
        }
        drawTabs(g, t, mx, my);
        for (Note n : notes) {
            if (visible(n.y(), 10)) {
                textFit(g, n.text(), bodyX, n.y(), t.muted(), bodyW);
            }
        }
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        int w = skyW();
        for (SkyTile s : skies) {
            int x = s.x();
            int y = s.y();
            if (!visible(y, SKY_H)) {
                continue;
            }
            Draw.roundRect(g, x, y, w, SKY_H, CARD_R, t.cardBg());
            if (mouseInBody && Draw.in(mx, my, x, y, w, SKY_H)) {
                Draw.roundRect(g, x, y, w, SKY_H, CARD_R, t.veil(0x10));
            }
            int ph = SKY_H - 24;
            if (s.preset() != null) {
                Sky.preview(g, s.preset(), x + 4, y + 4, w - 8, ph, Draw.alpha);
            } else if (s.picture() != null) {
                g.blit(RenderPipelines.GUI_TEXTURED, s.picture(), x + 4, y + 4, 0f, 0f, w - 8, ph, 1, 1, 1, 1, ARGB.white(Draw.alpha));
            } else if (s.choice().isEmpty()) {
                Draw.gradient(g, x + 4, y + 4, x + w - 4, y + 4 + ph, 0xFF78A7FF, 0xFFC0D8FF);
                Draw.icon(g, x + w / 2f - 5.5f, y + ph / 2f - 1.5f, 0xFFFFFFFF, Draw.CLOUD);
            } else {
                Draw.fill(g, x + 4, y + 4, x + w - 4, y + 4 + ph, t.veil(0x14));
                Draw.icon(g, x + w / 2f - 5.5f, y + ph / 2f - 1.5f, t.muted(), Draw.PICTURE);
            }
            Draw.roundOutline(g, x, y, w, SKY_H, CARD_R, s.choice().equals(choice) ? ON_BORDER : t.cardBorder());
            textFit(g, s.name(), x + 7, y + SKY_H - 14, t.text(), w - 14);
        }
        drawPlaced(g, t, mx, my);
        if (skies.isEmpty() && placed.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, hy + HEAD_H + 24, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g, t);
    }

    /** The parts of Visuals or Cosmetics. */
    private void drawTabs(GuiGraphics g, Theme t, int mx, int my) {
        int y = bodyY - scroll + HEAD_H - 4;
        if (!visible(y, 18)) {
            return;
        }
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        for (int i = 0; i < tabs().size(); i++) {
            boolean now = page == tabs().get(i).page();
            Draw.roundRect(g, tabX(i), y, tabW(i), 18, 9, now ? t.accent() : t.pill());
            if (!now && mouseInBody && Draw.in(mx, my, tabX(i), y, tabW(i), 18)) {
                Draw.roundRect(g, tabX(i), y, tabW(i), 18, 9, t.veil(0x20));
            }
            ctext(g, tabs().get(i).name(), tabX(i) + tabW(i) / 2, y + 5, now ? t.accentText() : t.text());
        }
    }

    private void drawHead(GuiGraphics g, Theme t, String title, String line) {
        int hy = bodyY - scroll;
        if (visible(hy, HEAD_H)) {
            scaledText(g, Component.literal(SmallCaps.display(title)).withStyle(ChatFormatting.BOLD), bodyX, hy, 1.7f, t.text());
            textFit(g, line, bodyX, hy + 21, t.muted(), bodyW);
        }
    }

    private void drawWear(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);
        boolean cape = page == Page.CAPE;
        drawHead(g, t, cape ? "Cape" : "Cosmetics", cape ? "Drop a picture, GIF or video here. Only you see it." : "Weapons for your back. Only you see them.");
        drawTabs(g, t, mx, my);
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        Config c = Config.get();
        String chosen = !cape ? c.cosmeticBack : c.capeEnabled ? "" + c.capePattern : "";
        float turn = (System.currentTimeMillis() - openedAt) % 9000L / 25f; // once in nine seconds
        int w = wearW();
        for (WearTile s : wear) {
            int x = s.x();
            int y = s.y();
            if (!visible(y, WEAR_H)) {
                continue;
            }
            Draw.roundRect(g, x, y, w, WEAR_H, CARD_R, t.cardBg());
            if (mouseInBody && Draw.in(mx, my, x, y, w, WEAR_H)) {
                Draw.roundRect(g, x, y, w, WEAR_H, CARD_R, t.veil(0x10));
            }
            Cosmetics.Loaded look = cape ? null : Cosmetics.get(s.id());
            if (cape && !s.id().isEmpty()) {
                float high = WEAR_H - 28;
                Capes.draw(g, Integer.parseInt(s.id()), x + (w - high * 0.625f) / 2, y + 7, high, Draw.alpha, s.id().equals(chosen));
            } else if (look != null) {
                CosmeticPreview.draw(g, look, x + 4, y + 5, w - 8, WEAR_H - 26, turn, Draw.alpha);
            } else {
                Draw.icon(g, x + w / 2f - 5.5f, y + (WEAR_H - 20) / 2f - 5.5f, t.muted(), Draw.CROSS);
                if (!cape && !s.id().isEmpty()) {
                    ctext(g, "Cannot be read", x + w / 2, y + WEAR_H - 34, t.muted());
                }
            }
            Draw.roundOutline(g, x, y, w, WEAR_H, CARD_R, s.id().equals(chosen) ? ON_BORDER : t.cardBorder());
            textFit(g, s.name(), x + 7, y + WEAR_H - 14, t.text(), w - 14);
        }
        if (showsPlayer() && !wear.isEmpty()) {
            int x = bodyX + bodyW - playerW() + GRID_GAP;
            int y = wear.getFirst().y();
            int pw = playerW() - GRID_GAP;
            int ph = WEAR_H * 2 + GRID_GAP;
            if (visible(y, ph)) {
                Draw.roundRect(g, x, y, pw, ph, CARD_R, t.cardBg());
                Draw.roundOutline(g, x, y, pw, ph, CARD_R, t.cardBorder());
                if (Draw.alpha >= 1f) { // a player cannot fade
                    drawPlayer(g, x + 2, y + 2, x + pw - 2, y + ph - 2, 180f + 28f * (float) Math.sin((System.currentTimeMillis() - openedAt) / 1400.0));
                }
            }
        }
        drawPlaced(g, t, mx, my);
        if (wear.isEmpty() && placed.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, bodyY - scroll + HEAD_H + 24, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g, t);
    }

    /** In the middle if there is nothing below it. */
    private static int labelY(Entry e, int y, int h) {
        return e.desc().isEmpty() && (e.live() == null || e.kind() == Kind.TEXT) ? y + (h - 8) / 2 : y + 9;
    }

    private static final int SELF_H = 120;

    private static boolean showsSelf(String search) {
        return search.isBlank() && Minecraft.getInstance().player != null;
    }

    private void drawSelf(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);
        drawHead(g, t, "You", "Your name, skin and armor. Only you see it.");
        drawTabs(g, t, mx, my);
        int y = bodyY - scroll + HEAD_H + TABS_H;
        if (showsSelf(searchText) && visible(y, SELF_H)) {
            card(g, t, bodyX, y, bodyW, SELF_H);
            if (Draw.alpha >= 1f) {
                float sway = 24f * (float) Math.sin((System.currentTimeMillis() - openedAt) / 1400.0);
                int half = bodyW / 2;
                drawPlayer(g, bodyX + 2, y + 16, bodyX + half, y + SELF_H - 2, sway);
                drawPlayer(g, bodyX + half, y + 16, bodyX + bodyW - 2, y + SELF_H - 2, 180f + sway);
            }
            Component name = Minecraft.getInstance().player.getName();
            g.drawString(this.font, name, bodyX + (bodyW - this.font.width(name)) / 2, y + 6, t.text() | 0xFF000000, !t.light());
        }
        drawPlaced(g, t, mx, my);
        if (placed.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, bodyY - scroll + HEAD_H + 48, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g, t);
    }

    /** You, as the game draws you. @param turn 180 = from behind */
    private static void drawPlayer(GuiGraphics g, int x0, int y0, int x1, int y1, float turn) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        var state = mc.getEntityRenderDispatcher().getRenderer(mc.player).createRenderState(mc.player, 1f);
        state.lightCoords = LightTexture.FULL_BRIGHT;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        if (state instanceof LivingEntityRenderState s) {
            s.bodyRot = 180f + turn;
            s.yRot = 0f;
            s.xRot = 0f;
            s.boundingBoxHeight /= s.scale;
            s.scale = 1f;
        }
        float size = Math.min((y1 - y0) / 2.9f, (x1 - x0) / 1.75f);
        g.submitEntityRenderState(state, size, new Vector3f(0f, state.boundingBoxHeight / 2f + 0.05f, 0f),
                new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.12f), null, x0, y0, x1, y1);
    }

    private void drawPeople(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH);
        drawHead(g, t, "Accounts", "Change between accounts that own Minecraft, without a restart.");
        boolean mouseInBody = Draw.in(mx, my, bodyX, bodyY, bodyW, bodyH);
        Accounts.Waiting waiting = Accounts.waiting();
        int w = personW();
        int end = 0;
        for (AccountCard p : people) {
            int x = p.x();
            int y = p.y();
            end = Math.max(end, y + PERSON_H);
            if (!visible(y, PERSON_H)) {
                continue;
            }
            Accounts.Account a = p.account();
            Draw.roundRect(g, x, y, w, PERSON_H, CARD_R, t.cardBg());
            boolean over = mouseInBody && Draw.in(mx, my, x, y, w, PERSON_H);
            if (over) {
                Draw.roundRect(g, x, y, w, PERSON_H, CARD_R, t.veil(0x10));
            }
            Draw.roundOutline(g, x, y, w, PERSON_H, CARD_R, a != null && a.active() ? ON_BORDER : t.cardBorder());
            if (a == null) {
                Draw.roundRect(g, x + 8, y + 8, 24, 24, 6, t.pill());
                Draw.icon(g, x + 14.5f, y + 14.5f, t.text(), waiting == null ? Draw.PLUS : Draw.CROSS);
                textFit(g, waiting != null ? "Code: " + waiting.code() : Accounts.busy() ? "One moment..." : "Add an account", x + 40, y + 11, t.text(), w - 48);
                textFit(g, waiting != null ? "It is in your clipboard. Click to cancel" : "In your browser", x + 40, y + 23, t.muted(), w - 48);
                continue;
            }
            PlayerFaceRenderer.draw(g, Accounts.skin(a.id(), a.name()), x + 8, y + 8, 24, ARGB.white(Draw.alpha));
            int cross = a.launcher() ? 0 : 24;
            boolean sure = a.id().equals(removing);
            textFit(g, a.name(), x + 40, y + 11, t.text(), w - 48 - cross);
            textFit(g, sure ? "Press the cross again to remove it" : a.active() ? "In use" : "Click to use it",
                    x + 40, y + 23, t.muted(), w - 48 - cross);
            if (cross > 0) {
                Draw.icon(g, x + w - 19, y + (PERSON_H - 11) / 2f, sure ? OFF_BORDER | 0xFF000000 : over && mx >= x + w - cross ? t.text() : t.muted(), Draw.CROSS);
            }
        }
        if (searchText.isBlank() && visible(end + 7, 10)) {
            String s = Accounts.status();
            textFit(g, !s.isEmpty() ? s : Accounts.canSwitch() ? "Your password is only typed on the page of Microsoft."
                    : "You can change the account when you have left this world.", bodyX, end + 7, t.muted(), bodyW);
        }
        drawPlaced(g, t, mx, my);
        if (people.isEmpty() && placed.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, bodyY - scroll + HEAD_H + 24, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g, t);
    }

    private void drawTile(GuiGraphics g, Theme t, Tile tile, int w, boolean over) {
        String chosen = Styles.chosen(tile.category());
        boolean category = tile.style() == null;
        String style = category ? chosen : tile.style();
        int x = tile.x();
        int y = tile.y();
        Draw.roundRect(g, x, y, w, TILE_H, CARD_R, t.cardBg());
        if (over) {
            Draw.roundRect(g, x, y, w, TILE_H, CARD_R, t.veil(0x10));
        }
        if (category ? !chosen.isEmpty() : style.equals(chosen)) {
            Draw.roundOutline(g, x, y, w, TILE_H, CARD_R, ON_BORDER);
        } else {
            Draw.roundOutline(g, x, y, w, TILE_H, CARD_R, t.cardBorder());
        }
        Identifier picture = styles.preview(tile.category(), style);
        if (picture != null) {
            int size = StyleLibrary.SIZE;
            g.blit(RenderPipelines.GUI_TEXTURED, picture, x + 5, y + (TILE_H - TILE_PIC) / 2, 0f, 0f, TILE_PIC, TILE_PIC,
                    size, size, size, size, ARGB.white(Draw.alpha));
        }
        int tx = x + 5 + TILE_PIC + 8;
        textFit(g, tile.name(), tx, y + 12, t.text(), x + w - tx - 6);
        textFit(g, category ? Styles.name(chosen) : tile.from(), tx, y + 25, t.muted(), x + w - tx - 6);
    }

    /** False for something that is entirely above or below the scrolling area (nothing to draw, all fills saved). */
    private boolean visible(int y, int h) {
        return y + h > bodyY && y < bodyY + bodyH;
    }

    private void drawScrollBar(GuiGraphics g, Theme t) {
        int max = contentH - bodyH;
        if (max > 0) {
            int thumbH = Math.max(16, bodyH * bodyH / contentH);
            int thumbY = bodyY + (bodyH - thumbH) * scroll / max;
            Draw.roundRect(g, bodyX + bodyW + 3, thumbY, 2, thumbH, 1, t.veil(0x50));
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
            case FULLBRIGHT -> { title = "Fullbright"; desc = "See in the dark."; }
            case REACH -> { title = "Reach Display"; desc = "How far away your last hit was."; }
            case SCOREBOARD -> { title = "Scoreboard"; desc = "Move, scale or hide the sidebar."; }
            case MOTION_BLUR -> { title = "Motion Blur"; desc = "Natural Motion Blur, in five algorithms."; }
            case NIGHT_VISION -> { title = "No Night Vision"; desc = "Keep nights dark with the effect on."; }
            case FOG -> { title = "Fog"; desc = "Choose which kinds of fog you see."; }
            case LOW_FIRE -> { title = "Low Fire"; desc = "See more while you burn."; }
            case LOW_SHIELD -> { title = "Low Shield"; desc = "See more behind your shield."; }
            case ITEM_SCALE -> { title = "Item Scaling"; desc = "Size of each item in first person."; }
            case OVERLAYS -> { title = "Overlays"; desc = "Pumpkin, spyglass, elder guardian and totem."; }
            case BOAT_MAP -> { title = "Boat Map"; desc = "Read a map while rowing."; }
            case RIPTIDE_SHIELD -> { title = "Riptide Shield Fix"; desc = "Your shield stays put during a riptide."; }
            case GAMEMODE_SWITCHER -> { title = "Gamemode Switcher"; desc = "The F3+F4 menu on servers."; }
            case WINDOW_BORDER -> { title = "Dark Window Border"; desc = "Dark title bar on Windows 11."; }
            case TOTEM_COUNTER -> { title = "Totem Counter"; desc = "Totems of undying left in your inventory."; }
            case COMBO -> { title = "Combo Counter"; desc = "Hits in a row without being hit back."; }
            case COORDS -> { title = "Coordinates"; desc = "Where you are."; }
            case CHAT_TIMESTAMPS -> { title = "Chat Timestamps"; desc = "The time in front of every chat message."; }
            case KEYSTROKES -> { title = "Keystrokes"; desc = "The keys you press, on screen."; }
            case PING -> { title = "Ping"; desc = "Delay between you and the server."; }
            case DIRECTION -> { title = "Direction"; desc = "Which way you are facing."; }
            case SPEED -> { title = "Speedometer"; desc = "How fast you are moving."; }
            case CLOCK -> { title = "Clock"; desc = "The time, without leaving the game."; }
            case SESSION -> { title = "Session Timer"; desc = "How long you have been playing this time."; }
            case SIDE_SHIELD -> { title = "Side Shield"; desc = "Shield on its side, small while blocking."; }
            case SHIELD_IMAGE -> { title = "Shield Image"; desc = "Drop a file here, choose one, or paste a link."; }
            case SHIELD_STATUS -> { title = "Shield Status"; desc = "See at a glance if a shield can block."; }
            case HITBOXES -> { title = "Custom Hitboxes"; desc = "Colors, fill and highlights, per kind of entity."; }
            case STREAMER -> { title = "Streamer Mode"; desc = "Your name, your server and your place stay yours."; }
            case TOURNAMENT -> { title = "Tournament Mode"; desc = "Pauses what the rules of many tournaments forbid."; }
            case HOST -> { title = "Host World"; desc = "Friends play in your own world, by your rules."; }
            case FLASHBACK -> { title = "Flashback"; desc = "Record what you play, and watch it again from any side."; }
            case WORLD -> { title = "Visuals"; desc = "Weather, time and light of your own screen. The server does not know."; }
            case DEATHS -> { title = "Visuals"; desc = "What you see when somebody dies."; }
            case STYLE_OPTIONS -> { title = "Styles"; desc = Styles.pending() ? "Your choice loads with Apply, or when you close the menu." : "Sizes and movement of what you hold and see."; }
            case STYLE_CODES -> { title = "Styles"; desc = "The textures and options of somebody else, at once."; }
            default -> { title = "CPS"; desc = "Show how many times per second you click."; }
        }
        int hy = bodyY - scroll;
        Component c = Component.literal(SmallCaps.display(title)).withStyle(ChatFormatting.BOLD);
        scaledText(g, c, bodyX, hy, 1.7f, t.text());
        int titleW = (int) (Draw.width(this.font, c) * 1.7f);
        if (tabs().isEmpty()) {
            text(g, page == Page.FLASHBACK ? "By Moulberry" : "By Resurgence", bodyX + titleW + 8, hy + 5, t.muted()); // same baseline as the big title
        }
        textFit(g, desc, bodyX, hy + 21, t.muted(), bodyW - (page == Page.CROSSHAIR ? 50 : 0));
        if (page == Page.CROSSHAIR) {
            drawCrosshairPreview(g, t, bodyX + bodyW - 40, hy + 2);
        }
        drawTabs(g, t, mx, my);
        drawPlaced(g, t, mx, my);
        if (placed.isEmpty()) {
            ctext(g, "No results", bodyX + bodyW / 2, bodyY + HEAD_H + 24, t.muted());
        }
        g.disableScissor();
        drawScrollBar(g, t);
    }

    /** The options of a page: sections, cards and rows. */
    private void drawPlaced(GuiGraphics g, Theme t, int mx, int my) {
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
    }

    /** Live preview of the crosshair in a 36x36 box (drawn in real pixels, clipped to the box). */
    private void drawCrosshairPreview(GuiGraphics g, Theme t, int x, int y) {
        Config c = Config.get();
        Draw.roundRect(g, x, y, 36, 36, 6, 0xA0000000);
        Draw.roundOutline(g, x, y, 36, 36, 6, t.cardBorder());
        float s = Draw.guiScale();
        g.enableScissor(x + 1, y + 1, x + 35, y + 35);
        CrosshairHud.draw(g, c, Math.round((x + 18) * s), Math.round((y + 18) * s), s, Colors.NONE, c.crosshairReachMark != 0);
        g.disableScissor();
    }

    private void card(GuiGraphics g, Theme t, int x, int y, int w, int h) {
        Draw.roundRect(g, x, y, w, h, CARD_R, t.cardBg());
        Draw.roundOutline(g, x, y, w, h, CARD_R, t.cardBorder());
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
                Draw.fill(g, x + 3, y + 1, x + w - 3, y + h - 1, t.veil(0x0C));
            }
            int textW = w - 12 - TRACK_W - 12 - 10;
            textFit(g, e.label(), x + 12, labelY(e, y, h), t.text(), textW);
            textFit(g, e.desc(), x + 12, y + 22, t.muted(), textW);

            boolean on = e.getB().getAsBoolean();
            int tx = x + w - 12 - TRACK_W;
            int ty = y + (h - TRACK_H) / 2;
            Draw.roundRect(g, tx, ty, TRACK_W, TRACK_H, TRACK_H / 2, on ? t.accent() : t.toggleOff());
            int knobW = 16;
            int knobH = TRACK_H - 2;
            int kx = on ? tx + TRACK_W - 1 - knobW : tx + 1;
            if (t.glass()) { // slides over, longer while it is fast
                String name = page + e.section() + e.label();
                float at = Math.max(tx + 1, Math.min(tx + TRACK_W - 1 - knobW, spring(t, name, kx)));
                float longer = Math.min(5f, Math.abs(springs.get(name)[1]) * 0.02f);
                float from = Math.max(tx + 1, at - longer);
                float to = Math.min(tx + TRACK_W - 1, at + knobW + longer);
                Glass.draw(g, from, ty + 1, to - from, knobH, knobH / 2f, KNOB, Draw.alpha);
            } else {
                Draw.roundRect(g, kx, ty + 1, knobW, knobH, knobH / 2, t.knob());
            }
        } else if (e.kind() == Kind.COLOR) {
            if (mouseInBody && Draw.in(mx, my, x, y, w, h)) {
                Draw.fill(g, x + 3, y + 1, x + w - 3, y + h - 1, t.veil(0x0C));
            }
            int color = e.getI().getAsInt();
            String value = Colors.name(color);
            int pillW = Draw.width(this.font, value) + 34;
            int pillX = x + w - 12 - pillW;
            int pillY = y + (h - 16) / 2;
            textFit(g, e.label(), x + 12, labelY(e, y, h), t.text(), pillX - (x + 12) - 10);
            textFit(g, e.desc(), x + 12, y + 22, t.muted(), pillX - (x + 12) - 10);
            Draw.roundRect(g, pillX, pillY, pillW, 16, 8, t.pill());
            Draw.roundRect(g, pillX + 4, pillY + 3, 10, 10, 5, t.muted() | 0xFF000000);
            Draw.roundRect(g, pillX + 5, pillY + 4, 8, 8, 4, Colors.argb(color));
            ctext(g, value, pillX + 7 + pillW / 2, pillY + 4, t.text());
        } else if (e.kind() == Kind.TEXT) {
            boolean now = same(typing, e);
            boolean over = mouseInBody && list == null && Draw.in(mx, my, x, y, w, h);
            int fw = Math.max(90, Math.min(170, w * 2 / 5));
            int fx = x + w - 12 - fw;
            int fy = y + (h - 18) / 2;
            textFit(g, e.label(), x + 12, labelY(e, y, h), t.text(), fx - (x + 12) - 10);
            textFit(g, e.desc(), x + 12, y + 22, t.muted(), fx - (x + 12) - 10);
            Draw.roundRect(g, fx, fy, fw, 18, 6, now || over ? t.veil(0x24) : t.pill());
            if (now) {
                Draw.roundOutline(g, fx, fy, fw, 18, 6, t.accent());
                text(g, tail(typed + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : " "), fw - 14), fx + 7, fy + 5, t.text());
            } else {
                String is = e.live().get();
                textFit(g, is.isEmpty() ? e.names()[0] : is, fx + 7, fy + 5, is.isEmpty() ? t.muted() : t.text(), fw - 14);
            }
        } else if (e.kind() == Kind.CYCLE && segments(e, w) != null) {
            int[] at = segments(e, w);
            int all = at[e.names().length];
            int sx0 = x + w - 12 - all;
            int sy0 = y + (h - 18) / 2;
            textFit(g, e.label(), x + 12, labelY(e, y, h), t.text(), sx0 - (x + 12) - 10);
            textFit(g, e.desc(), x + 12, y + 22, t.muted(), sx0 - (x + 12) - 10);
            Draw.roundRect(g, sx0, sy0, all, 18, 9, t.pill());
            int now = Math.max(0, Math.min(e.max(), e.getI().getAsInt()));
            float from = at[now];
            if (t.glass()) {
                from = Math.max(0, Math.min(all - (at[now + 1] - at[now]), spring(t, page + e.section() + e.label(), at[now])));
            }
            Draw.roundRect(g, sx0 + Math.round(from) + 1, sy0 + 1, at[now + 1] - at[now] - 2, 16, 8, t.accent());
            for (int i = 0; i < e.names().length; i++) {
                if (i != now && mouseInBody && Draw.in(mx, my, sx0 + at[i], sy0, at[i + 1] - at[i], 18)) {
                    Draw.roundRect(g, sx0 + at[i] + 1, sy0 + 1, at[i + 1] - at[i] - 2, 16, 8, t.veil(0x18));
                }
                ctext(g, e.names()[i], sx0 + (at[i] + at[i + 1]) / 2, sy0 + 5, i == now ? t.accentText() : t.text());
            }
        } else if (e.kind() == Kind.CYCLE || e.kind() == Kind.ACTION) {
            if (mouseInBody && Draw.in(mx, my, x, y, w, h)) {
                Draw.fill(g, x + 3, y + 1, x + w - 3, y + h - 1, t.veil(0x0C));
            }
            String value = e.names()[e.kind() == Kind.ACTION ? 0 : Math.max(0, Math.min(e.max(), e.getI().getAsInt()))];
            boolean choice = e.kind() == Kind.CYCLE;
            int pillW = Draw.width(this.font, SmallCaps.display(value)) + (choice ? 32 : 20);
            int pillX = x + w - 12 - pillW;
            int pillY = y + (h - 16) / 2;
            textFit(g, e.label(), x + 12, labelY(e, y, h), t.text(), pillX - (x + 12) - 10);
            textFit(g, e.live() != null ? e.live().get() : e.desc(), x + 12, y + 22, t.muted(), pillX - (x + 12) - 10);
            Draw.roundRect(g, pillX, pillY, pillW, 16, 8, t.pill());
            ctext(g, value, pillX + (pillW - (choice ? 12 : 0)) / 2, pillY + 4, t.text());
            if (choice) {
                Draw.icon(g, pillX + pillW - 15, pillY + 2.5f, t.muted(), Draw.ARROW_DOWN);
            }
        } else {
            int sx0 = sliderX(p);
            int sw0 = sliderW(p);
            int my0 = y + h / 2;
            int v = e.getI().getAsInt();
            boolean over = held == null ? mouseInBody && list == null && Draw.in(mx, my, sx0 - 3, y + 2, sw0 + 6, h - 4) : same(held, e);
            textFit(g, e.label(), x + 12, y + 10, t.text(), sx0 - (x + 12) - 8);
            float part = e.max() == e.min() ? 0 : Math.max(0f, Math.min(1f, (v - e.min()) / (float) (e.max() - e.min())));
            float knob = sx0 + part * (sw0 - KNOB_W);
            Draw.roundRect(g, sx0, my0 - 2, sw0, 4, 2, t.toggleOff());
            int filled = Math.round(knob - sx0 + KNOB_W / 2f);
            if (part > 0f) {
                Draw.roundRect(g, sx0, my0 - 2, filled, 4, 2, t.accent());
            }
            int grow = over ? 1 : 0;
            if (t.glass()) {
                Glass.draw(g, knob - 1 - grow, my0 - KNOB_W / 2f - grow, KNOB_W + 2 + grow * 2, KNOB_W + grow * 2, KNOB_W / 2f + grow, KNOB, Draw.alpha);
            } else {
                Draw.roundRect(g, Math.round(knob) - grow, my0 - KNOB_W / 2 - grow, KNOB_W + grow * 2, KNOB_W + grow * 2, KNOB_W / 2 + grow, t.knob());
            }
            int nx = x + w - 12 - NUMBER_W;
            boolean now = same(typing, e);
            Draw.roundRect(g, nx, my0 - 8, NUMBER_W, 16, 5, now || mouseInBody && Draw.in(mx, my, nx, my0 - 8, NUMBER_W, 16) ? t.veil(0x24) : t.pill());
            if (now) {
                Draw.roundOutline(g, nx, my0 - 8, NUMBER_W, 16, 5, t.accent());
            }
            String number = !now ? Integer.toString(v) : typed + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : " ");
            ctext(g, number, nx + NUMBER_W / 2, my0 - 4, t.text());
        }
    }

    private void drawThemes(GuiGraphics g, Theme t, int mx, int my) {
        g.enableScissor(bodyX - 1, bodyY, bodyX + bodyW + 1, bodyY + bodyH);
        int top = bodyY - scroll;
        scaledText(g, Component.literal(SmallCaps.display("Menu theme")).withStyle(ChatFormatting.BOLD),
                bodyX, top, 1.25f, t.text());

        int tw = themeW();
        for (int i = 0; i < Theme.ALL.length; i++) {
            Theme th = Theme.ALL[i];
            int x = themeX(i);
            int ty = themeY(i);
            if (!visible(ty, 104)) {
                continue;
            }
            boolean selected = th.id().equals(t.id());

            Draw.roundRect(g, x, ty, tw, 104, CARD_R + 2, t.cardBg());
            if (!selected && Draw.in(mx, my, x, ty, tw, 104)) {
                Draw.roundRect(g, x, ty, tw, 104, CARD_R + 2, t.veil(0x0C));
            }
            if (selected) {
                Draw.roundOutline(g, x, ty, tw, 104, CARD_R + 2, t.accent(), 2f);
            } else {
                Draw.roundOutline(g, x, ty, tw, 104, CARD_R + 2, t.cardBorder());
            }

            Draw.pictured = th;
            preview(g, th, x + 7, ty + 7, tw - 14, 58);
            Draw.pictured = null;
            Component bold = Component.literal(SmallCaps.display(th.name())).withStyle(ChatFormatting.BOLD);
            if (Draw.width(this.font, bold) <= tw - 14) {
                Draw.string(g, this.font, bold, x + 9, ty + 73, t.text());
            } else {
                textFit(g, th.name(), x + 9, ty + 73, t.text(), tw - 14);
            }
            textFit(g, th.description(), x + 9, ty + 87, t.muted(), tw - 18);
        }
        drawPlaced(g, t, mx, my);
        g.disableScissor();
        drawScrollBar(g, t);
    }

    /** Behind the small picture of a glass theme there is something to look through to. */
    private static final int[] SCENE = {0xFF5B8DEF, 0xFF8E6BE8, 0xFFE86BA8, 0xFFF2A65A, 0xFF4FB477};

    /** Tiny mock-up of the menu in the colors of a theme. */
    private void preview(GuiGraphics g, Theme th, int x, int y, int w, int h) {
        Draw.roundRect(g, x, y, w, h, 5, th.glass() ? 0xFF2B4C7E : 0xFF0D1015);
        for (int i = 0; th.glass() && i < SCENE.length; i++) {
            int left = x + 4 + (w - 8) * i / SCENE.length;
            Draw.fill(g, left, y + 1, x + 4 + (w - 8) * (i + 1) / SCENE.length, y + h - 1, SCENE[i]);
        }
        Draw.roundRect(g, x + 3, y + 3, w - 6, h - 6, 4, th.panelBg());
        if (th.glass() || th.square()) {
            Draw.roundOutline(g, x + 3, y + 3, w - 6, h - 6, 4, th.panelBorder());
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

    /** Glass wants the game itself behind it: no blur over the whole screen and no dark veil. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!Theme.byId(Config.get().theme).glass()) {
            super.renderBackground(g, mouseX, mouseY, partialTick);
            return;
        }
        if (Minecraft.getInstance().level == null) {
            renderPanorama(g, partialTick);
        }
        Minecraft.getInstance().gui.renderDeferredSubtitles();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        springStep = Math.min(0.1f, (now - springTime) / 1e9f);
        springTime = now;
        styles.frame();
        if (page == Page.VISUALS && skiesVersion != PackSkies.version()) {
            skiesVersion = PackSkies.version();
            requestRebuild();
        }
        if (page == Page.HOST && typing == null && held == null && list == null) {
            Object is = List.of(Hosting.version(), Hosting.possible(), Hosting.guests());
            if (!is.equals(hostState)) {
                hostState = is;
                entriesPage = null;
                requestRebuild();
            }
        }
        if (page == Page.PROFILES && profilesVersion != Profiles.version()) {
            profilesVersion = Profiles.version();
            requestRebuild();
        }
        if (page == Page.ACCOUNTS && accountsVersion != Accounts.version()) {
            accountsVersion = Accounts.version();
            requestRebuild();
        }
        if (page == Page.FLASHBACK && replayState != ReplayLink.state()) {
            replayState = ReplayLink.state();
            entriesPage = null; // other buttons
            requestRebuild();
        }
        if (codesVersion != AwerialCodes.version()) {
            codesVersion = AwerialCodes.version();
            styles.lookAgain();
        }
        if (stylesVersion != styles.version()) {
            stylesVersion = styles.version();
            requestRebuild();
        }
        if (pendingRebuild) {
            pendingRebuild = false;
            searchCursor = searchBox == null ? 0 : searchBox.getCursorPosition(); // now: the key press is over
            rebuilding = true;
            try {
                this.rebuildWidgets();
            } finally {
                rebuilding = false;
            }
        }
        if (searchBox != null) {
            searchBox.visible = !Config.get().menuAnimation || progress() >= 0.6f; // its hint text can't fade, so it appears near the end
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (list != null) {
            listScroll = (int) Math.max(0, Math.min(list.names().length * LINE_H + 8 - listH, listScroll - scrollY * LINE_H));
            return true;
        }
        if (held != null) {
            return true;
        }
        int max = Math.max(0, contentH - bodyH);
        if (max > 0) {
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
        if (list != null) {
            list = null;
            return true;
        }
        if (naming != null && !searching()) {
            switch (event.key()) {
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> nameDone();
                case GLFW.GLFW_KEY_ESCAPE -> naming = null;
                case GLFW.GLFW_KEY_BACKSPACE -> nameTyped = nameTyped.isEmpty() ? nameTyped
                        : nameTyped.substring(0, nameTyped.offsetByCodePoints(nameTyped.length(), -1));
                default -> { }
            }
            return true;
        }
        if (typing != null) {
            switch (event.key()) {
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_TAB -> stopTyping(true);
                case GLFW.GLFW_KEY_ESCAPE -> stopTyping(false);
                case GLFW.GLFW_KEY_BACKSPACE -> typed = typed.isEmpty() ? typed : typed.substring(0, typed.offsetByCodePoints(typed.length(), -1));
                default -> {
                    if (event.isPaste() && typing.kind() == Kind.TEXT) {
                        String more = typed + minecraft.keyboardHandler.getClipboard().replaceAll("[\\p{Cntrl}\u00a7]", "").strip();
                        typed = more.length() > typing.max() ? more.substring(0, typing.max()) : more;
                    }
                }
            }
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_LEFT || event.key() == GLFW.GLFW_KEY_RIGHT) { // one step at a time
            Placed p = searching() ? null : sliderAt(mouseAtX, mouseAtY, false);
            if (p != null) {
                int d = (event.key() == GLFW.GLFW_KEY_LEFT ? -1 : 1) * (minecraft.hasShiftDown() ? 1 : p.e().step());
                choose(p.e(), Math.max(p.e().min(), Math.min(p.e().max(), p.e().getI().getAsInt() + d)));
                return true;
            }
        }
        if (!searching() && Keybinds.OPEN != null && Keybinds.OPEN.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
        Styles.apply();
    }

    @Override
    public void removed() {
        stopTyping(true);
        if (held != null) {
            held = null;
            Config.save();
        }
        styles.close();
        styles = new StyleLibrary(); // for the way back from another screen
        Cosmetics.forgetOwn();
        PackSkies.forgetFound(); // the folder may change until the next time
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
 