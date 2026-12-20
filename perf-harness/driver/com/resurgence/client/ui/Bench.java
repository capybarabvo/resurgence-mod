package com.resurgence.client.ui;

import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class Bench {
    static Class<?> PAGE;
    static Object page(String n) throws Exception { return Enum.valueOf((Class) PAGE, n); }

    static MenuScreen open(String pageName, int w, int h) throws Exception {
        Field lp = MenuScreen.class.getDeclaredField("lastPage");
        lp.setAccessible(true);
        lp.set(null, page(pageName));
        MenuScreen s = new MenuScreen();
        Method set = net.minecraft.client.gui.screens.Screen.class.getDeclaredMethod("setSize", int.class, int.class);
        set.invoke(s, w, h);
        return s;
    }

    static void go(MenuScreen s, String p) throws Exception {
        Method m = MenuScreen.class.getDeclaredMethod("go", PAGE);
        m.setAccessible(true);
        m.invoke(s, page(p));
    }

    public static void main(String[] a) throws Exception {
        PAGE = Class.forName("com.resurgence.client.ui.MenuScreen$Page");
        Config c = Config.get();
        c.menuAnimation = false;
        String[] pages = {"MODS", "FPS", "CPS", "THEMES"};
        String[][] cfgs = {{"liquid", "1"}, {"liquid", "2"}, {"default", "1"}};
        int[] scales = {2, 3, 4};
        System.out.println("steady-state frame (1920x1080 window, hover far away, animation finished)");
        System.out.printf("%-8s %-3s %-5s | %-5s %7s %5s %5s %5s %6s %8s%n",
                "theme", "q", "gui", "page", "fills", "grad", "str", "push", "alloc", "us/frame");
        for (String[] cf : cfgs) {
            c.theme = cf[0]; c.glassQuality = Integer.parseInt(cf[1]);
            for (int sc : scales) {
                Minecraft.guiScale = sc;
                int w = 1920 / sc, h = 1080 / sc;
                for (String p : pages) {
                    MenuScreen s = open(p, w, h);
                    GuiGraphics g = new GuiGraphics();
                    for (int i = 0; i < 3000; i++) s.render(g, 0, 0, 0f);   // JIT warm-up
                    g.reset(); Component.allocs = 0;
                    int N = 4000;
                    long t0 = System.nanoTime();
                    for (int i = 0; i < N; i++) s.render(g, 0, 0, 0f);
                    long dt = System.nanoTime() - t0;
                    System.out.printf("%-8s %-3s %-5d | %-5s %7d %5d %5d %5d %6d %8.1f%n",
                            cf[0], cf[1], sc, p, g.fills / N, g.gradients / N, g.strings / N, g.pose.n / N,
                            Component.allocs / N, dt / 1000.0 / N);
                }
            }
        }

        System.out.println();
        System.out.println("navigation: MODS -> page (first frame after click, then the next frame)");
        c.theme = "liquid"; c.glassQuality = 1; Minecraft.guiScale = 3;
        for (String p : new String[]{"FPS", "CPS", "THEMES", "MODS"}) {
            MenuScreen s = open("MODS", 640, 360);
            GuiGraphics g = new GuiGraphics();
            for (int i = 0; i < 500; i++) s.render(g, 0, 0, 0f);
            go(s, p);
            g.reset(); Component.allocs = 0; Font.widthCalls = 0; Button.created = 0; EditBox.created = 0;
            long t0 = System.nanoTime();
            s.render(g, 0, 0, 0f);
            long first = System.nanoTime() - t0;
            System.out.printf("-> %-6s first frame: %6.0f us  fills=%d alloc=%d font.width=%d buttons=%d editbox=%d%n",
                    p, first / 1000.0, g.fills, Component.allocs, Font.widthCalls, Button.created, EditBox.created);
            g.reset(); Component.allocs = 0; Font.widthCalls = 0;
            t0 = System.nanoTime();
            s.render(g, 0, 0, 0f);
            long second = System.nanoTime() - t0;
            System.out.printf("   %-6s next  frame: %6.0f us  fills=%d alloc=%d font.width=%d%n",
                    "", second / 1000.0, g.fills, Component.allocs, Font.widthCalls);
        }
    }
}
