package com.resurgence.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.hud.MediaPlayer;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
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

        ZOOM = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        ZOOM_SECONDARY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.zoom_secondary", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, category));
        ZOOM_IN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.zoom_in", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        ZOOM_OUT = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.zoom_out", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        FULLBRIGHT = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.fullbright", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (FULLBRIGHT.consumeClick()) {
                Config.get().fullbrightEnabled = !Config.get().fullbrightEnabled;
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