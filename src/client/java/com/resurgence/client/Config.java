package com.resurgence.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.zoom.TransitionType;
import com.resurgence.client.zoom.ZoomOptions;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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

    // Chat Timestamps module (no menu page yet)
    public boolean chatTimestampsEnabled = false;
    public boolean chatTimestamps24h = true;
    public boolean chatTimestampsSeconds = false;

    // Auto GG (no menu page yet, off by default)
    public boolean autoGgEnabled = false;
    public String autoGgMessage = "gg";
    public int autoGgDelay = 1;
    public List<String> autoGgTriggers = new ArrayList<>(List.of(
            "winner", "game over", "victory", "you won", "has won the game", "1st killer"));

    // Fullbright module
    public boolean fullbrightEnabled = false;
    /** Brightness in percent (vanilla stops at 100). */
    public int fullbrightGamma = 400;
    public boolean fullbrightHideDarkness = true;
    /** How much the fog colour is brightened, 0..100. */
    public int fullbrightFog = 0;

    // Zoom module (the options of Zoomify)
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

    public static void resetFullbright() {
        Config d = new Config();
        instance.fullbrightEnabled = d.fullbrightEnabled;
        instance.fullbrightGamma = d.fullbrightGamma;
        instance.fullbrightHideDarkness = d.fullbrightHideDarkness;
        instance.fullbrightFog = d.fullbrightFog;
        save();
    }

    public static void resetZoom() {
        Config d = new Config();
        instance.zoomEnabled = d.zoomEnabled;
        instance.zoomInitial = d.zoomInitial;
        instance.zoomInTime = d.zoomInTime;
        instance.zoomOutTime = d.zoomOutTime;
        instance.zoomInTransition = d.zoomInTransition;
        instance.zoomOutTransition = d.zoomOutTransition;
        instance.zoomAffectHandFov = d.zoomAffectHandFov;
        instance.zoomRetainSteps = d.zoomRetainSteps;
        instance.zoomScroll = d.zoomScroll;
        instance.zoomScrollSteps = d.zoomScrollSteps;
        instance.zoomPerStep = d.zoomPerStep;
        instance.zoomScrollSmoothness = d.zoomScrollSmoothness;
        instance.zoomKeyBehaviour = d.zoomKeyBehaviour;
        instance.zoomKeybindScrolling = d.zoomKeybindScrolling;
        instance.zoomRelativeSensitivity = d.zoomRelativeSensitivity;
        instance.zoomRelativeBobbing = d.zoomRelativeBobbing;
        instance.zoomCinematic = d.zoomCinematic;
        instance.zoomSpyglassBehaviour = d.zoomSpyglassBehaviour;
        instance.zoomOverlayVisibility = d.zoomOverlayVisibility;
        instance.zoomSoundBehaviour = d.zoomSoundBehaviour;
        instance.zoomSecondaryAmount = d.zoomSecondaryAmount;
        instance.zoomSecondaryInTime = d.zoomSecondaryInTime;
        instance.zoomSecondaryOutTime = d.zoomSecondaryOutTime;
        instance.zoomSecondaryHideHud = d.zoomSecondaryHideHud;
        save();
    }

    /** Gson leaves null for a missing or unknown enum name, and hand edits can be out of range. */
    private void sanitizeModules() {
        Config d = new Config();
        if (autoGgMessage == null) autoGgMessage = d.autoGgMessage;
        if (autoGgTriggers == null) autoGgTriggers = d.autoGgTriggers;
        if (zoomInTransition == null) zoomInTransition = d.zoomInTransition;
        if (zoomOutTransition == null) zoomOutTransition = d.zoomOutTransition;
        if (zoomKeyBehaviour == null) zoomKeyBehaviour = d.zoomKeyBehaviour;
        if (zoomSpyglassBehaviour == null) zoomSpyglassBehaviour = d.zoomSpyglassBehaviour;
        if (zoomOverlayVisibility == null) zoomOverlayVisibility = d.zoomOverlayVisibility;
        if (zoomSoundBehaviour == null) zoomSoundBehaviour = d.zoomSoundBehaviour;
        fullbrightGamma = range(fullbrightGamma, 100, 1500);
        fullbrightFog = range(fullbrightFog, 0, 100);
        zoomInitial = range(zoomInitial, 1, 10);
        zoomInTime = range(zoomInTime, 0.1, 5.0);
        zoomOutTime = range(zoomOutTime, 0.1, 5.0);
        zoomScrollSteps = range(zoomScrollSteps, 0, 30);
        zoomPerStep = range(zoomPerStep, 100, 300);
        zoomScrollSmoothness = range(zoomScrollSmoothness, 0, 100);
        zoomRelativeSensitivity = range(zoomRelativeSensitivity, 0, 150);
        zoomCinematic = range(zoomCinematic, 0, 500);
        zoomSecondaryAmount = range(zoomSecondaryAmount, 2, 10);
        zoomSecondaryInTime = range(zoomSecondaryInTime, 6.0, 30.0);
        zoomSecondaryOutTime = range(zoomSecondaryOutTime, 0.1, 5.0);
    }

    private static double range(double v, double lo, double hi) {
        return Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v));
    }

    /** Moves every HUD module back to its default place (used by the Edit HUD screen). */
    public static void resetPositions() {
        instance.fpsX = 8;
        instance.fpsY = 8;
        instance.cpsX = 8;
        instance.cpsY = 30;
        instance.mediaX = 8;
        instance.mediaY = 52;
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
        instance.sanitizeModules();
        save();
    }

    private static int range(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(v, 4000));
    }

    /**
     * Keeps the settings this version does not know (for example of modules that are not in this build),
     * so saving never deletes them from resurgence.json.
     */
    static JsonObject merge(String old, JsonObject current) {
        if (old == null) {
            return current;
        }
        try {
            JsonObject out = JsonParser.parseString(old).getAsJsonObject();
            current.entrySet().forEach(e -> out.add(e.getKey(), e.getValue()));
            return out;
        } catch (RuntimeException e) {
            return current; // not a JSON object: nothing to keep
        }
    }

    public static void save() {
        try {
            Path f = file();
            String old = Files.exists(f) ? Files.readString(f) : null;
            Files.writeString(f, GSON.toJson(merge(old, GSON.toJsonTree(instance).getAsJsonObject())));
        } catch (Exception e) {
            ResurgenceClient.LOGGER.warn("Could not write resurgence.json", e);
        }
    }
}