package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.Profiles;
import com.resurgence.client.modules.TournamentMode;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;

/** Sliders, choices, categories and profiles with a real mouse. */
final class MenuTest {
    private MenuTest() {}

    private static final Logger LOG = LoggerFactory.getLogger("menu-test");
    private static int problems;

    static void run(ClientGameTestContext context) {
        problems = 0;
        String theme = context.computeOnClient(mc -> Config.get().theme);
        context.runOnClient(mc -> {
            Config.get().menuAnimation = false;
            mc.setScreen(new MenuScreen());
        });
        numbers(context);
        choices(context);
        categories(context);
        profiles(context);
        darkMode(context);
        for (String t : List.of("default", "liquid", "liquid_dark", "block_dark")) {
            context.runOnClient(mc -> Config.get().theme = t);
            for (String p : List.of("MODS", "PROFILES", "ZOOM", "SIDE_SHIELD")) {
                open(context, p);
                context.takeScreenshot("menu2-" + t + "-" + p.toLowerCase());
            }
        }
        for (int[] size : new int[][] {{854, 480}, {1920, 1080}}) { // the smallest one and a large one
            context.getInput().resizeWindow(size[0], size[1]);
            context.waitTicks(5);
            for (String p : List.of("MODS", "PROFILES", "ZOOM")) {
                open(context, p);
                context.takeScreenshot("menu2-" + size[0] + "-" + p.toLowerCase());
            }
        }
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(5);
        long before = System.nanoTime();
        open(context, "MODS");
        context.waitTicks(20);
        LOG.info("20 ticks with the grid open: {} ms, {} fps", (System.nanoTime() - before) / 1_000_000, context.computeOnClient(mc -> mc.getFps()));
        context.runOnClient(mc -> {
            Config.get().theme = theme;
            mc.setScreen(null);
        });
        LOG.info("MENU CHECKED, {} problems", problems);
        if (problems > 0) {
            throw new AssertionError(problems + " problems in the menu, see menu-test in the log");
        }
    }

    private static void numbers(ClientGameTestContext context) {
        open(context, "SIDE_SHIELD");
        context.runOnClient(mc -> Config.get().sideShieldTime = 100);
        String[] line = context.computeOnClient(mc -> ((MenuScreen) mc.screen).slider());
        check("there is a slider", line != null);
        if (line == null) {
            return;
        }
        int[] from = slider(context, line, 0.2);
        int[] to = slider(context, line, 1);
        cursor(context, from);
        context.getInput().holdMouse(0);
        context.waitTick();
        cursor(context, new int[] {to[0] + 200, to[1] + 60}); // past the end, and not on the line any more
        context.takeScreenshot("menu2-slide");
        context.getInput().releaseMouse(0);
        context.waitTick();
        check("the end of the slider", config(context, c -> c.sideShieldTime == 500));
        click(context, slider(context, line, 0));
        check("the beginning", config(context, c -> c.sideShieldTime == 40));
        context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
        context.waitTick();
        check("a step with the key", config(context, c -> c.sideShieldTime > 40 && c.sideShieldTime <= 100));
        context.getInput().holdShift();
        context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
        context.getInput().releaseShift();
        context.waitTick();
        check("one less with Shift", config(context, c -> c.sideShieldTime % 5 == 4));
        click(context, slider(context, line, -1));
        context.getInput().typeChars("2x37");
        context.waitTick();
        context.takeScreenshot("menu2-typing");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        context.waitTick();
        check("typed", config(context, c -> c.sideShieldTime == 237));
        click(context, slider(context, line, -1));
        context.getInput().typeChars("99999");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        context.waitTick();
        check("too much is the most", config(context, c -> c.sideShieldTime == 500));
        click(context, slider(context, line, -1));
        context.getInput().typeChars("77");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTick();
        check("Escape leaves it, and the menu open", config(context, c -> c.sideShieldTime == 500) && context.computeOnClient(mc -> mc.screen instanceof MenuScreen));
    }

