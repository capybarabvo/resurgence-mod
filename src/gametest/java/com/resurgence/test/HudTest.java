package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.ui.HudEditScreen;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;

/**
 * Every HUD module on: positions, click counting, the config file, and pictures. Called by DarkModeTest in its
 * world: with JEI installed, joining a second world in one run makes Fabric's test network synchronizer give up.
 */
final class HudTest {
    private HudTest() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        context.runOnClient(mc -> brokenConfigIsKept());
        context.runOnClient(mc -> {
            mc.getToastManager().clear();
            Config c = Config.get();
            c.fpsEnabled = c.cpsEnabled = c.crosshairEnabled = c.invHudEnabled = true;
            c.potionHudEnabled = c.armorHudEnabled = c.armorHudShowEmpty = true;
        });
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("clear @a");
        world.getServer().runCommand("give @a minecraft:diamond_sword");
        world.getServer().runCommand("effect give @a minecraft:speed 100 1");
        world.getServer().runCommand("effect give @a minecraft:night_vision 200");
        context.waitTicks(20);

        for (int i = 0; i < 3; i++) {
            context.getInput().pressMouse(0);
        }
        context.waitTicks(1);
        int clicks = context.computeOnClient(mc -> leftClicks());
        if (clicks != 3) {
            throw new AssertionError("3 clicks were counted as " + clicks);
        }
        context.takeScreenshot("hud-all");

        // Saved in a much bigger window: everything must still be on screen.
        context.runOnClient(mc -> {
            Config c = Config.get();
            c.fpsX = c.fpsY = c.cpsX = c.mediaX = c.mediaY = c.potionHudX = c.armorHudY = 4000;
            for (Hud.Module m : Hud.Module.values()) {
                int[] size = Hud.size(m);
                if (Hud.getX(m) + size[0] > mc.getWindow().getGuiScaledWidth()
                        || Hud.getY(m) + size[1] > mc.getWindow().getGuiScaledHeight()) {
                    throw new AssertionError(m + " is off screen");
                }
            }
        });
        context.waitTicks(2);
        context.takeScreenshot("hud-far-positions");

        context.runOnClient(mc -> Config.resetPositions());
        context.setScreen(HudEditScreen::new);
        context.waitTicks(5);
        context.takeScreenshot("hud-editor");

        editor(context);

