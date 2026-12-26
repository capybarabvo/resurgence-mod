package com.resurgence.client.ui;

import com.resurgence.client.Config;
import com.resurgence.client.cosmetics.CapeServices;
import com.resurgence.client.cosmetics.Capes;
import com.resurgence.client.cosmetics.Cosmetics;
import com.resurgence.client.cosmetics.Looks;
import com.resurgence.client.hosting.Hosting;
import com.resurgence.client.modules.ReplayLink;
import com.resurgence.client.modules.ShieldImage;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.modules.TournamentMode;
import com.resurgence.client.modules.Tweaks;
import com.resurgence.client.media.FilePicker;
import com.resurgence.client.media.MediaSource;
import com.resurgence.client.sky.SkyPreset;
import com.resurgence.client.styles.AwerialCodes;
import com.resurgence.client.ui.MenuScreen.Entry;
import com.resurgence.client.world.DeathEffects;
import com.resurgence.client.world.LocalWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.stream.Stream;

/** The options of the pages Streamer Mode, Tournament Mode, World, Death animations, Cosmetics, Styles, Accounts and of the main screen. */
final class Options {
    private Options() {}


    static void styleOptions(List<Entry> l, Config c) {
        String s = "Size in your hand";
        l.add(Entry.cycle(s, "Totem", "Less of your screen behind it", Tweaks.TOTEM_SIZES, () -> c.textureTotemSize, v -> c.textureTotemSize = v));
        l.add(Entry.toggle(s, "Small golden apples", "The enchanted ones too", () -> c.textureSmallGapples, v -> c.textureSmallGapples = v));
        l.add(Entry.toggle(s, "Small ender pearls", "", () -> c.textureSmallPearls, v -> c.textureSmallPearls = v));
        l.add(Entry.toggle(s, "Small shield", "Smaller and lower", () -> c.textureSmallShield, v -> c.textureSmallShield = v));
        l.add(Entry.toggle(s, "Side Shield", "On its side; more about it under Mods", () -> c.sideShieldEnabled, v -> c.sideShieldEnabled = v));
        s = "Animations";
        l.add(Entry.cycle(s, "Totem animation", "When a totem saves you: fast takes half the time", Tweaks.TOTEM_POPS, () -> c.textureTotemPop, v -> c.textureTotemPop = v));
        l.add(Entry.toggle(s, "Low fire", "The fire on your screen; more about it under Mods", () -> c.lowFireEnabled, v -> c.lowFireEnabled = v));
        l.add(Entry.toggle(s, "Still fire", "The flames do not move", () -> c.textureStillFire, v -> c.textureStillFire = v));
        l.add(Entry.toggle(s, "Still ender pearls", "For packs with moving ones", () -> c.textureStillPearls, v -> c.textureStillPearls = v));
        l.add(Entry.toggle(s, "No enchant glint", "Nothing shines", () -> c.textureNoGlint, v -> c.textureNoGlint = v));
        l.add(Entry.toggle(s, "No explosion clouds", "See through crystals and anchors that explode", () -> c.textureNoExplosions, v -> c.textureNoExplosions = v));
        s = "Crosshair of the game";
        l.add(Entry.cycle(s, "Size", "In pixels of your screen. The Crosshair mod has its own", new String[] {"Normal", "1", "2", "3", "4"},
                () -> c.textureCrosshairSize, v -> c.textureCrosshairSize = v));
        l.add(Entry.toggle(s, "Invert the background", "Also for a crosshair with a style, which loses its colors", () -> c.textureCrosshairInvert, v -> c.textureCrosshairInvert = v));
    }

    static void styleCodes(List<Entry> l) {
        String s = "A code from Awerial's Pack Editor";
        l.add(Entry.action(s, "Somebody's look", AwerialCodes::status, "Paste", () -> AwerialCodes.use(Minecraft.getInstance().keyboardHandler.getClipboard())));
        l.add(Entry.action(s, "Go back", () -> AwerialCodes.canGoBack() ? "As it was before the last code" : "Nothing to go back to", "Go back", AwerialCodes::goBack));
        AwerialCodes.READY_MADE.forEach((name, code) -> l.add(Entry.action("Ready-made by Awerial", name, () -> "Replaces your styles and their options", "Use",
                () -> AwerialCodes.use(code))));
    }

