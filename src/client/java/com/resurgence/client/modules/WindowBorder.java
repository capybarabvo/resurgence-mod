package com.resurgence.client.modules;

/* "Dark window borders" of BactroMod by Bactrosaurus, LGPL-3.0, used with the author's permission. */

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFWNativeWin32;

/** Dark title bar of the game window (Windows 11). Applied when the setting changes, no restart needed. */
public final class WindowBorder {
    private WindowBorder() {}

    private static final int DWMWA_USE_IMMERSIVE_DARK_MODE = 20;
    private static final boolean SUPPORTED = "Windows 11".equals(System.getProperty("os.name"));

    private static boolean applied = false;
    private static boolean failed = false;

    public static void tick(Minecraft mc) {
        boolean want = Config.get().windowBorderEnabled;
        if (!SUPPORTED || failed || want == applied) {
            return;
        }
        try {
            Function set = NativeLibrary.getInstance("dwmapi").getFunction("DwmSetWindowAttribute");
            try (Memory value = new Memory(4)) {
                value.setInt(0, want ? 1 : 0);
                Pointer hwnd = Pointer.createConstant(GLFWNativeWin32.glfwGetWin32Window(mc.getWindow().handle()));
                set.invokeInt(new Object[] {hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, value, 4});
            }
            applied = want;
        } catch (Throwable t) { // a missing library is an Error, and a title bar is not worth a crash
            failed = true;
            ResurgenceClient.LOGGER.warn("Could not change the window border", t);
        }
    }
}