        context.setScreen(MenuScreen::new);
        context.waitTicks(10);
        context.takeScreenshot("hud-menu");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** Edit HUD with the real mouse and keyboard. */
    static void editor(ClientGameTestContext context) {
        boolean[] on = context.computeOnClient(mc -> {
            Config c = Config.get();
            boolean[] was = {c.potionHudEnabled, c.armorHudEnabled, c.coordsEnabled, c.mediaEnabled};
            c.potionHudEnabled = c.armorHudEnabled = false;
            c.coordsEnabled = c.mediaEnabled = true;
            Config.resetPositions();
            Hud.setPos(Hud.Module.INVENTORY, 200, 60);
            Hud.setPos(Hud.Module.COORDS, 150, 12);
            return was;
        });
        context.setScreen(HudEditScreen::new);
        context.waitTicks(2);
        int[] screen = context.computeOnClient(mc -> new int[]{mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});

        // Shift and the corner at the bottom left: only the size, and the top right corner stays.
        context.getInput().holdShift();
        int[] old = box(context, Hud.Module.COORDS);
        drag(context, old[0] - 1, old[1] + old[3] + 1, -old[2] / 2, old[3] / 2, "editor-resize");
        int[] now = box(context, Hud.Module.COORDS);
        check("bigger: " + scale(context, Hud.Module.COORDS) + "%", Math.abs(scale(context, Hud.Module.COORDS) - 150) <= 3);
        check("the size on the screen", Math.abs(now[2] - old[2] * 1.5) <= 3 && Math.abs(now[3] - old[3] * 1.5) <= 3);
        check("the top right corner stays", now[0] + now[2] == old[0] + old[2] && now[1] == old[1]);
        drag(context, now[0] - 1, now[1] + now[3] + 1, now[2], -now[3], null);
        check("not smaller than 50%", scale(context, Hud.Module.COORDS) == Hud.MIN_SCALE);
        context.getInput().releaseShift();
        key(context, GLFW.GLFW_KEY_Z, true);
        check("undo of the size", java.util.Arrays.equals(now, box(context, Hud.Module.COORDS)));

        // Without Shift any shape: narrower and higher in one go, exactly as far as the mouse. Alt: nothing to snap to.
        context.getInput().holdAlt();
        now = box(context, Hud.Module.COORDS);
        drag(context, now[0] - 1, now[1] + now[3] + 1, 25, 45, "editor-shape");
        int[] shaped = box(context, Hud.Module.COORDS);
        check("narrower and higher", shaped[2] == now[2] - 25 && shaped[3] == now[3] + 45);
        check("the top right corner stays again", shaped[0] == now[0] + 25 && shaped[1] == now[1]);
        // At the left edge of the screen the corner on the right does it.
        int[] fps = box(context, Hud.Module.FPS);
        cursor(context, fps[0] + 5, fps[1] + 5);
        drag(context, fps[0] + fps[2] + 1, fps[1] + fps[3] + 1, -20, 11, null);
        int[] high = box(context, Hud.Module.FPS);
        check("the right corner", high[0] == fps[0] && high[1] == fps[1] && high[2] == fps[2] - 20 && high[3] == fps[3] + 11);
        // Much too wide: it stops, however far the mouse goes, and says so.
        drag(context, high[0] + high[2] + 1, high[1] + high[3] + 1, 200, 0, "editor-limit");
        int[] wide = box(context, Hud.Module.FPS);
        check("the width stops: " + wide[2], wide[2] < high[2] + 150 && wide[3] == high[3]);
        key(context, GLFW.GLFW_KEY_Z, true);
        check("undo of the limit", java.util.Arrays.equals(high, box(context, Hud.Module.FPS)));
        // The corner at the top right: the bottom left one stays.
        now = box(context, Hud.Module.COORDS);
        drag(context, now[0] + now[2] + 1, now[1] - 1, 6, 9, null);
        int[] top = box(context, Hud.Module.COORDS);
        check("the top corner", top[0] == now[0] && top[1] == now[1] + 9 && top[2] == now[2] + 6 && top[3] == now[3] - 9);
        drag(context, high[0] + high[2] + 1, high[1] + high[3] + 1, -200, -200, null);
        int[] small = box(context, Hud.Module.FPS);
        check("never too small to read: " + small[2] + " x " + small[3], small[2] >= 8 && small[3] >= 8 && small[2] < fps[2]);
        context.getInput().releaseAlt();
        key(context, GLFW.GLFW_KEY_Z, true);
        check("undo of the shape", java.util.Arrays.equals(high, box(context, Hud.Module.FPS)));
        key(context, GLFW.GLFW_KEY_Z, true);
        key(context, GLFW.GLFW_KEY_Z, true); // the top corner of the coordinates was in between
        check("back to normal", java.util.Arrays.equals(fps, box(context, Hud.Module.FPS)) && scale(context, Hud.Module.FPS) == 100);

        // Another key for it: chosen in the panel, held in the middle of the drag, and it works at once.
        int[] pill = context.computeOnClient(mc -> ((HudEditScreen) mc.screen).keyAt());
        cursor(context, pill[0], pill[1]);
        context.getInput().pressMouse(0);
        context.waitTick();
        context.takeScreenshot("editor-key");
        key(context, GLFW.GLFW_KEY_C, false);
        check("the key is chosen", context.computeOnClient(mc -> Config.get().hudKeepKey) == GLFW.GLFW_KEY_C);
        now = box(context, Hud.Module.COORDS);
        cursor(context, now[0] + 5, now[1] + 5); // chosen first: the panel makes room for it
        context.getInput().pressMouse(0);
        context.waitTicks(10);
        cursor(context, now[0] - 1, now[1] + now[3] + 1);
        context.getInput().holdMouse(0);
        context.waitTick();
        cursor(context, now[0] - 31, now[1] + now[3] + 21);
        int[] any = box(context, Hud.Module.COORDS);
        context.getInput().holdKey(GLFW.GLFW_KEY_C);
        context.waitTicks(2);
        int[] kept = box(context, Hud.Module.COORDS);
        context.takeScreenshot("editor-kept");
        context.getInput().releaseMouse(0);
        context.waitTick();
        context.getInput().releaseKey(GLFW.GLFW_KEY_C);
        check("the shape is kept: " + kept[2] + " x " + kept[3], Math.abs(kept[2] / (double) kept[3] - now[2] / (double) now[3]) < 0.08 && kept[2] > now[2]);
        check("and not without it", !java.util.Arrays.equals(any, kept));
        check("it stays after letting go", java.util.Arrays.equals(kept, box(context, Hud.Module.COORDS)));
        context.runOnClient(mc -> Config.get().hudKeepKey = GLFW.GLFW_KEY_LEFT_SHIFT);
        key(context, GLFW.GLFW_KEY_Z, true);

        // Dropped a little beside the middle: exactly in the middle, and still there in another window.
        int[] cps = box(context, Hud.Module.CPS);
        int middle = (screen[0] - cps[2]) / 2;
        drag(context, cps[0] + 6, cps[1] + 6, middle + 3 - cps[0], 70, "editor-snap");
        check("snapped to the middle", box(context, Hud.Module.CPS)[0] == middle);
        check("stored as the middle", context.computeOnClient(mc -> Hud.stored(Hud.Module.CPS)[0]) == -1);
        context.getInput().holdAlt();
        cps = box(context, Hud.Module.CPS);
        drag(context, cps[0] + 6, cps[1] + 6, 3, 0, null);
        context.getInput().releaseAlt();
        check("Alt: no snapping", box(context, Hud.Module.CPS)[0] == middle + 3);

        // Arrow keys, then all of them in one go.
        key(context, GLFW.GLFW_KEY_RIGHT, false);
        check("one pixel", box(context, Hud.Module.CPS)[0] == middle + 4);
        key(context, GLFW.GLFW_KEY_A, true);
        context.waitTicks(2);
        context.takeScreenshot("editor-all");
        press(context, 0, 1); // align center
        int[] a = box(context, Hud.Module.FPS);
        int[] b = box(context, Hud.Module.INVENTORY);
        check("in one line", Math.abs((a[0] * 2 + a[2]) - (b[0] * 2 + b[2])) <= 1);
        press(context, 1, 0); // the block in the middle of the screen
        a = box(context, Hud.Module.INVENTORY);
        check("all in the middle: " + a[0], Math.abs(a[0] * 2 + a[2] - screen[0]) <= 2);
        context.takeScreenshot("editor-centered");
        for (int i = 0; i < 2; i++) {
            key(context, GLFW.GLFW_KEY_Z, true);
        }
        check("undo of both", box(context, Hud.Module.INVENTORY)[0] == 200);

        press(context, 1, 7); // reset
        check("reset", java.util.Arrays.equals(fps, box(context, Hud.Module.FPS)) && scale(context, Hud.Module.COORDS) == 100);

        shapes(context);

        // A bigger module in the game, and a click on the card in another size.
        context.runOnClient(mc -> {
            Hud.setScale(Hud.Module.FPS, 200);
            Hud.setScale(Hud.Module.COORDS, 150);
            Config.get().hudGrid = true;
        });
        context.waitTicks(2);
        for (String theme : new String[]{"liquid", "block_dark", "default"}) {
            context.runOnClient(mc -> Config.get().theme = theme);
            context.waitTicks(3);
            context.takeScreenshot("editor-" + theme);
        }
        context.setScreen(() -> null);
        context.waitTicks(8);
        context.takeScreenshot("hud-scaled");
        // The buttons of the media card are where they are drawn, in any size.
        context.runOnClient(mc -> Hud.setScale(Hud.Module.MEDIA, 170));
        context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
        context.waitTicks(2);
        int[] media = box(context, Hud.Module.MEDIA);
        for (int i = 0; i < 3; i++) {
            cursor(context, media[0] + media[2] / 2.0 + (i - 1) * 20 * 1.7, media[1] + 42 * 1.7);
            context.waitTick();
            int button = i;
            check("media button " + i, context.computeOnClient(mc -> overButton(button) && !overButton((button + 1) % 3)));
        }
        context.setScreen(() -> null);
        context.runOnClient(mc -> Hud.setScale(Hud.Module.MEDIA, 100));

        context.runOnClient(mc -> {
            Config c = Config.get();
            Config.save();
            Config.load();
            c = Config.get();
            check("saved", Hud.scale(Hud.Module.FPS) == 200 && Hud.scale(Hud.Module.COORDS) == 150);
            Config.resetFps();
            Config.resetModule("coords");
            check("reset of a module", c.hudScales.isEmpty());
            check("no shapes left", c.hudShapes.isEmpty());
            c.hudGrid = false;
            c.potionHudEnabled = on[0];
            c.armorHudEnabled = on[1];
            c.coordsEnabled = on[2];
            c.mediaEnabled = on[3];
            Config.resetPositions();
        });
        org.slf4j.LoggerFactory.getLogger("hud-test").info("EDITOR CHECKED, 0 problems");
    }

