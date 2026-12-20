package com.resurgence.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class Keybinds {
    private Keybinds() {}

    public static KeyMapping OPEN;

    public static void register() {
        KeyMapping.Category category = KeyMapping.Category.register(ResurgenceClient.id("main"));

        OPEN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.resurgence-client.open_menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new MenuScreen());
                }
            }
        });
    }
}