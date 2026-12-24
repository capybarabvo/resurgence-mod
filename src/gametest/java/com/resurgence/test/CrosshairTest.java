package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.hud.AttackReach;
import com.resurgence.client.hud.CrosshairArt;
import com.resurgence.client.hud.CrosshairMarks;
import com.resurgence.client.hud.CrosshairShape;
import com.resurgence.client.modules.TournamentMode;
import com.resurgence.client.ui.CrosshairScreen;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The attack indicator with real distances, and the editor with a real mouse. */
final class CrosshairTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private CrosshairTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        context.runOnClient(TestClipboard::use);
        CrosshairTest t = new CrosshairTest(context, world);
        t.test();
        LoggerFactory.getLogger("crosshair-test").info("CROSSHAIR CHECKED, {} problems", t.problems.size());
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void test() {
        try {
            context.runOnClient(mc -> {
                mc.setScreen(null);
                mc.options.hideGui = false;
            });
            for (String s : new String[] {"gamemode survival @a", "difficulty peaceful", "difficulty easy", "gamerule spawn_mobs false", "weather clear", "time set noon", "effect clear @a", "clear @a",
                    "kill @e[type=!player]", "execute in minecraft:overworld run tp @a 0.0 -60 0.0 0 0"}) {
                command(s);
            }
            context.waitFor(mc -> mc.level != null && mc.level.dimension() == Level.OVERWORLD && mc.screen == null, 1200);
            reach();
            looks();
            editor();
        } finally {
            command("attribute @p minecraft:entity_interaction_range base reset");
            command("kill @e[type=!player]");
            command("clear @a");
            command("gamemode creative @a");
            set(c -> {
                Config.resetCrosshair();
                c.crosshairPresets.clear();
                c.crosshairDrawing = new Config().crosshairDrawing;
                c.theme = "default";
            });
            context.runOnClient(mc -> mc.setScreen(null));
        }
    }

    // ------------------------------------------------------------------ in reach or not

    private void reach() {
        expect("not creative, which reaches farther", context.computeOnClient(mc -> !mc.player.isCreative() && mc.player.entityInteractionRange() == 3.0));
        husk(3.2); // its side is 0.3 closer
        in("hand, 2.9 blocks", true);
        husk(3.6);
        in("hand, 3.3 blocks", false);
        command("attribute @p minecraft:entity_interaction_range base set 5");
        in("longer arms, 3.3 blocks", true);
        command("attribute @p minecraft:entity_interaction_range base set 2");
        husk(2.8);
        in("shorter arms, 2.5 blocks", false);
        command("attribute @p minecraft:entity_interaction_range base reset");
        in("arms as before, 2.5 blocks", true);

        command("item replace entity @a weapon.mainhand with minecraft:iron_spear");
        husk(3.6);
        in("spear, 3.3 blocks", true);
        husk(1.4);
        in("spear, 1.1 blocks: too close", false);
        command("item replace entity @a weapon.mainhand with minecraft:iron_sword");
        in("sword, 1.1 blocks", true);

        // not everything counts for everybody
        expect("not a player", context.computeOnClient(mc -> AttackReach.target(mc, 2) == null && AttackReach.target(mc, 1) != null));
        gone();
        command("summon minecraft:end_crystal 0.0 -60 2.5 {ShowBottom:0b}");
        context.waitTicks(4);
        expect("a crystal can be hit, but is not alive", context.computeOnClient(mc -> AttackReach.target(mc, 0) != null && AttackReach.target(mc, 1) == null));
        gone();
        in("nothing there", false);
    }

    /** Without the second in which a dying one still stands in the way. */
    private void gone() {
        command("execute as @e[type=!player] at @s run tp @s ~ -300 ~");
        command("kill @e[type=!player]");
        context.waitTicks(3);
    }

    /** Away from the eyes in a straight line, at the height of the eyes. */
    private void husk(double z) {
        gone();
        command("summon minecraft:husk 0.0 -60 " + z + " {NoAI:1b,Silent:1b}");
        context.waitTicks(3);
    }

    private void in(String what, boolean yes) {
        context.waitTicks(4);
        expect(what + (yes ? " is in reach" : " is out of reach"), context.computeOnClient(mc -> AttackReach.target(mc, 0) != null) == yes);
    }

    // ------------------------------------------------------------------ what is drawn

    private void looks() {
        command("clear @a");
        husk(6);
        set(c -> {
            c.crosshairEnabled = true; // the tests before switch the HUDs off
            c.crosshairStyle = CrosshairShape.DRAWING;
            c.crosshairDrawing = CrosshairArt.READY_MADE[3].code();
            c.crosshairEntityColor = 5; // magenta: nothing else has it
            c.crosshairDynamicColor = false;
        });
        expect("no mark without a target", magenta("crosshair-far") == 0);
        husk(2.5);
        for (int kind = 1; kind < CrosshairMarks.KINDS.length; kind++) {
            int k = kind;
            set(c -> c.crosshairReachMark = k);
            int n = magenta("crosshair-" + CrosshairMarks.KINDS[k].toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
            expect("mark " + CrosshairMarks.KINDS[k] + ": " + n, n > 10);
        }
        set(c -> {
            c.crosshairReachMark = 0;
            c.crosshairDynamicColor = true;
        });
        expect("the drawing changes its color", magenta("crosshair-color") > 20);
        set(c -> {
            c.crosshairReachMark = 1;
            TournamentMode.set(true);
        });
        expect("not in a tournament", magenta("crosshair-tournament") == 0
                && context.computeOnClient(mc -> TournamentMode.report()).contains("Crosshair in reach: paused"));
        set(c -> {
            c.crosshairReachMark = 0;
            TournamentMode.set(false);
        });
        command("item replace entity @a weapon.mainhand with minecraft:iron_axe"); // slow: a second and more
        set(c -> c.crosshairReachCharged = true);
        context.waitTicks(40);
        expect("charged", magenta("crosshair-charged") > 20);
        context.runOnClient(mc -> mc.player.resetAttackStrengthTicker());
        context.waitTicks(2);
        expect("not charged", magenta("crosshair-not-charged") == 0);
        set(c -> c.crosshairReachCharged = false);
        command("clear @a");
    }

    private int magenta(String name) {
        context.waitTicks(2);
        BufferedImage img = shot(name);
        int n = 0;
        int cx = img.getWidth() / 2, cy = img.getHeight() / 2;
        for (int y = cy - 60; y < cy + 60; y++) {
            for (int x = cx - 60; x < cx + 60; x++) {
                int p = img.getRGB(x, y);
                n += Math.abs((p >> 16 & 255) - 0xE8) < 12 && Math.abs((p >> 8 & 255) - 0x79) < 12 && Math.abs((p & 255) - 0xF9) < 12 ? 1 : 0;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ the editor

    private void editor() {
        set(c -> {
            c.crosshairStyle = 0;
            c.crosshairDrawing = CrosshairArt.encode(new int[CrosshairArt.PIXELS]);
        });
        context.setScreen(() -> new CrosshairScreen(null));
        context.waitTicks(3);
        expect("empty", painted() == 0);
        // a line from the pixel 4, 6 to 20, 6
        mouse(4, 6);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTick();
        mouse(20, 6);
        context.waitTick();
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTick();
        expect("a line of 17: " + painted(), painted() == 17);
        context.getInput().pressKey(GLFW.GLFW_KEY_H);
        context.getInput().pressKey(GLFW.GLFW_KEY_V);
        mouse(15, 12);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTick();
        expect("mirrored to four: " + painted(), painted() == 21);
        mouse(15, 12);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTick();
        expect("the right button erases: " + painted(), painted() == 17);
                control(GLFW.GLFW_KEY_Z);
        context.waitTick();
        expect("undo: " + painted(), painted() == 21);
        control(GLFW.GLFW_KEY_Z);
        control(GLFW.GLFW_KEY_Z);
        context.waitTick();
        expect("undo all: " + painted(), painted() == 0);
        control(GLFW.GLFW_KEY_Y);
        context.waitTick();
        expect("redo: " + painted(), painted() == 17);
        control(GLFW.GLFW_KEY_C);
        context.waitTick();
        String code = context.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
        expect("the code is copied", CrosshairArt.decode(code) != null);
        context.runOnClient(mc -> mc.keyboardHandler.setClipboard(CrosshairArt.READY_MADE[7].code()));
        control(GLFW.GLFW_KEY_V);
        context.waitTick();
        expect("the code is pasted", java.util.Arrays.equals(art(), CrosshairArt.decode(CrosshairArt.READY_MADE[7].code())));
        context.runOnClient(mc -> mc.keyboardHandler.setClipboard("what a nice day"));
        control(GLFW.GLFW_KEY_V);
        context.waitTick();
        expect("other text changes nothing", painted() > 20);

        click("sideX", "presetsY", 13, 13); // the plus
        context.waitTicks(2);
        context.takeScreenshot("crosshair-save");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        context.waitTicks(2);
        expect("saved", context.computeOnClient(mc -> Config.get().crosshairPresets.size() == 1 && mc.screen instanceof CrosshairScreen));
        for (String theme : new String[] {"default", "liquid", "liquid_dark", "block_dark", "block_light"}) {
            set(c -> c.theme = theme);
            mouse(18, 9);
            context.waitTicks(3);
            context.takeScreenshot("crosshair-editor-" + theme);
        }
        int[] size = context.computeOnClient(mc -> new int[] {mc.getWindow().getScreenWidth(), mc.getWindow().getScreenHeight()});
        context.getInput().resizeWindow(854, 480);
        context.waitTicks(4);
        context.takeScreenshot("crosshair-editor-small");
        expect("resizing keeps the drawing", painted() > 20);
        context.getInput().resizeWindow(size[0], size[1]);
        context.waitTicks(3);

        click("sideX", "buttonsY", 3 * 49 + 20, 8); // use it
        context.waitTicks(3);
        expect("in use", context.computeOnClient(mc -> mc.screen == null && Config.get().crosshairStyle == CrosshairShape.DRAWING
                && Config.get().crosshairDrawing.equals(CrosshairArt.encode(CrosshairArt.decode(CrosshairArt.READY_MADE[7].code())))));
        expect("kept in the file", context.computeOnClient(mc -> {
            Config.save();
            Config.load();
            return Config.get().crosshairPresets.size() == 1 && CrosshairArt.decode(Config.get().crosshairPresets.getFirst().code()) != null;
        }));
        set(c -> c.theme = "default");
        context.runOnClient(mc -> {
            ModesTest.lastPage("CROSSHAIR");
            Config.get().menuAnimation = false;
            mc.setScreen(new MenuScreen());
        });
        context.waitTicks(6);
        context.takeScreenshot("crosshair-page");
    }

    /** The keys of the test framework do not say that Ctrl is held, those of a keyboard do. */
    private void control(int key) {
        context.runOnClient(mc -> mc.screen.keyPressed(new net.minecraft.client.input.KeyEvent(key, 0, GLFW.GLFW_MOD_CONTROL)));
    }

    private void mouse(int px, int py) {
        double[] at = context.computeOnClient(mc -> {
            double s = mc.getWindow().getGuiScale();
            int cell = number(mc.screen, "cell");
            return new double[] {number(mc.screen, "boardX") * s + (px + 0.5) * cell, number(mc.screen, "boardY") * s + (py + 0.5) * cell};
        });
        context.getInput().setCursorPos(at[0], at[1]);
    }

    private void click(String x, String y, int dx, int dy) {
        double[] at = context.computeOnClient(mc -> new double[] {(number(mc.screen, x) + dx) * (double) mc.getWindow().getGuiScale(),
                (number(mc.screen, y) + dy) * (double) mc.getWindow().getGuiScale()});
        context.getInput().setCursorPos(at[0], at[1]);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    private static int number(Object o, String name) {
        try {
            Field f = CrosshairScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.getInt(o);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private int[] art() {
        return context.computeOnClient(mc -> {
            try {
                Field f = CrosshairScreen.class.getDeclaredField("canvas");
                f.setAccessible(true);
                return ((com.resurgence.client.hud.CrosshairCanvas) f.get(mc.screen)).art();
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private int painted() {
        return (int) java.util.Arrays.stream(art()).filter(c -> c != 0).count();
    }

    // ------------------------------------------------------------------ helpers

    private void command(String s) {
        world.getServer().runCommand(s);
        context.waitTicks(1);
    }

    private void set(Consumer<Config> change) {
        context.runOnClient(mc -> change.accept(Config.get()));
        context.waitTicks(1);
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
            LoggerFactory.getLogger("crosshair-test").warn("PROBLEM {}", what);
        }
    }

    private BufferedImage shot(String name) {
        try (var in = Files.newInputStream(context.takeScreenshot(name))) {
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