    static void streamer(List<Entry> l, Config c) {
        String s = "General";
        l.add(Entry.toggle(s, "Enabled", "Hide what should not be seen on a stream", () -> c.streamerEnabled, v -> {
            c.streamerEnabled = v;
            StreamerMode.refresh();
        }));
        l.add(Entry.toggle(s, "On with OBS", "By itself while OBS, Streamlabs or XSplit is running", () -> c.streamerAuto, v -> c.streamerAuto = v));
        s = "Names";
        l.add(Entry.toggle(s, "Hide your name", "In the chat, the player list, the scoreboard and everywhere else", () -> c.streamerName, v -> {
            c.streamerName = v;
            StreamerMode.refresh();
        }));
        l.add(Entry.action(s, "Name to show", () -> Looks.name() == null ? c.streamerAlias : Looks.name() + " (Cosmetics > You)", "Change", () -> Minecraft.getInstance().setScreen(new TextScreen(new MenuScreen(),
                "Name to show", "Letters, digits and _", c.streamerAlias, 16, v -> {
                    c.streamerAlias = StreamerMode.cleanAlias(v);
                    StreamerMode.refresh();
                }))));
        l.add(Entry.toggle(s, "Hide the other players", "They are called Player1, Player2 and so on", () -> c.streamerOthers, v -> {
            c.streamerOthers = v;
            StreamerMode.refresh();
        }));
        l.add(Entry.toggle(s, "Hide skins", "Everybody looks like a new player", () -> c.streamerSkins, v -> c.streamerSkins = v));
        s = "Place";
        l.add(Entry.toggle(s, "Hide the server address", "Also while you type it", () -> c.streamerServer, v -> {
            c.streamerServer = v;
            StreamerMode.refresh();
        }));
        l.add(Entry.toggle(s, "Hide coordinates", "In F3 and in the Coordinates HUD", () -> c.streamerCoords, v -> c.streamerCoords = v));
        s = "Calm";
        l.add(Entry.toggle(s, "Hide the chat", "Until you open it", () -> c.streamerChat, v -> c.streamerChat = v));
        l.add(Entry.toggle(s, "Hide pop-ups", "Advancements, recipes and other boxes in the corner", () -> c.streamerToasts, v -> c.streamerToasts = v));
    }