    /** Every module narrow and high, then long and low: in the editor and in the game. */
    private static void shapes(ClientGameTestContext context) {
        boolean[] was = new boolean[12];
        context.runOnClient(mc -> {
            Config c = Config.get();
            boolean[] on = {c.reachEnabled, c.scoreboardEnabled, c.totemEnabled, c.comboEnabled, c.keysEnabled, c.pingEnabled, c.directionEnabled,
                    c.speedEnabled, c.clockEnabled, c.sessionEnabled, c.armorHudEnabled, c.potionHudEnabled};
            System.arraycopy(on, 0, was, 0, on.length);
            c.reachEnabled = c.scoreboardEnabled = c.totemEnabled = c.comboEnabled = c.keysEnabled = c.pingEnabled = c.directionEnabled = true;
            c.speedEnabled = c.clockEnabled = c.sessionEnabled = c.armorHudEnabled = c.potionHudEnabled = true;
        });
        for (boolean high : new boolean[]{true, false}) {
            context.runOnClient(mc -> {
                int x = 4;
                int y = 4;
                int row = 0;
                for (Hud.Module m : Hud.Module.values()) {
                    if (!Hud.isEnabled(m)) {
                        continue;
                    }
                    int[] to = switch (m) {
                        case ARMOR -> high ? new int[]{62, 88} : new int[]{250, 30};
                        case INVENTORY -> high ? new int[]{50, 92} : new int[]{200, 26};
                        case MEDIA -> high ? new int[]{66, 94} : new int[]{210, 38};
                        case COORDS -> high ? new int[]{40, 80} : new int[]{180, 20};
                        case SCOREBOARD -> high ? new int[]{60, 90} : new int[]{120, 50};
                        case KEYSTROKES -> high ? new int[]{50, 90} : new int[]{120, 56};
                        case POTIONS -> high ? new int[]{40, 70} : new int[]{130, 26};
                        case DIRECTION -> high ? new int[]{64, 40} : new int[]{220, 28};
                        default -> high ? new int[]{32, 46} : new int[]{84, 18};
                    };
                    Hud.reshape(m, to[0], to[1], false);
                    int[] size = Hud.size(m);
                    boolean less = size[0] != to[0] || size[1] != to[1];
                    org.slf4j.LoggerFactory.getLogger("hud-test").info("{} {} x {} -> {} x {}{}", m, to[0], to[1], size[0], size[1], less ? " LIMIT" : "");
                    check(m + " is " + size[0] + " x " + size[1], size[0] <= to[0] && size[1] <= to[1]);
                    if (x + size[0] > mc.getWindow().getGuiScaledWidth() - 4) {
                        x = 4;
                        y += row + 4;
                        row = 0;
                    }
                    Hud.setPos(m, x, y);
                    x += size[0] + 5;
                    row = Math.max(row, size[1]);
                }
            });
            context.waitTicks(3);
            context.takeScreenshot(high ? "shapes-high-editor" : "shapes-long-editor");
            context.setScreen(() -> null);
            context.waitTicks(3);
            context.takeScreenshot(high ? "shapes-high" : "shapes-long");
            context.setScreen(HudEditScreen::new);
            context.waitTicks(2);
        }
        context.runOnClient(mc -> {
            Config.save();
            Config.load();
            Config c = Config.get();
            int[] armor = Hud.size(Hud.Module.ARMOR);
            check("the shape is saved", armor[1] == 30 && armor[0] > 150);
            Hud.setScale(Hud.Module.ARMOR, 80);
            check("and can be scaled", Math.abs(Hud.size(Hud.Module.ARMOR)[0] - armor[0] * 0.8) <= 1 && Hud.size(Hud.Module.ARMOR)[1] == 24);
            c.reachEnabled = was[0];
            c.scoreboardEnabled = was[1];
            c.totemEnabled = was[2];
            c.comboEnabled = was[3];
            c.keysEnabled = was[4];
            c.pingEnabled = was[5];
            c.directionEnabled = was[6];
            c.speedEnabled = was[7];
            c.clockEnabled = was[8];
            c.sessionEnabled = was[9];
            c.armorHudEnabled = was[10];
            c.potionHudEnabled = was[11];
            for (Hud.Module m : Hud.Module.values()) {
                Hud.storeShape(m, null);
            }
            Config.resetPositions();
        });
    }