    private static void choices(ClientGameTestContext context) {
        open(context, "CLOCK");
        context.runOnClient(mc -> Config.get().clockSource = 0);
        click(context, spot(context, "option", "Time", 1));
        context.takeScreenshot("menu2-choice");
        if (config(context, c -> c.clockSource == 0) && spot(context, "line", "", 1) != null) {
            click(context, spot(context, "line", "", 1));
        }
        check("the second choice", config(context, c -> c.clockSource == 1));

        open(context, "MOTION_BLUR");
        int was = context.computeOnClient(mc -> Config.get().motionBlurAlgorithm);
        click(context, spot(context, "option", "Algorithm", 0));
        check("a list opens", spot(context, "line", "", 0) != null);
        context.takeScreenshot("menu2-list");
        int other = context.computeOnClient(mc -> Config.get().motionBlurAlgorithm) == 1 ? 2 : 1;
        if (spot(context, "line", "", 0) != null) {
            click(context, spot(context, "line", "", other));
        }
        check("chosen from the list", config(context, c -> c.motionBlurAlgorithm == other) && spot(context, "line", "", 0) == null);
        click(context, spot(context, "option", "Algorithm", 0));
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTick();
        check("Escape closes only the list", spot(context, "line", "", 0) == null && context.computeOnClient(mc -> mc.screen instanceof MenuScreen));
        context.runOnClient(mc -> Config.get().motionBlurAlgorithm = was);
    }

    private static void categories(ClientGameTestContext context) {
        open(context, "MODS");
        click(context, spot(context, "chip", "", 0));
        check("all of them", spot(context, "mod", "FPS", 0) != null && spot(context, "mod", "Low Fire", 0) != null && spot(context, "mod", "Flashback", 0) != null);
        click(context, spot(context, "chip", "", 3));
        context.takeScreenshot("menu2-view");
        check("only one category", spot(context, "mod", "FPS", 0) == null && spot(context, "mod", "Low Fire", 0) != null
                && spot(context, "mod", "Low Shield", 0) != null && spot(context, "mod", "Side Shield", 0) != null);
        boolean fire = context.computeOnClient(mc -> Config.get().lowFireEnabled);
        click(context, spot(context, "mod", "Low Fire", 0));
        check("a card still switches", config(context, c -> c.lowFireEnabled != fire));
        click(context, spot(context, "mod", "Low Fire", 0));
        click(context, spot(context, "mod", "Low Fire", 1));
        check("and its gear opens the page", "LOW_FIRE".equals(context.computeOnClient(mc -> ((MenuScreen) mc.screen).open(null))));
        open(context, "MODS");
        click(context, spot(context, "chip", "", 0));
    }

    /** The switch in the sidebar, in the smallest window too. */
    private static void darkMode(ClientGameTestContext context) {
        for (int[] size : new int[][] {{854, 480}, {1280, 720}}) {
            context.getInput().resizeWindow(size[0], size[1]);
            context.waitTicks(5);
            open(context, "THEMES");
            click(context, spot(context, "dark", "", 0));
            check("Dark Mode is on", config(context, c -> c.darkModeEnabled));
            context.takeScreenshot("menu2-dark-mode-" + size[0]);
            click(context, spot(context, "dark", "", 0));
            check("Dark Mode is off", config(context, c -> !c.darkModeEnabled));
        }
    }