    /** What is there depends on what Flashback is doing: the page is built again when that changes. */
    static void flashback(List<Entry> l) {
        ReplayLink.State state = ReplayLink.state();
        String s = "Recording";
        if (state == ReplayLink.State.MISSING || state == ReplayLink.State.BROKEN) {
            l.add(Entry.action("Flashback", state == ReplayLink.State.MISSING ? "Flashback is not installed" : "This version is not supported",
                    () -> state == ReplayLink.State.MISSING ? "Put it in the mods folder, next to Resurgence" : "Use its own buttons and keys, or another version",
                    "Open Modrinth", () -> Util.getPlatform().openUri(ReplayLink.PAGE)));
            return;
        }
        boolean recording = state == ReplayLink.State.RECORDING || state == ReplayLink.State.PAUSED;
        if (recording) {
            l.add(Entry.action(s, "Stop and save", () -> state == ReplayLink.State.PAUSED ? "Paused" : "Recording", "Save", ReplayLink::toggle));
            l.add(Entry.action(s, "Pause", () -> "What happens meanwhile is not in it", state == ReplayLink.State.PAUSED ? "Go on" : "Pause", ReplayLink::togglePause));
            long[] asked = new long[1];
            l.add(Entry.action(s, "Throw it away", () -> asked[0] > System.currentTimeMillis() ? "Click again: it cannot be brought back" : "Ends the recording without saving",
                    "Delete", () -> {
                        if (asked[0] > System.currentTimeMillis()) {
                            ReplayLink.discard();
                        } else {
                            asked[0] = System.currentTimeMillis() + 4000;
                        }
                    }));
        } else {
            l.add(Entry.action(s, "Record", () -> state == ReplayLink.State.READY ? "Until you stop it or leave the world"
                    : state == ReplayLink.State.REPLAY ? "Not while you watch a replay" : "Join a world first", "Start", ReplayLink::toggle));
        }
        l.add(Entry.toggle(s, "Start by itself", "In every world and on every server", () -> ReplayLink.get(ReplayLink.Switch.AUTO_START), v -> ReplayLink.set(ReplayLink.Switch.AUTO_START, v)));
        l.add(Entry.toggle(s, "Save when you leave", "Otherwise it goes on in the next world", () -> ReplayLink.get(ReplayLink.Switch.AUTO_FINISH), v -> ReplayLink.set(ReplayLink.Switch.AUTO_FINISH, v)));
        l.add(Entry.toggle(s, "Quick save", "The date is the name, without asking", () -> ReplayLink.get(ReplayLink.Switch.QUICK_SAVE), v -> ReplayLink.set(ReplayLink.Switch.QUICK_SAVE, v)));
        l.add(Entry.toggle(s, "Messages", "In the corner, when it starts and stops", () -> ReplayLink.get(ReplayLink.Switch.TOASTS), v -> ReplayLink.set(ReplayLink.Switch.TOASTS, v)));
        s = "Replays";
        l.add(Entry.action(s, "Your replays", () -> state == ReplayLink.State.NO_WORLD ? "Watch, edit and export" : "Watching one leaves the world you are in", "Open",
                () -> ReplayLink.openReplays(new MenuScreen())));
        l.add(Entry.action(s, "All settings", () -> "The page of Flashback itself", "Open", () -> ReplayLink.openSettings(new MenuScreen())));
        l.add(Entry.action(s, "Keys", () -> "Options > Controls: record and pause, not set at first", "Open",
                () -> Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(new MenuScreen(), Minecraft.getInstance().options))));
    }

    static void tournament(List<Entry> l, Config c) {
        String s = "General";
        l.add(Entry.toggle(s, "Enabled", "What was on comes back when you switch it off", TournamentMode::active, v -> {
            TournamentMode.set(v);
            StreamerMode.refresh();
        }));
        l.add(Entry.toggle(s, "With Streamer Mode", "Both at the same time", () -> c.tournamentStreamer, v -> {
            c.tournamentStreamer = v;
            StreamerMode.refresh();
        }));
        l.add(Entry.toggle(s, "Hide pop-ups", "Nothing slides over the picture", () -> c.tournamentToasts, v -> c.tournamentToasts = v));
        l.add(Entry.action(s, "Report for the referee", () -> "Versions, mods and what is on, as text", "Copy", TournamentMode::copyReport));
        for (TournamentMode.Rule r : TournamentMode.RULES) {
            l.add(Entry.toggle("Pause (follow the rules of your tournament)", r.name(), r.why(),
                    () -> !TournamentMode.allowed(r.id()), v -> TournamentMode.allow(r.id(), !v)));
        }
    }

    static void world(List<Entry> l, Config c) {
        String s = "Time";
        l.add(Entry.cycle(s, "Time of day", "Only on your screen. The Clock HUD keeps the real one", LocalWorld.TIMES, () -> c.localTime, v -> c.localTime = v));
        l.add(Entry.stepper(s, "Hour", () -> c.localHour, v -> c.localHour = v, 0, 23, 1));
        l.add(Entry.stepper(s, "Length of a day, moving (minutes)", () -> c.localDayMinutes, v -> c.localDayMinutes = v, 1, 120, 1));
        s = "Weather";
        l.add(Entry.cycle(s, "Weather", "Only on your screen, in every biome", LocalWorld.WEATHERS, () -> c.localWeather, v -> c.localWeather = v));
        l.add(Entry.stepper(s, "Strength (%)", () -> c.localRain, v -> c.localRain = v, 10, 100, 10));
        l.add(Entry.toggle(s, "Lightning", "Now and then, somewhere around you. It harms nobody", () -> c.localLightning, v -> c.localLightning = v));
        s = "Light";
        l.add(Entry.stepper(s, "Light of the sky (%)", () -> c.localLightSky, v -> c.localLightSky = v, 0, 200, 10));
        l.add(Entry.stepper(s, "Light of torches and lamps (%)", () -> c.localLightBlock, v -> c.localLightBlock = v, 0, 200, 10));
        l.add(Entry.stepper(s, "Least light (%)", () -> c.localLightMinimum, v -> c.localLightMinimum = v, 0, 100, 5));
        l.add(Entry.stepper(s, "Warmth", () -> c.localLightWarmth, v -> c.localLightWarmth = v, -100, 100, 10));
    }

    static void deaths(List<Entry> l, Config c) {
        String s = "Animation";
        l.add(Entry.cycle(s, "Effect", "When somebody dies", DeathEffects.EFFECTS, () -> c.deathEffect, v -> c.deathEffect = v));
        l.add(Entry.action(s, "Try it", () -> Minecraft.getInstance().level == null ? "Join a world first" : "A few blocks in front of you", "Play", DeathEffects::test));
        l.add(Entry.cycle(s, "Body", "What happens to the one who dies", DeathEffects.BODIES, () -> c.deathBody, v -> c.deathBody = v));
        s = "Details";
        l.add(Entry.cycle(s, "For", "Whose death shows it", DeathEffects.WHO, () -> c.deathWho, v -> c.deathWho = v));
        l.add(Entry.stepper(s, "Particles (%)", () -> c.deathAmount, v -> c.deathAmount = v, 25, 300, 25));
        l.add(Entry.toggle(s, "Sound", "Only you hear it", () -> c.deathSound, v -> c.deathSound = v));
    }

    static void cosmetics(List<Entry> l, Config c) {
        String s = "General";
        l.add(Entry.cycle(s, "Worn by", "Nobody else sees it", Cosmetics.WHO, () -> c.cosmeticWho, v -> c.cosmeticWho = v));
        l.add(Entry.toggle(s, "Hide with a weapon in the hand", "As if you had drawn it", () -> c.cosmeticHideHeld, v -> c.cosmeticHideHeld = v));
        l.add(Entry.toggle(s, "Hide with an elytra", "There is no room for both", () -> c.cosmeticHideElytra, v -> c.cosmeticHideElytra = v));
        l.add(Entry.toggle(s, "Enchanted", "The purple shimmer", () -> c.cosmeticGlint, v -> c.cosmeticGlint = v));
        l.add(Entry.toggle(s, "Glow in the dark", "All of it, not only the runes", () -> c.cosmeticGlow, v -> c.cosmeticGlow = v));
        s = "Place";
        l.add(Entry.stepper(s, "Size (%)", () -> c.cosmeticSize, v -> c.cosmeticSize = v, 20, 300, 5));
        l.add(Entry.stepper(s, "Sideways", () -> c.cosmeticSide, v -> c.cosmeticSide = v, -16, 16, 1));
        l.add(Entry.stepper(s, "Up", () -> c.cosmeticHeight, v -> c.cosmeticHeight = v, -16, 16, 1));
        l.add(Entry.stepper(s, "Away from the back", () -> c.cosmeticBehind, v -> c.cosmeticBehind = v, -4, 16, 1));
        l.add(Entry.stepper(s, "Turn (degrees)", () -> c.cosmeticAngle, v -> c.cosmeticAngle = v, -180, 180, 5));
        l.add(Entry.toggle(s, "Mirrored", "Over the other shoulder", () -> c.cosmeticMirror, v -> c.cosmeticMirror = v));
        s = "Swing";
        l.add(Entry.toggle(s, "Swing while you move", "Like a cape, on a spring", () -> c.cosmeticSway, v -> c.cosmeticSway = v));
        l.add(Entry.stepper(s, "Strength", () -> c.cosmeticForce, v -> c.cosmeticForce = v, 0, 600, 20));
        l.add(Entry.stepper(s, "Spring (%)", () -> c.cosmeticSpring, v -> c.cosmeticSpring = v, 5, 80, 5));
        l.add(Entry.stepper(s, "Bounce (%)", () -> c.cosmeticFriction, v -> c.cosmeticFriction = v, 10, 95, 5));
        l.add(Entry.stepper(s, "Farthest out (degrees)", () -> c.cosmeticMaxOut, v -> c.cosmeticMaxOut = v, 0, 90, 5));
        l.add(Entry.stepper(s, "Farthest in (degrees)", () -> c.cosmeticMaxIn, v -> c.cosmeticMaxIn = v, 0, 30, 1));
        l.add(Entry.stepper(s, "Farthest sideways (degrees)", () -> c.cosmeticMaxSide, v -> c.cosmeticMaxSide = v, 0, 60, 5));
        s = "Your own models";
        l.add(Entry.action(s, "Folder", () -> "Put Blockbench files (.bbmodel) in it", "Open", () -> openFolder(Cosmetics.folder())));
    }

    private static void openFolder(Path folder) {
        try {
            Files.createDirectories(folder);
            Util.getPlatform().openPath(folder);
        } catch (IOException e) {
            com.resurgence.ResurgenceClient.LOGGER.warn("Could not make a folder", e);
        }
    }

    static void cape(List<Entry> l, Config c, Config d) {
        String s = "Picture";
        l.add(Entry.action(s, "File", Capes::status, "Choose", () -> FilePicker.open("Picture for the cape", Options::setCape)));
        l.add(Entry.action(s, "Link or path", () -> "Copy it, then paste it here: PNG, JPG, GIF, MP4", "Paste",
                () -> setCape(Minecraft.getInstance().keyboardHandler.getClipboard())));
        l.add(Entry.action(s, "Remove", () -> "Forget this picture; the colors stay", "Remove", () -> setCape("")));
        l.add(Entry.cycle(s, "It is", "The texture of a cape has every side on it, 64 x 32", Capes.LAYOUTS, () -> c.capeLayout, v -> c.capeLayout = v));
        l.add(Entry.cycle(s, "Fit", "Fill cuts off what does not fit", ShieldImage.FITS, () -> c.capeFit, v -> c.capeFit = v));
        l.add(Entry.stepper(s, "Cut: left to right (%)", () -> c.capeAcross, v -> c.capeAcross = v, 0, 100, 5));
        l.add(Entry.stepper(s, "Cut: top to bottom (%)", () -> c.capeDown, v -> c.capeDown = v, 0, 100, 5));
        l.add(Entry.toggle(s, "Inside too", "On the side that touches your back", () -> c.capeInside, v -> c.capeInside = v));
        s = "Look";
        l.add(Entry.cycle(s, "Worn by", "Nobody else sees it", Cosmetics.WHO, () -> c.capeWho, v -> c.capeWho = v));
        l.add(Entry.color(s, "Color", "Edges, lining, and what the picture leaves free", () -> c.capeColor, v -> c.capeColor = v, d.capeColor));
        l.add(Entry.color(s, "Color of the pattern", "The second color of the capes above", () -> c.capeColor2, v -> c.capeColor2 = v, d.capeColor2));
        l.add(Entry.toggle(s, "Enchanted", "The purple shimmer", () -> c.capeGlint, v -> c.capeGlint = v));
        l.add(Entry.toggle(s, "Glow in the dark", "As bright at night as by day", () -> c.capeGlow, v -> c.capeGlow = v));
        s = "Movement";
        l.add(Entry.toggle(s, "Wavy capes", "Soft cloth instead of a board, for every kind of cape", () -> c.capeWave, v -> c.capeWave = v));
        l.add(Entry.cycle(s, "Capes of", "Whose capes wave", ShieldImage.PLAYERS, () -> c.capeWaveWho, v -> c.capeWaveWho = v));
        l.add(Entry.cycle(s, "Kind", "Cloth has weight and air; Bend only curves", Capes.MOVEMENTS, () -> c.capeMove, v -> c.capeMove = v));
        l.add(Entry.toggle(s, "In blocks", "Sixteen boards instead of a smooth curve", () -> c.capeBlocks, v -> c.capeBlocks = v));
        l.add(Entry.stepper(s, "Wind (%)", () -> c.capeWind, v -> c.capeWind = v, 0, 300, 10));
        l.add(Entry.stepper(s, "Flies when you move (%)", () -> c.capeFlight, v -> c.capeFlight = v, 0, 200, 10));
        l.add(Entry.stepper(s, "Weight (%)", () -> c.capeWeight, v -> c.capeWeight = v, 30, 300, 10));
        l.add(Entry.stepper(s, "Stiffness (%)", () -> c.capeStiffness, v -> c.capeStiffness = v, 0, 100, 10));
        l.add(Entry.toggle(s, "Sideways too", "When you turn or walk to the side", () -> c.capeSideways, v -> c.capeSideways = v));
        s = "Capes from other services";
        for (CapeServices.Service v : CapeServices.Service.values()) {
            l.add(Entry.cycle(s, v.label, v.about, CapeServices.PLACES, () -> CapeServices.place(v), n -> CapeServices.place(v, n)));
        }
        l.add(Entry.action(s, "Your own address", () -> c.capeAddress.isEmpty() ? "With $name, $id or $idNoHyphen in it: copy it, then paste it" : c.capeAddress, "Paste", () -> {
            String a = MediaSource.clean(Minecraft.getInstance().keyboardHandler.getClipboard());
            c.capeAddress = MediaSource.isLink(a) ? a : "";
            Config.save();
        }));
        l.add(Entry.cycle(s, "Ask for", "A service gets to know the name or id of who it is asked for", ShieldImage.PLAYERS, () -> c.capeServicesWho, v -> c.capeServicesWho = v));
        l.add(Entry.toggle(s, "Capes of Minecraft come first", "Only players without one get another", () -> c.capeKeepOfficial, v -> c.capeKeepOfficial = v));
        l.add(Entry.toggle(s, "Elytra too", "If the cape has one painted on it", () -> c.capeElytra, v -> c.capeElytra = v));
        l.add(Entry.action(s, "Load again", CapeServices::status, "Load", Capes::again));
        s = "Capes for certain players";
        l.add(Entry.action(s, "Folder", Capes::filesStatus, "Open", () -> {
            openFolder(Capes.folder());
            Capes.again();
        }));
    }

    static void self(List<Entry> l, Config c, Config d) {
        String s = "Name";
        l.add(Entry.toggle(s, "Another name", "In the chat, the list, over your head", () -> c.selfName, v -> {
            c.selfName = v;
            StreamerMode.refresh();
        }));
        l.add(Entry.text(s, "Name", "Others see the real one", "Type a name", Looks.NAME_LENGTH, () -> c.selfNameText, v -> {
            c.selfNameText = Looks.cleanName(v);
            c.selfName = !c.selfNameText.isEmpty();
            StreamerMode.refresh();
        }));
        l.add(Entry.toggle(s, "In a color", "Off = as the server colors it", () -> c.selfNameColored, v -> c.selfNameColored = v));
        l.add(Entry.color(s, "Color of the name", "Palette, RGB or rainbow", () -> c.selfNameColor, v -> {
            c.selfNameColor = v;
            c.selfNameColored = true;
        }, d.selfNameColor));
        s = "Skin";
        l.add(Entry.toggle(s, "Another skin", "The one of your account does not change", () -> c.selfSkin, v -> c.selfSkin = v));
        l.add(Entry.cycle(s, "It comes from", "", Looks.SKINS, () -> c.selfSkinFrom, v -> c.selfSkinFrom = v));
        l.add(Entry.action(s, "File", Looks::skinStatus, "Choose", () -> FilePicker.open("Skin (64 x 64)", Options::setSkin)));
        l.add(Entry.action(s, "Link or path", () -> "Copy it, then paste it here", "Paste", () -> setSkin(Minecraft.getInstance().keyboardHandler.getClipboard())));
        l.add(Entry.text(s, "Skin of a player", "Mojang is asked for it, nobody else", "Type a name", 16, () -> c.selfSkinPlayer, v -> {
            c.selfSkinPlayer = v.replaceAll("\\W", "");
            if (!c.selfSkinPlayer.isEmpty()) {
                c.selfSkin = true;
                c.selfSkinFrom = 1;
            }
        }));
        l.add(Entry.cycle(s, "Arms", "", Looks.ARMS, () -> c.selfArms, v -> c.selfArms = v));
        s = "Armor";
        l.add(Entry.toggle(s, "Other armor", "The look only, not the protection", () -> c.selfArmor, v -> c.selfArmor = v));
        l.add(armor(s, "Helmet", Looks.HELMETS, () -> c.selfHelmet, v -> c.selfHelmet = v));
        l.add(armor(s, "Chestplate", Looks.CHESTPLATES, () -> c.selfChestplate, v -> c.selfChestplate = v));
        l.add(armor(s, "Leggings", Looks.OTHERS, () -> c.selfLeggings, v -> c.selfLeggings = v));
        l.add(armor(s, "Boots", Looks.OTHERS, () -> c.selfBoots, v -> c.selfBoots = v));
        s = "Details of the armor above";
        l.add(armor(s, "Trim", Looks.PATTERNS, () -> c.selfTrimPattern, v -> c.selfTrimPattern = v));
        l.add(armor(s, "Material of the trim", Looks.MATERIALS, () -> c.selfTrimMaterial, v -> c.selfTrimMaterial = v));
        l.add(Entry.color(s, "Color of leather", "", () -> c.selfLeather, v -> c.selfLeather = v, d.selfLeather));
        l.add(Entry.toggle(s, "Enchanted", "The purple shimmer", () -> c.selfArmorGlint, v -> c.selfArmorGlint = v));
    }

    /** Choosing something switches it on: otherwise nothing would seem to happen. */
    private static Entry armor(String section, String label, String[] names, IntSupplier get, IntConsumer set) {
        return Entry.cycle(section, label, "", names, get, v -> {
            set.accept(v);
            Config.get().selfArmor = true;
        });
    }

    static void setSkin(String text) {
        Config c = Config.get();
        c.selfSkinSource = MediaSource.clean(text);
        if (!c.selfSkinSource.isEmpty()) {
            c.selfSkin = true;
            c.selfSkinFrom = 0;
        }
        Config.save();
    }

    static void host(List<Entry> l, Config c) {
        String s = "Your world";
        if (!Hosting.possible()) {
            l.add(Entry.action(s, "You are not in a world of your own", () -> "Open one from the list of your worlds, then come back", "Back", () -> Minecraft.getInstance().setScreen(null)));
        } else {
            l.add(Entry.action(s, Hosting.active() ? "Your world is open" : "Your world is closed", Hosting::status, Hosting.active() ? "Close it" : "Open it", Hosting::toggle));
        }
        l.add(Entry.cycle(s, "Open to", "Who can reach your world", Hosting.REACH, () -> c.hostReach, v -> {
            c.hostReach = v;
            Hosting.changed();
        }));
        if (Hosting.active()) {
            if (c.hostReach == 1) {
                l.add(Entry.action(s, "Address for your friends", Hosting::outsideLine, "Copy", () -> copy(Hosting.outside())));
            } else {
                l.add(Entry.action(s, "Address in this network", () -> Hosting.near().isEmpty() ? "It is in the list of servers by itself"
                        : StreamerMode.hideAddress() ? "Hidden while you stream" : Hosting.near(), "Copy", () -> copy(Hosting.near())));
            }
        }
        s = "Those who join";
        l.add(Entry.cycle(s, "Game mode", "When they come in", Hosting.MODES, () -> c.hostMode, v -> {
            c.hostMode = v;
            Hosting.changed();
        }));
        l.add(Entry.cycle(s, "Cheats", "Who may use commands, as an operator", Hosting.CHEATS, () -> c.hostCheats, v -> {
            c.hostCheats = v;
            Hosting.changed();
        }));
        l.add(Entry.toggle(s, "PvP", "Players can hurt each other", () -> c.hostPvp, v -> c.hostPvp = v));
        l.add(Entry.stepper(s, "Most players, you too", () -> c.hostMost, v -> c.hostMost = v, 2, 30, 1));
        l.add(Entry.text(s, "Port", "Counts the next time you open it", "Any", 5, () -> c.hostPort == 0 ? "" : "" + c.hostPort, v -> {
            int n = v.matches("\\d{1,5}") ? Integer.parseInt(v) : 0;
            c.hostPort = n < 1024 || n > 65535 ? 0 : n;
        }));
        s = "List";
        l.add(Entry.toggle(s, "Only players on the list", "Everybody else is turned away", () -> c.hostListOnly, v -> c.hostListOnly = v));
        l.add(Entry.text(s, "Add a player", "The name in the game", "Type a name", 16, () -> "", v -> {
            String n = v.replaceAll("\\W", "");
            if (!n.isEmpty() && c.hostList.stream().noneMatch(n::equalsIgnoreCase)) {
                List<String> now = new ArrayList<>(c.hostList); // the server may be reading the old one
                now.add(n);
                c.hostList = now;
            }
        }));
        for (String n : List.copyOf(c.hostList)) {
            l.add(Entry.action(s, n, () -> "May come in", "Remove", () -> {
                List<String> now = new ArrayList<>(c.hostList);
                now.remove(n);
                c.hostList = now;
                Config.save();
            }));
        }
        for (Hosting.Guest g : Hosting.guests()) {
            s = g.name();
            l.add(Entry.cycle(s, "Game mode", "", Hosting.GUEST_MODES, () -> Math.max(0, Arrays.asList(Hosting.GUEST_MODES).indexOf(capital(g.mode().getName()))), v -> Hosting.setMode(g.id(), v)));
            l.add(Entry.toggle(s, "Operator", "May use commands", () -> Hosting.isOperator(g.id()), v -> Hosting.setOperator(g.id(), v)));
            l.add(Entry.action(s, "Send away", () -> "With the list on, only those on it can come back", "Kick", () -> Hosting.kick(g.id())));
        }
    }

    private static String capital(String s) {
        return s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
    }

    private static void copy(String s) {
        if (!s.isEmpty()) {
            Minecraft.getInstance().keyboardHandler.setClipboard(s);
        }
    }

    static void setCape(String text) {
        Config c = Config.get();
        c.capeSource = MediaSource.clean(text);
        c.capeEnabled |= !c.capeSource.isEmpty();
        Config.save();
    }

    private static final String[] TITLE_SKIES = Stream.concat(Stream.concat(Stream.of("Waves", "Minecraft"), Arrays.stream(SkyPreset.values()).map(p -> p.label)),
            Stream.of("Your picture")).toArray(String[]::new);

    static void title(List<Entry> l, Config c) {
        String s = "Main screen";
        l.add(Entry.toggle(s, "Main screen of Resurgence", "Its own look and background. Off = the one of the game", () -> c.titleResurgence, v -> c.titleResurgence = v));
        l.add(Entry.cycle(s, "Background", "Waves, the panorama of the game, a moving sky or your own", TITLE_SKIES, () -> {
            SkyPreset p = SkyPreset.byId(c.titleBackground);
            return p != null ? p.ordinal() + 2 : c.titleBackground.equals(TitleMenu.PICTURE) ? TITLE_SKIES.length - 1 : c.titleBackground.equals(TitleMenu.WAVES) ? 0 : 1;
        }, v -> c.titleBackground = v == 0 ? TitleMenu.WAVES : v == 1 ? "minecraft" : v == TITLE_SKIES.length - 1 ? TitleMenu.PICTURE : SkyPreset.values()[v - 2].id()));
        l.add(Entry.color(s, "Color", "The name, the waves and the button under the mouse", () -> c.titleColor, v -> c.titleColor = v, 0xFF6FB1FF));
        l.add(Entry.toggle(s, "Sparks", "Small lights that rise over the waves", () -> c.titleSparks, v -> c.titleSparks = v));
        l.add(Entry.toggle(s, "Your character", "With your skin; drag it to turn it", () -> c.titlePlayer, v -> c.titlePlayer = v));
        l.add(Entry.stepper(s, "Darker (%)", () -> c.titleDim, v -> c.titleDim = v, 0, 90, 10));
        l.add(Entry.action(s, "Your picture", TitleMenu::status, "Choose", () -> FilePicker.open("Background of the main screen", TitleMenu::choose)));
        l.add(Entry.action(s, "Link or path", () -> "Copy it, then paste it here: PNG, JPG, GIF, MP4", "Paste",
                () -> TitleMenu.choose(Minecraft.getInstance().keyboardHandler.getClipboard())));
    }
}
