package com.resurgence.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.resurgence.ResurgenceClient;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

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