    private static void profiles(ClientGameTestContext context) {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("resurgence").resolve("profiles.json");
        context.runOnClient(mc -> {
            try {
                Files.deleteIfExists(file);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            Profiles.forget();
            check("there are none to begin with", Profiles.names().isEmpty() && Profiles.active().isEmpty());
            Config c = Config.get();
            c.fpsEnabled = true;
            c.lowFireEnabled = false;
            c.zoomInitial = 4;
        });
        click(context, spot(context, "pill", "", 0));
        check("the page opens", "PROFILES".equals(context.computeOnClient(mc -> ((MenuScreen) mc.screen).open(null))));
        create(context, "pvp");
        create(context, "Survival e");
        context.runOnClient(mc -> {
            Config c = Config.get();
            c.fpsEnabled = false;
            c.lowFireEnabled = true;
            c.zoomInitial = 7;
            Config.save();
        });
        create(context, "PVP"); // there is one with this name
        context.takeScreenshot("menu2-profile-name");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(2);
        check("two profiles: " + names(context), names(context).equals(List.of("pvp", "Survival e")));
        click(context, spot(context, "profile", "pvp", 0));
        check("back to the first", config(context, c -> c.fpsEnabled && !c.lowFireEnabled && c.zoomInitial == 4));
        context.takeScreenshot("menu2-profiles");
        String theme = context.computeOnClient(mc -> Config.get().theme);
        context.runOnClient(mc -> Profiles.next());
        context.waitTicks(2);
        check("the second kept its changes", config(context, c -> !c.fpsEnabled && c.lowFireEnabled && c.zoomInitial == 7 && c.theme.equals(theme)));

        // What a tournament pauses is not switched off in the profile.
        context.runOnClient(mc -> {
            TournamentMode.set(true);
            check("paused", !Config.get().lowFireEnabled);
            Profiles.use("pvp");
            Profiles.use("Survival e");
            check("still paused", !Config.get().lowFireEnabled);
            TournamentMode.set(false);
            check("and back afterwards", Config.get().lowFireEnabled);
            Profiles.use("pvp");
            check("not in the other one", !Config.get().lowFireEnabled);
            Profiles.forget();
            check("they are in the file", Profiles.names().size() == 2 && Profiles.active().equals("pvp"));
        });
        context.waitTicks(2);
        click(context, spot(context, "profile", "pvp", 1));
        for (int i = 0; i < 3; i++) {
            context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
        }
        context.getInput().typeChars("Arena");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        context.waitTicks(2);
        check("renamed: " + names(context), names(context).equals(List.of("Arena", "Survival e")) && context.computeOnClient(mc -> Profiles.active()).equals("Arena"));
        click(context, spot(context, "profile", "Arena", 2));
        check("one click does not remove it", names(context).size() == 2);
        click(context, spot(context, "profile", "Arena", 2));
        context.waitTicks(2);
        check("removed, the settings stay", names(context).equals(List.of("Survival e")) && config(context, c -> c.fpsEnabled && c.zoomInitial == 4));
        context.runOnClient(mc -> Config.get().lowFireEnabled = false);
    }

    private static void create(ClientGameTestContext context, String name) {
        click(context, spot(context, "profile", "", 0));
        context.getInput().typeChars(name);
        context.waitTick();
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        context.waitTicks(2);
    }

    private static List<String> names(ClientGameTestContext context) {
        return context.computeOnClient(mc -> Profiles.names());
    }

    private static boolean config(ClientGameTestContext context, Predicate<Config> p) {
        return context.computeOnClient(mc -> p.test(Config.get()));
    }

    private static int[] slider(ClientGameTestContext context, String[] line, double part) {
        return context.computeOnClient(mc -> ((MenuScreen) mc.screen).optionAt(line[0], line[1], part));
    }

    private static int[] spot(ClientGameTestContext context, String kind, String name, int part) {
        int[] at = context.computeOnClient(mc -> ((MenuScreen) mc.screen).spot(kind, name, part));
        context.waitTicks(2);
        return at;
    }

    private static void open(ClientGameTestContext context, String page) {
        context.runOnClient(mc -> ((MenuScreen) mc.screen).open(page));
        context.waitTicks(3);
    }

    private static void cursor(ClientGameTestContext context, int[] at) {
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos((at[0] + 0.5) * scale, (at[1] + 0.5) * scale);
        context.waitTick();
    }

    private static void click(ClientGameTestContext context, int[] at) {
        if (at == null) {
            check("something to click on: " + StackWalker.getInstance().walk(s -> s.skip(1).findFirst().orElseThrow().toString()), false);
            return;
        }
        cursor(context, at);
        context.getInput().pressMouse(0);
        context.waitTicks(2);
    }

    private static void check(String what, boolean good) {
        if (!good) {
            problems++;
            LOG.warn("PROBLEM {}", what);
        }
    }
}