    private static boolean overButton(int i) {
        try {
            var method = Class.forName("com.resurgence.client.hud.MediaControls").getDeclaredMethod("overButton", int.class, Config.class);
            method.setAccessible(true);
            return (boolean) method.invoke(null, i, Config.get());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void check(String what, boolean ok) {
        if (!ok) {
            throw new AssertionError("Edit HUD: " + what);
        }
    }

    private static int[] box(ClientGameTestContext context, Hud.Module m) {
        return context.computeOnClient(mc -> new int[]{Hud.getX(m), Hud.getY(m), Hud.size(m)[0], Hud.size(m)[1]});
    }

    private static int scale(ClientGameTestContext context, Hud.Module m) {
        return context.computeOnClient(mc -> Hud.scale(m));
    }

    private static void cursor(ClientGameTestContext context, double x, double y) {
        double s = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos(x * s, y * s);
        context.waitTick();
    }

    /** By a number of GUI pixels, with a stop on the way. */
    private static void drag(ClientGameTestContext context, int x, int y, int dx, int dy, String picture) {
        cursor(context, x, y);
        context.getInput().holdMouse(0);
        context.waitTick();
        cursor(context, x + dx / 2.0, y + dy / 2.0);
        cursor(context, x + dx, y + dy);
        if (picture != null) {
            context.takeScreenshot(picture);
        }
        context.getInput().releaseMouse(0);
        context.waitTick();
    }

    private static void key(ClientGameTestContext context, int key, boolean control) {
        if (control) {
            context.getInput().holdControl();
        }
        context.getInput().pressKey(key);
        if (control) {
            context.getInput().releaseControl();
        }
        context.waitTick();
    }

    /** Clicks a button of the panel. */
    private static void press(ClientGameTestContext context, int row, int number) {
        int[] at = context.computeOnClient(mc -> ((HudEditScreen) mc.screen).buttonAt(row, number));
        cursor(context, at[0], at[1]);
        context.getInput().pressMouse(0);
        context.waitTick();
    }

    private static int leftClicks() {
        try {
            var field = Hud.class.getDeclaredField("LEFT");
            field.setAccessible(true);
            return ((Collection<?>) field.get(null)).size();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** An unreadable file is set aside instead of being lost, and the game starts with the defaults. */
    private static void brokenConfigIsKept() {
        Path dir = FabricLoader.getInstance().getConfigDir();
        Path copy = dir.resolve("resurgence.json.broken");
        try {
            Files.writeString(dir.resolve("resurgence.json"), "{ \"theme\": ");
            Config.load();
            if (!Files.readString(copy).equals("{ \"theme\": ")) {
                throw new AssertionError("the broken config was not kept");
            }
            Config.load(); // the file is valid again
            Files.delete(copy);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
