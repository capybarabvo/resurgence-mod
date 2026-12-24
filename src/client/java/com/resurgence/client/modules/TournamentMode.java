package com.resurgence.client.modules;

import com.resurgence.client.Config;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Pauses what the rules of many tournaments forbid, and gives it back afterwards. What is forbidden differs from
 * one tournament to the next, so every rule can be lifted.
 */
public final class TournamentMode {
    private TournamentMode() {}

    /** Something that can be paused. Without a setter it looks at blocks() by itself. */
    public record Rule(String id, String name, String why, BooleanSupplier on, Consumer<Boolean> set) {}

    private static Config c() {
        return Config.get();
    }

    public static final List<Rule> RULES = List.of(
            new Rule("hitboxes", "Custom Hitboxes", "Shows where players can be hit", () -> c().hitboxEnabled, v -> c().hitboxEnabled = v),
            new Rule("shieldStatus", "Shield Status", "Shows if a shield can block", () -> c().shieldStatusEnabled, v -> c().shieldStatusEnabled = v),
            new Rule("shieldImage", "Shield Image while disabled", "Shows if a shield can block", () -> c().shieldImageEnabled && c().shieldImageOther, null),
            new Rule("reach", "Reach Display", "Shows the distance of your hits", () -> c().reachEnabled, v -> c().reachEnabled = v),
            new Rule("crosshairReach", "Crosshair in reach", "Shows who is close enough to hit", () -> c().crosshairEnabled
                    && (c().crosshairDynamicColor || c().crosshairReachMark != 0), null),
            new Rule("combo", "Combo Counter", "Counts your hits in a row", () -> c().comboEnabled, v -> c().comboEnabled = v),
            new Rule("fullbright", "Fullbright", "Sees in the dark", () -> c().fullbrightEnabled, v -> c().fullbrightEnabled = v),
            new Rule("fog", "Fog", "Sees farther than the others", () -> c().fogEnabled, v -> c().fogEnabled = v),
            new Rule("lowFire", "Low Fire", "Sees more while burning", () -> c().lowFireEnabled, v -> c().lowFireEnabled = v),
            new Rule("lowShield", "Low Shield", "Sees more behind a shield", () -> c().lowShieldEnabled, v -> c().lowShieldEnabled = v),
            new Rule("sideShield", "Side Shield", "Sees more while blocking", () -> c().sideShieldEnabled, v -> c().sideShieldEnabled = v),
            new Rule("itemScale", "Item Scaling", "Sees more past the items in the hand", () -> c().itemScaleEnabled, v -> c().itemScaleEnabled = v),
            new Rule("overlays", "Overlays", "Hides what covers the screen", () -> c().overlaysEnabled, v -> c().overlaysEnabled = v),
            new Rule("zoom", "Zoom", "Sees far away without a spyglass", () -> c().zoomEnabled, v -> c().zoomEnabled = v),
            new Rule("coords", "Coordinates", "Shows where you are", () -> c().coordsEnabled, v -> c().coordsEnabled = v),
            new Rule("autoGg", "Auto GG", "Writes in the chat by itself", () -> c().autoGgEnabled, v -> c().autoGgEnabled = v),
            new Rule("localTime", "Local time", "Turns the night into day", () -> c().localTime != 0, null),
            new Rule("localWeather", "Local weather", "Takes the rain away", () -> c().localWeather != 0, null),
            new Rule("localLight", "Local light", "Makes dark places brighter", () -> c().localLightSky != 100 || c().localLightBlock != 100
                    || c().localLightMinimum != 0 || c().localLightWarmth != 0, null));

    private static volatile Set<String> blocked = Set.of();

    public static boolean active() {
        return c().tournamentEnabled;
    }

    /** For the things that ask by themselves. */
    public static boolean blocks(String id) {
        return blocked.contains(id);
    }

    public static boolean allowed(String id) {
        return c().tournamentAllowed.contains(id);
    }

    public static void allow(String id, boolean yes) {
        c().tournamentAllowed.remove(id);
        if (yes) {
            c().tournamentAllowed.add(id);
        }
        update();
    }

    public static void set(boolean on) {
        c().tournamentEnabled = on;
        update();
    }

    /** Also undoes what is switched on in the menu while the mode is on: it comes back at the end. */
    public static void tick() {
        update();
    }

    /** Gives back what is paused, for a moment: tick() pauses it again. */
    public static void lift() {
        for (Rule r : RULES) {
            if (r.set() != null && c().tournamentPaused.remove(r.id())) {
                r.set().accept(true);
            }
        }
    }

    private static void update() {
        Config c = c();
        boolean changed = false;
        Set<String> now = new HashSet<>();
        for (Rule r : RULES) {
            boolean pause = c.tournamentEnabled && !allowed(r.id());
            if (pause) {
                now.add(r.id());
            }
            if (r.set() == null) {
                continue;
            }
            if (pause && r.on().getAsBoolean()) {
                r.set().accept(false);
                if (!c.tournamentPaused.contains(r.id())) {
                    c.tournamentPaused.add(r.id());
                }
                changed = true;
            } else if (!pause && c.tournamentPaused.remove(r.id())) {
                r.set().accept(true);
                changed = true;
            }
        }
        if (!now.equals(blocked)) {
            blocked = Set.copyOf(now);
        }
        if (changed) {
            Config.save();
        }
    }

    /** What a referee may want to see. Nothing about the player but the name of the game version and the mods. */
    public static String report() {
        FabricLoader loader = FabricLoader.getInstance();
        String version = loader.getModContainer("resurgence-client").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
        StringBuilder s = new StringBuilder("Resurgence Client ").append(version).append(", Minecraft ")
                .append(SharedConstants.getCurrentVersion().name()).append('\n')
                .append("Tournament Mode: ").append(active() ? "on" : "off").append('\n');
        for (Rule r : RULES) {
            s.append("- ").append(r.name()).append(": ").append(blocks(r.id()) ? "paused" : r.on().getAsBoolean() ? "ON" : "off").append('\n');
        }
        return s.append("Mods: ").append(loader.getAllMods().stream().filter(m -> m.getContainingMod().isEmpty())
                .map(m -> m.getMetadata().getId() + " " + m.getMetadata().getVersion().getFriendlyString())
                .sorted().collect(Collectors.joining(", "))).append('\n').toString();
    }

    public static void copyReport() {
        Minecraft.getInstance().keyboardHandler.setClipboard(report());
    }
}
