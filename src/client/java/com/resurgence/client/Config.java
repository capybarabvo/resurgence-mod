package com.resurgence.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.hud.ArmorHud;
import com.resurgence.client.zoom.TransitionType;
import com.resurgence.client.zoom.ZoomOptions;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Settings stored in .minecraft/config/resurgence.json */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance = new Config();

    // Menu
    public String theme = "default";
    /** Smooth TrueType font in the client menu (false = Minecraft's pixel font). */
    public boolean smoothFont = true;
    /** Open animation of the menu (false = the menu simply appears; useful on slow PCs). */
    public boolean menuAnimation = true;
    /**
     * Cost of the Liquid Glass theme: 0 = low (no shadow, almost no borders), 1 = balanced (default,
     * cheaper shadow and borders), 2 = high (full effects, about twice as many rectangles to draw).
     */
    public int glassQuality = 1;

    // FPS module
    public boolean fpsEnabled = true;
    public int fpsX = 8;
    public int fpsY = 8;
    public boolean fpsBackground = true;
    public boolean fpsColorByValue = true;

    // CPS module
    public boolean cpsEnabled = true;
    public int cpsX = 8;
    public int cpsY = 30;
    public boolean cpsBackground = true;
    public boolean cpsShowRight = false;

    // Crosshair module (sizes are in real screen pixels, so it looks the same at every GUI scale)
    public boolean crosshairEnabled = true;
    /** Index into CrosshairShape.STYLES. */
    public int crosshairStyle = 0;
    /** Index into CrosshairShape.COLORS. */
    public int crosshairColor = 0;
    public int crosshairOpacity = 100;
    /** Length of each arm (or radius of the circle / diamond / dot), in pixels. */
    public int crosshairSize = 8;
    public int crosshairThickness = 2;
    public int crosshairGap = 4;
    public boolean crosshairOutline = true;
    public boolean crosshairCenterDot = false;
    /** Switch to crosshairEntityColor while an entity is under the crosshair. */
    public boolean crosshairDynamicColor = true;
    public int crosshairEntityColor = 2;
    /** Short flash of crosshairFlashColor every time you swing. */
    public boolean crosshairAttackFlash = true;
    public int crosshairFlashColor = 4;

    // Media player module (what is playing on your PC: Windows media session, Linux playerctl)
    public boolean mediaEnabled = false;
    public int mediaX = 8;
    public int mediaY = 52;
    public int mediaWidth = 160;
    public boolean mediaBackground = true;
    public boolean mediaProgress = true;

    // Inventory HUD (opacity and scale are percentages)
    public boolean invHudEnabled = false;
    public int invHudX = 8;
    public int invHudY = 96;
    public int invHudScale = 100;
    public boolean invHudBackground = true;
    public int invHudOpacity = 60;
    public boolean invHudMini = false;
    public boolean invHudVertical = false;
    public boolean invHudAnimated = true;
    public boolean invHudHideWhenEmpty = false;
    public boolean invHudShowWithDebug = false;

    // Potion HUD
    public boolean potionHudEnabled = false;
    public int potionHudX = 254;
    public int potionHudY = 8;
    public int potionHudScale = 100;
    public boolean potionHudBackground = true;
    public int potionHudOpacity = 60;
    public boolean potionHudMini = false;
    public boolean potionHudHorizontal = false;
    /** Extra space between effects, -5..5. */
    public int potionHudGap = 0;
    /** Time left that fills the whole bar in mini mode. */
    public int potionHudBarSeconds = 60;
    public boolean potionHudShowHidden = false;
    public boolean potionHudAllLevels = false;
    public boolean potionHudShowWithDebug = false;
    /** Registry names of effects that are never shown, like "minecraft:night_vision". */
    public List<String> potionHudHiddenEffects = new ArrayList<>();

    // Armor HUD
    public boolean armorHudEnabled = false;
    public int armorHudX = 184;
    public int armorHudY = 40;
    public int armorHudScale = 100;
    public boolean armorHudBackground = true;
    public int armorHudOpacity = 60;
    /** true = one box with every part, false = each part has its own position. */
    public boolean armorHudMoveAll = true;
    public int[] armorPartX = defaultPartX();
    public int[] armorPartY = defaultPartY();
    /** Index into ArmorHud.DURABILITY_TYPES. */
    public int armorHudDurability = 0;
    public boolean armorHudBars = true;
    /** Damageable items with more durability left than this percentage are hidden (100 = never). */
    public int armorHudHideAbove = 100;
    public boolean armorHudShowEmpty = false;
    public boolean armorHudItemCount = true;
    public boolean armorHudArrowsWithoutWeapon = false;
    public boolean armorHudShowWithDebug = false;
    public boolean armorHudHelmet = true;
    public boolean armorHudChestplate = true;
    public boolean armorHudLeggings = true;
    public boolean armorHudBoots = true;
    public boolean armorHudMainHand = true;
    public boolean armorHudOffHand = true;
    public boolean armorHudArrows = true;
    public boolean armorHudFreeSlots = true;

    private static int[] defaultPartX() {
        int[] x = new int[ArmorHud.PARTS];
        Arrays.fill(x, 184);
        return x;
    }

    private static int[] defaultPartY() {
        int[] y = new int[ArmorHud.PARTS];
        for (int i = 0; i < y.length; i++) {
            y[i] = 40 + i * 24;
        }
        return y;
    }

    /** Settings only: positions are reset from the Edit HUD screen. */
    public static void resetInventoryHud() {
        Config d = new Config();
        instance.invHudEnabled = d.invHudEnabled;
        instance.invHudScale = d.invHudScale;
        instance.invHudBackground = d.invHudBackground;
        instance.invHudOpacity = d.invHudOpacity;
        instance.invHudMini = d.invHudMini;
        instance.invHudVertical = d.invHudVertical;
        instance.invHudAnimated = d.invHudAnimated;
        instance.invHudHideWhenEmpty = d.invHudHideWhenEmpty;
        instance.invHudShowWithDebug = d.invHudShowWithDebug;
        save();
    }

    public static void resetPotionHud() {
        Config d = new Config();
        instance.potionHudEnabled = d.potionHudEnabled;
        instance.potionHudScale = d.potionHudScale;
        instance.potionHudBackground = d.potionHudBackground;
        instance.potionHudOpacity = d.potionHudOpacity;
        instance.potionHudMini = d.potionHudMini;
        instance.potionHudHorizontal = d.potionHudHorizontal;
        instance.potionHudGap = d.potionHudGap;
        instance.potionHudBarSeconds = d.potionHudBarSeconds;
        instance.potionHudShowHidden = d.potionHudShowHidden;
        instance.potionHudAllLevels = d.potionHudAllLevels;
        instance.potionHudShowWithDebug = d.potionHudShowWithDebug;
        instance.potionHudHiddenEffects = d.potionHudHiddenEffects;
        save();
    }

    public static void resetArmorHud() {
        Config d = new Config();
        instance.armorHudEnabled = d.armorHudEnabled;
        instance.armorHudScale = d.armorHudScale;
        instance.armorHudBackground = d.armorHudBackground;
        instance.armorHudOpacity = d.armorHudOpacity;
        instance.armorHudMoveAll = d.armorHudMoveAll;
        instance.armorHudDurability = d.armorHudDurability;
        instance.armorHudBars = d.armorHudBars;
        instance.armorHudHideAbove = d.armorHudHideAbove;
        instance.armorHudShowEmpty = d.armorHudShowEmpty;
        instance.armorHudItemCount = d.armorHudItemCount;
        instance.armorHudArrowsWithoutWeapon = d.armorHudArrowsWithoutWeapon;
        instance.armorHudShowWithDebug = d.armorHudShowWithDebug;
        instance.armorHudHelmet = d.armorHudHelmet;
        instance.armorHudChestplate = d.armorHudChestplate;
        instance.armorHudLeggings = d.armorHudLeggings;
        instance.armorHudBoots = d.armorHudBoots;
        instance.armorHudMainHand = d.armorHudMainHand;
        instance.armorHudOffHand = d.armorHudOffHand;
        instance.armorHudArrows = d.armorHudArrows;
        instance.armorHudFreeSlots = d.armorHudFreeSlots;
        save();
    }

    // Zoom module
    public boolean zoomEnabled = false;
    public int zoomInitial = 4;
    public double zoomInTime = 1.0;
    public double zoomOutTime = 0.5;
    public TransitionType zoomInTransition = TransitionType.EASE_OUT_EXP;
    public TransitionType zoomOutTransition = TransitionType.EASE_OUT_EXP;
    public boolean zoomAffectHandFov = true;
    public boolean zoomRetainSteps = false;
    public boolean zoomScroll = true;
    public int zoomScrollSteps = 10;
    public int zoomPerStep = 150;
    public int zoomScrollSmoothness = 70;
    public ZoomOptions.KeyBehaviour zoomKeyBehaviour = ZoomOptions.KeyBehaviour.HOLD;
    public boolean zoomKeybindScrolling = false;
    public int zoomRelativeSensitivity = 100;
    public boolean zoomRelativeBobbing = true;
    public int zoomCinematic = 0;
    public ZoomOptions.SpyglassBehaviour zoomSpyglassBehaviour = ZoomOptions.SpyglassBehaviour.COMBINE;
    public ZoomOptions.OverlayVisibility zoomOverlayVisibility = ZoomOptions.OverlayVisibility.HOLDING;
    public ZoomOptions.SoundBehaviour zoomSoundBehaviour = ZoomOptions.SoundBehaviour.WITH_OVERLAY;
    public int zoomSecondaryAmount = 4;
    public double zoomSecondaryInTime = 10.0;
    public double zoomSecondaryOutTime = 1.0;
    public boolean zoomSecondaryHideHud = true;

    // Fullbright module
    public boolean fullbrightEnabled = false;
    public int fullbrightGamma = 400;
    public boolean fullbrightHideDarkness = true;
    public int fullbrightFog = 0;

    // Auto GG module
    public boolean autoGgEnabled = false;
    public String autoGgMessage = "gg";
    public int autoGgDelay = 1;
    public String[] autoGgTriggers = {"winner", "game over", "victory", "you won", "has won the game", "1st killer"};

    // Dark Mode module (Visual)
    public boolean darkModeEnabled = false;

    // Chat Timestamps module
    public boolean chatTimestampsEnabled = false;
    public boolean chatTimestamps24h = true;
    public boolean chatTimestampsSeconds = false;

    public static Config get() {
        return instance;
    }

    public static void resetFps() {
        instance.fpsEnabled = true;
        instance.fpsBackground = true;
        instance.fpsColorByValue = true;
        save();
    }

    public static void resetCps() {
        instance.cpsEnabled = true;
        instance.cpsBackground = true;
        instance.cpsShowRight = false;
        save();
    }

    public static void resetCrosshair() {
        Config d = new Config();
        instance.crosshairEnabled = d.crosshairEnabled;
        instance.crosshairStyle = d.crosshairStyle;
        instance.crosshairColor = d.crosshairColor;
        instance.crosshairOpacity = d.crosshairOpacity;
        instance.crosshairSize = d.crosshairSize;
        instance.crosshairThickness = d.crosshairThickness;
        instance.crosshairGap = d.crosshairGap;
        instance.crosshairOutline = d.crosshairOutline;
        instance.crosshairCenterDot = d.crosshairCenterDot;
        instance.crosshairDynamicColor = d.crosshairDynamicColor;
        instance.crosshairEntityColor = d.crosshairEntityColor;
        instance.crosshairAttackFlash = d.crosshairAttackFlash;
        instance.crosshairFlashColor = d.crosshairFlashColor;
        save();
    }

    public static void resetMedia() {
        Config d = new Config();
        instance.mediaEnabled = d.mediaEnabled;
        instance.mediaWidth = d.mediaWidth;
        instance.mediaBackground = d.mediaBackground;
        instance.mediaProgress = d.mediaProgress;
        save();
    }

    /** Moves every HUD module back to its default place (used by the Edit HUD screen). */
    public static void resetPositions() {
        instance.fpsX = 8;
        instance.fpsY = 8;
        instance.cpsX = 8;
        instance.cpsY = 30;
        instance.mediaX = 8;
        instance.mediaY = 52;
        Config d = new Config();
        instance.invHudX = d.invHudX;
        instance.invHudY = d.invHudY;
        instance.potionHudX = d.potionHudX;
        instance.potionHudY = d.potionHudY;
        instance.armorHudX = d.armorHudX;
        instance.armorHudY = d.armorHudY;
        instance.armorPartX = d.armorPartX;
        instance.armorPartY = d.armorPartY;
        save();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("resurgence.json");
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                Config c = GSON.fromJson(Files.readString(f), Config.class);
                if (c != null) {
                    instance = c;
                }
            }
        } catch (Exception e) {
            ResurgenceClient.LOGGER.warn("Could not read resurgence.json, using defaults", e);
        }
        if (instance.theme == null) {
            instance.theme = "default";
        }
        instance.glassQuality = Math.max(0, Math.min(2, instance.glassQuality));
        instance.fpsX = clamp(instance.fpsX);
        instance.fpsY = clamp(instance.fpsY);
        instance.cpsX = clamp(instance.cpsX);
        instance.cpsY = clamp(instance.cpsY);
        instance.mediaX = clamp(instance.mediaX);
        instance.mediaY = clamp(instance.mediaY);
        instance.mediaWidth = range(instance.mediaWidth, 120, 260);
        instance.crosshairStyle = range(instance.crosshairStyle, 0, com.resurgence.client.hud.CrosshairShape.STYLES.length - 1);
        int colors = com.resurgence.client.hud.CrosshairShape.COLORS.length - 1;
        instance.crosshairColor = range(instance.crosshairColor, 0, colors);
        instance.crosshairEntityColor = range(instance.crosshairEntityColor, 0, colors);
        instance.crosshairFlashColor = range(instance.crosshairFlashColor, 0, colors);
        instance.crosshairOpacity = range(instance.crosshairOpacity, 10, 100);
        instance.crosshairSize = range(instance.crosshairSize, 1, 40);
        instance.crosshairThickness = range(instance.crosshairThickness, 1, 8);
        instance.crosshairGap = range(instance.crosshairGap, 0, 30);
        instance.invHudX = clamp(instance.invHudX);
        instance.invHudY = clamp(instance.invHudY);
        instance.invHudScale = range(instance.invHudScale, 50, 200);
        instance.invHudOpacity = range(instance.invHudOpacity, 0, 100);
        instance.potionHudX = clamp(instance.potionHudX);
        instance.potionHudY = clamp(instance.potionHudY);
        instance.potionHudScale = range(instance.potionHudScale, 50, 200);
        instance.potionHudOpacity = range(instance.potionHudOpacity, 0, 100);
        instance.potionHudGap = range(instance.potionHudGap, -5, 5);
        instance.potionHudBarSeconds = range(instance.potionHudBarSeconds, 10, 600);
        if (instance.potionHudHiddenEffects == null) {
            instance.potionHudHiddenEffects = new ArrayList<>();
        }
        instance.armorHudX = clamp(instance.armorHudX);
        instance.armorHudY = clamp(instance.armorHudY);
        instance.armorHudScale = range(instance.armorHudScale, 50, 200);
        instance.armorHudOpacity = range(instance.armorHudOpacity, 0, 100);
        instance.armorHudDurability = range(instance.armorHudDurability, 0, ArmorHud.DURABILITY_TYPES.length - 1);
        instance.armorHudHideAbove = range(instance.armorHudHideAbove, 0, 100);
        if (instance.armorPartX == null || instance.armorPartX.length != ArmorHud.PARTS) {
            instance.armorPartX = defaultPartX();
        }
        if (instance.armorPartY == null || instance.armorPartY.length != ArmorHud.PARTS) {
            instance.armorPartY = defaultPartY();
        }
        // Gson leaves null behind for a name it does not know.
        Config d = new Config();
        if (instance.zoomInTransition == null) instance.zoomInTransition = d.zoomInTransition;
        if (instance.zoomOutTransition == null) instance.zoomOutTransition = d.zoomOutTransition;
        if (instance.zoomKeyBehaviour == null) instance.zoomKeyBehaviour = d.zoomKeyBehaviour;
        if (instance.zoomSpyglassBehaviour == null) instance.zoomSpyglassBehaviour = d.zoomSpyglassBehaviour;
        if (instance.zoomOverlayVisibility == null) instance.zoomOverlayVisibility = d.zoomOverlayVisibility;
        if (instance.zoomSoundBehaviour == null) instance.zoomSoundBehaviour = d.zoomSoundBehaviour;
        save();
    }

    private static int range(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(v, 4000));
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (Exception e) {
            ResurgenceClient.LOGGER.warn("Could not write resurgence.json", e);
        }
    }
}