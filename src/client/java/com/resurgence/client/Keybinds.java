package com.resurgence.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.modules.ReplayLink;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.modules.TournamentMode;
import com.resurgence.client.hud.MediaPlayer;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.glfw.GLFW;

public final class Keybinds {
    private Keybinds() {}

    public static KeyMapping OPEN;
    public static KeyMapping MEDIA_PLAY_PAUSE;
    public static KeyMapping MEDIA_NEXT;
    public static KeyMapping MEDIA_PREVIOUS;

    public static KeyMapping ZOOM;
    public static KeyMapping ZOOM_SECONDARY;
    public static KeyMapping ZOOM_IN;
    public static KeyMapping ZOOM_OUT;
    public static KeyMapping FULLBRIGHT;
    public static KeyMapping TOGGLE_HITBOXES;
    public static KeyMapping TOGGLE_STREAMER;
    public static KeyMapping TOGGLE_TOURNAMENT;
    public static KeyMapping NEXT_PROFILE;
    public static KeyMapping REPLAY_RECORD;
    public static KeyMapping REPLAY_PAUSE;
    public static KeyMapping TOGGLE_ALL_HUDS;
    public static KeyMapping TOGGLE_INVENTORY_HUD;
    public static KeyMapping TOGGLE_POTION_HUD;
    public static KeyMapping TOGGLE_ARMOR_HUD;

    private static KeyMapping unbound(String name, KeyMapping.Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client." + name, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
    }

    public static void register() {
        KeyMapping.Category category = KeyMapping.Category.register(ResurgenceClient.id("main"));

        OPEN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.open_menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                category));

        // Media keys: not bound by default, set them in Options > Controls.
        MEDIA_PLAY_PAUSE = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.media_play_pause", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        MEDIA_NEXT = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.media_next", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        MEDIA_PREVIOUS = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.media_previous", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));

        // Zoom in / out only matter with "zoomKeybindScrolling", so they are not bound by default.
        ZOOM = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.resurgence-client.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        ZOOM_SECONDARY = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.resurgence-client.zoom_secondary", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, category));
        ZOOM_IN = unbound("zoom_in", category);
        ZOOM_OUT = unbound("zoom_out", category);
        FULLBRIGHT = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.resurgence-client.fullbright", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, category));

        TOGGLE_HITBOXES = unbound("toggle_hitboxes", category);
        TOGGLE_STREAMER = unbound("toggle_streamer", category);
        TOGGLE_TOURNAMENT = unbound("toggle_tournament", category);

        NEXT_PROFILE = unbound("next_profile", category);

        // For Flashback, if it is installed.
        REPLAY_RECORD = unbound("replay_record", category);
        REPLAY_PAUSE = unbound("replay_pause", category);

        // HUD toggles: not bound by default either.
        TOGGLE_ALL_HUDS = unbound("toggle_inventory_huds", category);
        TOGGLE_INVENTORY_HUD = unbound("toggle_inventory_hud", category);
        TOGGLE_POTION_HUD = unbound("toggle_potion_hud", category);
        TOGGLE_ARMOR_HUD = unbound("toggle_armor_hud", category);

        // On the main screen too: accounts can only be changed outside of a world.
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen) {
                ScreenKeyboardEvents.afterKeyPress(screen).register((s, key) -> {
                    if (OPEN.matches(key) && client.screen == s) {
                        client.setScreen(MenuScreen.over(s));
                    }
                });
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (FULLBRIGHT.consumeClick()) {
                Config.get().fullbrightEnabled = !Config.get().fullbrightEnabled;
                Config.save();
            }
            while (TOGGLE_HITBOXES.consumeClick()) {
                Config.get().hitboxEnabled ^= true;
                Config.save();
            }
            while (TOGGLE_STREAMER.consumeClick()) {
                Config.get().streamerEnabled ^= true;
                StreamerMode.refresh();
                Config.save();
            }
            while (TOGGLE_TOURNAMENT.consumeClick()) {
                TournamentMode.set(!TournamentMode.active());
                StreamerMode.refresh();
                Config.save();
            }
            while (NEXT_PROFILE.consumeClick()) {
                Profiles.next();
            }
            while (REPLAY_RECORD.consumeClick()) {
                ReplayLink.toggle();
            }
            while (REPLAY_PAUSE.consumeClick()) {
                ReplayLink.togglePause();
            }
            while (TOGGLE_ALL_HUDS.consumeClick()) {
                Hud.toggleInventoryHuds();
            }
            while (TOGGLE_INVENTORY_HUD.consumeClick()) {
                Config.get().invHudEnabled ^= true;
                Config.save();
            }
            while (TOGGLE_POTION_HUD.consumeClick()) {
                Config.get().potionHudEnabled ^= true;
                Config.save();
            }
            while (TOGGLE_ARMOR_HUD.consumeClick()) {
                Config.get().armorHudEnabled ^= true;
                Config.save();
            }
            while (MEDIA_PLAY_PAUSE.consumeClick()) {
                MediaPlayer.playPause();
            }
            while (MEDIA_NEXT.consumeClick()) {
                MediaPlayer.next();
            }
            while (MEDIA_PREVIOUS.consumeClick()) {
                MediaPlayer.previous();
            }
            while (OPEN.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new MenuScreen());
                }
            }
        });
    }
}
