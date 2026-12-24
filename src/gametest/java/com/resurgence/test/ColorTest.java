package com.resurgence.test;

import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.modules.Hitboxes;
import com.resurgence.client.ui.ColorScreen;
import com.resurgence.client.ui.CrosshairScreen;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** The color picker with a real mouse, from the menu and back. */
final class ColorTest {
    private ColorTest() {}

    static void run(ClientGameTestContext context) {
        String theme = context.computeOnClient(mc -> Config.get().theme);
        context.runOnClient(mc -> {
            Config c = Config.get();
            c.crosshairColor = 1;
            c.savedColors.clear();
            c.rainbowSeconds = 4;
        });
        page(context, "CROSSHAIR");
        context.takeScreenshot("color-menu");
        click(context, row(context, "General", "Color"), 0);
        check("the picker opens", context.computeOnClient(mc -> mc.screen instanceof ColorScreen));

        // The field, the numbers, and the text.
        click(context, at(context, s -> s.fieldAt(1, 1)), 0);
        int pure = color(context);
        check("full color " + Integer.toHexString(pure), pure < 0 && (pure & 255) != 255 | (pure >> 8 & 255) == 255);
        for (int i = 0; i < 3; i++) {
            int n = i;
            double to = new double[]{1, 0.5, 0}[i];
            click(context, at(context, s -> s.sliderAt(n, to)), 0);
        }
        int orange = color(context);
        check("red, green, blue: " + Colors.hex(orange), (orange >> 16 & 255) == 255 && Math.abs((orange >> 8 & 255) - 128) <= 3 && (orange & 255) <= 2);
        int[] green = at(context, s -> s.sliderAt(1, 0.5));
        cursor(context, green);
        context.getInput().scroll(1);
        context.waitTick();
        check("the wheel: one step", (color(context) >> 8 & 255) == (orange >> 8 & 255) + 1);
        int[] text = at(context, s -> s.sliderAt(0, 0));
        click(context, new int[]{text[0] + 10, text[1] - 17}, 0);
        context.getInput().holdControl();
        context.getInput().pressKey(GLFW.GLFW_KEY_A);
        context.getInput().releaseControl();
        context.runOnClient(mc -> ((net.minecraft.client.gui.components.EditBox) mc.screen.children().getFirst()).setValue(""));
        context.getInput().typeChars("#7c3aed");
        context.waitTick();
        check("typed: " + Colors.hex(color(context)), color(context) == 0xFF7C3AED);
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);

        // Kept, another one from the palette, and back to the kept one.
        click(context, at(context, s -> s.spotAt(200)), 0);
        click(context, at(context, s -> s.spotAt(14 + 14 + 3)), 0);
        check("palette", color(context) != 0xFF7C3AED);
        click(context, at(context, s -> s.spotAt(5)), 0);
        check("a ready-made one keeps its name", color(context) == 5);
        click(context, at(context, s -> s.spotAt(201)), 0);
        check("my color", color(context) == 0xFF7C3AED);
        for (String t : new String[]{"liquid", "block_dark", theme}) {
            context.runOnClient(mc -> Config.get().theme = t);
            context.waitTicks(3);
            context.takeScreenshot("color-" + t);
        }
        long before = System.nanoTime();
        context.waitTicks(20);
        LoggerFactory.getLogger("color-test").info("20 ticks with the picker open: {} ms, {} fps", (System.nanoTime() - before) / 1_000_000, context.computeOnClient(mc -> mc.getFps()));

        // Rainbow and its speed.
        click(context, at(context, s -> s.spotAt(300)), 0);
        check("rainbow", color(context) == Colors.RAINBOW);
        click(context, at(context, s -> s.sliderAt(3, 1)), 0);
        check("faster", context.computeOnClient(mc -> Config.get().rainbowSeconds) == 1);
        int first = context.computeOnClient(mc -> Colors.argb(Config.get().crosshairColor));
        context.waitTicks(5);
        check("it changes", first != context.computeOnClient(mc -> Colors.argb(Config.get().crosshairColor)));
        context.takeScreenshot("color-rainbow");

        // Cancel brings everything back, Default the first one, Done keeps it; each time to the same page.
        click(context, at(context, s -> s.spotAt(101)), 0);
        check("cancel", color(context) == 1 && context.computeOnClient(mc -> Config.get().rainbowSeconds) == 4);
        click(context, row(context, "General", "Color"), 0);
        click(context, at(context, s -> s.spotAt(100)), 0);
        check("default", color(context) == 0);
        click(context, at(context, s -> s.spotAt(201)), 0);
        click(context, at(context, s -> s.spotAt(102)), 0);
        check("done", color(context) == 0xFF7C3AED && context.computeOnClient(mc -> mc.screen instanceof MenuScreen));
        context.waitTicks(3);
        context.takeScreenshot("color-row");
        context.runOnClient(mc -> {
            Config.save();
            Config.load();
            check("saved", Config.get().crosshairColor == 0xFF7C3AED && Config.get().savedColors.equals(List.of(0xFF7C3AED)));
        });

