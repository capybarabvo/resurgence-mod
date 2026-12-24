package com.resurgence.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.modules.TournamentMode;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Sets of module settings with a name, made by the player: which modules are on, how they look and where they are.
 * Whatever is changed while a profile is in use belongs to it. Themes, styles, skies, cosmetics and accounts are the
 * same in all of them, and so are Streamer and Tournament Mode, which nobody wants to lose by changing a profile.
 */
public final class Profiles {
    private Profiles() {}

    public static final int NAME_LENGTH = 24;
    public static final int MOST = 50;

    /** Settings that begin like this belong to a profile. */
    static final List<String> PREFIXES = List.of("fps", "cps", "crosshair", "media", "invHud", "potionHud", "armorHud", "armorPart", "zoom",
            "reach", "scoreboard", "motionBlur", "fullbright", "nightVision", "fog", "lowFire", "lowShield", "itemScale", "overlays",
            "boatMap", "riptideShield", "gamemodeSwitcher", "windowBorder", "totem", "combo", "coords", "keys", "ping", "direction",
            "speed", "clock", "session", "hitbox", "sideShield", "shieldStatus", "darkMode", "chatTimestamps", "hudScales", "hudShapes");

    static boolean covers(String field) {
        return !field.equals("crosshairPresets") && PREFIXES.stream().anyMatch(field::startsWith); // the drawings are a collection
    }

    /** The settings are as they were when the profile was last left, or null: just made from what is there now. */
    private static final class Profile {
        String name;
        JsonObject settings;
    }

    private static final class Stored {
        String active = "";
        List<Profile> profiles = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Stored stored;
    private static int version;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("resurgence").resolve("profiles.json");
    }

    private static Stored stored() {
        if (stored == null) {
            stored = new Stored();
            Path f = file();
            try {
                if (Files.exists(f)) {
                    Stored s = GSON.fromJson(Files.readString(f), Stored.class);
                    if (s != null && s.profiles != null) {
                        s.profiles.removeIf(p -> p == null || p.name == null || p.name.isBlank());
                        stored = s;
                    }
                }
            } catch (Exception e) {
                ResurgenceClient.LOGGER.warn("Could not read profiles.json", e);
                try {
                    Files.copy(f, f.resolveSibling("profiles.json.broken"), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception second) {
                    ResurgenceClient.LOGGER.warn("Could not keep a copy of it", second);
                }
            }
            if (stored.active == null || find(stored.active) == null) {
                stored.active = "";
            }
        }
        return stored;
    }

    private static void save() {
        version++;
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Path part = f.resolveSibling("profiles.json.tmp");
            Files.writeString(part, GSON.toJson(stored));
            Files.move(part, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ResurgenceClient.LOGGER.warn("Could not write profiles.json", e);
        }
    }

    private static Profile find(String name) {
        for (Profile p : stored.profiles) {
            if (p.name.equalsIgnoreCase(name)) {
                return p;
            }
        }
        return null;
    }

    /** Goes up with every change. */
    public static int version() {
        return version;
    }

    public static List<String> names() {
        return stored().profiles.stream().map(p -> p.name).toList();
    }

    /** The name of the profile in use, or "". */
    public static String active() {
        return stored().active;
    }

    /** Without what does not belong into a name. */
    static String clean(String name) {
        String s = name.replaceAll("[\\p{Cntrl}\u00a7]", "").replaceAll("\\s+", " ").trim();
        return s.length() > NAME_LENGTH ? s.substring(0, NAME_LENGTH).trim() : s;
    }

    /** Null if the name can be used, or else what is wrong with it. @param old the profile that gets the name, or null */
    public static String problem(String name, String old) {
        stored();
        String s = clean(name);
        if (s.isEmpty()) {
            return "It needs a name";
        }
        Profile p = find(s);
        return p != null && !p.name.equals(old) ? "There is one with this name" : null;
    }

    /** A new profile with the settings as they are now; it is in use from then on. */
    public static boolean create(String name) {
        if (problem(name, null) != null || stored().profiles.size() >= MOST) {
            return false;
        }
        keep();
        Profile p = new Profile();
        p.name = clean(name);
        p.settings = now();
        stored.profiles.add(p);
        stored.active = p.name;
        save();
        return true;
    }

    public static boolean rename(String old, String name) {
        Profile p = stored() == null ? null : find(old);
        if (p == null || problem(name, p.name) != null) {
            return false;
        }
        boolean active = p.name.equals(stored.active);
        p.name = clean(name);
        if (active) {
            stored.active = p.name;
        }
        save();
        return true;
    }

    /** The settings stay as they are. */
    public static void remove(String name) {
        Profile p = stored() == null ? null : find(name);
        if (p != null) {
            stored.profiles.remove(p);
            if (p.name.equals(stored.active)) {
                stored.active = "";
            }
            save();
        }
    }

    public static boolean use(String name) {
        Profile p = stored() == null ? null : find(name);
        if (p == null || p.name.equals(stored.active)) {
            return false;
        }
        keep();
        TournamentMode.lift();
        Config.apply(p.settings == null ? new JsonObject() : p.settings, Profiles::covers);
        TournamentMode.tick(); // what a tournament forbids stays paused
        stored.active = p.name;
        Config.save();
        save();
        return true;
    }

    /** For the key. */
    public static void next() {
        List<String> l = names();
        Minecraft mc = Minecraft.getInstance();
        if (l.isEmpty()) {
            mc.gui.setOverlayMessage(Component.literal("You have no profiles yet: make one in the menu, under Mods"), false);
            return;
        }
        use(l.get((l.indexOf(active()) + 1) % l.size()));
        mc.gui.setOverlayMessage(Component.literal("Profile: " + active()), false);
    }

    /** What was changed since the profile was chosen belongs to it. */
    private static void keep() {
        Profile p = stored().active.isEmpty() ? null : find(stored.active);
        if (p != null) {
            p.settings = now();
        }
    }

    private static JsonObject now() {
        TournamentMode.lift(); // paused is not switched off
        JsonObject o = Config.part(Profiles::covers);
        TournamentMode.tick();
        return o;
    }

    /** For the test. */
    public static void forget() {
        stored = null;
        version++;
    }
}
