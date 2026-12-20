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

    /** Moves every HUD module back to its default place (used by the Edit HUD screen). */
    public static void resetPositions() {
        instance.fpsX = 8;
        instance.fpsY = 8;
        instance.cpsX = 8;
        instance.cpsY = 30;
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
        save();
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