        // Every other color setting has the picker too.
        for (String page : new String[]{"CROSSHAIR", "SHIELD_STATUS", "HITBOXES"}) {
            page(context, page);
            int[] kinds = context.computeOnClient(mc -> kinds(mc.screen));
            LoggerFactory.getLogger("color-test").info("{}: {} color pickers", page, kinds[0]);
            check(page + " has pickers", kinds[0] == (page.equals("HITBOXES") ? 9 : page.equals("CROSSHAIR") ? 3 : 4));
            check(page + " has no list of colors", kinds[1] == 0);
        }
        context.runOnClient(mc -> {
            var style = Hitboxes.edit(0);
            style.lineColor = 0xFF123456;
            Config.save();
            Config.load();
            check("a hitbox color is saved", Hitboxes.style(0).lineColor == 0xFF123456);
            Config.get().hitboxStyles[0].lineColor = 0;
        });

        // In the crosshair editor: the picker gives its color back.
        context.setScreen(() -> new CrosshairScreen(null));
        context.waitTicks(2);
        context.takeScreenshot("color-crosshair-editor");
        context.runOnClient(mc -> call(mc.screen, "moreColors"));
        context.waitTick();
        click(context, at(context, s -> s.spotAt(201)), 0);
        click(context, at(context, s -> s.spotAt(102)), 0);
        check("drawing color", context.computeOnClient(mc -> mc.screen instanceof CrosshairScreen && (int) call(mc.screen, "color") == 0xFF7C3AED));
        context.setScreen(() -> null);
        context.runOnClient(mc -> {
            Config c = Config.get();
            c.crosshairColor = 0;
            c.savedColors.clear();
            Config.save();
        });
        LoggerFactory.getLogger("color-test").info("COLORS CHECKED, 0 problems");
    }

    private static void check(String what, boolean ok) {
        if (!ok) {
            throw new AssertionError("Colors: " + what);
        }
    }

    private static int color(ClientGameTestContext context) {
        return context.computeOnClient(mc -> Config.get().crosshairColor);
    }

    private static int[] at(ClientGameTestContext context, Function<ColorScreen, int[]> spot) {
        return context.computeOnClient(mc -> spot.apply((ColorScreen) mc.screen));
    }

    private static void cursor(ClientGameTestContext context, int[] at) {
        double s = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos((at[0] + 0.5) * s, (at[1] + 0.5) * s);
        context.waitTick();
    }

    private static void click(ClientGameTestContext context, int[] at, int button) {
        cursor(context, at);
        context.getInput().pressMouse(button);
        context.waitTicks(2);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void page(ClientGameTestContext context, String name) {
        context.runOnClient(mc -> {
            try {
                var f = MenuScreen.class.getDeclaredField("lastPage");
                f.setAccessible(true);
                f.set(null, Enum.valueOf((Class) f.getType(), name));
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        Supplier<Screen> menu = MenuScreen::new;
        context.setScreen(menu);
        context.waitTicks(12);
    }

    static Object call(Object on, String name) {
        try {
            Method m = on.getClass().getDeclaredMethod(name);
            m.setAccessible(true);
            return m.invoke(on);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    static List<?> placed(Screen menu) {
        try {
            var f = MenuScreen.class.getDeclaredField("placed");
            f.setAccessible(true);
            return (List<?>) f.get(menu);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** The middle of the pill of a setting. */
    private static int[] row(ClientGameTestContext context, String section, String label) {
        for (int i = 0; i < 60 && !context.computeOnClient(mc -> visible(mc.screen, section, label)); i++) {
            cursor(context, context.computeOnClient(mc -> new int[]{mc.getWindow().getGuiScaledWidth() * 2 / 3, mc.getWindow().getGuiScaledHeight() / 2}));
            context.getInput().scroll(-1);
            context.waitTicks(2);
        }
        return context.computeOnClient(mc -> {
            for (Object p : placed(mc.screen)) {
                Object e = call(p, "e");
                if (call(e, "section").equals(section) && call(e, "label").equals(label)) {
                    return new int[]{(int) call(p, "x") + (int) call(p, "w") - 30, (int) call(p, "y") + (int) call(p, "h") / 2};
                }
            }
            throw new AssertionError("no setting " + label);
        });
    }

    /** Whole, in the part of the page that can be seen. */
    private static boolean visible(Screen menu, String section, String label) {
        try {
            int[] body = new int[2];
            for (int i = 0; i < 2; i++) {
                var f = MenuScreen.class.getDeclaredField(i == 0 ? "bodyY" : "bodyH");
                f.setAccessible(true);
                body[i] = f.getInt(menu);
            }
            for (Object p : placed(menu)) {
                Object e = call(p, "e");
                if (call(e, "section").equals(section) && call(e, "label").equals(label)) {
                    int y = (int) call(p, "y");
                    return y >= body[0] && y + (int) call(p, "h") <= body[0] + body[1];
                }
            }
            return false;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** How many color pickers, and how many lists with "Rainbow" or "Magenta" in them. */
    private static int[] kinds(Screen menu) {
        int[] n = new int[2];
        for (Object p : placed(menu)) {
            Object e = call(p, "e");
            n[0] += call(e, "kind").toString().equals("COLOR") ? 1 : 0;
            n[1] += call(e, "names") instanceof String[] names && List.of(names).contains("Magenta") ? 1 : 0;
        }
        return n;
    }
}
