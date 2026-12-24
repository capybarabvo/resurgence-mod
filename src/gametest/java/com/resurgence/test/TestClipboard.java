package com.resurgence.test;

import com.mojang.blaze3d.platform.ClipboardManager;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFWErrorCallbackI;

/**
 * A clipboard of the game's own. The one of Windows cannot be opened while the screen is locked, and a test must not
 * overwrite what somebody has copied.
 */
final class TestClipboard extends ClipboardManager {
    private String text = "";

    static void use(Minecraft mc) {
        try {
            var field = KeyboardHandler.class.getDeclaredField("clipboardManager");
            field.setAccessible(true);
            field.set(mc.keyboardHandler, new TestClipboard());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public String getClipboard(Window window, GLFWErrorCallbackI errors) {
        return text;
    }

    @Override
    public void setClipboard(Window window, String s) {
        text = s;
    }
}
