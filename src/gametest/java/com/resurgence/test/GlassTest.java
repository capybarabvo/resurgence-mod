package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.ui.MenuScreen;
import com.resurgence.client.ui.Theme;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The glass themes: the menu, and the hotbar, containers, buttons and sliders of the game. */
final class GlassTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private GlassTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        GlassTest t = new GlassTest(context, world);
        try {
            t.test();
        } finally {
            context.runOnClient(mc -> {
                mc.setScreen(null);
                Config.resetModule("glass");
                Config.get().theme = "default";
                Config.save();
            });
        }
        LoggerFactory.getLogger("glass-test").info("GLASS CHECKED, {} problems", t.problems.size());
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void test() {
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("time set noon");
        world.getServer().runCommand("give @p golden_apple 12");
        world.getServer().runCommand("item replace entity @p weapon.offhand with shield");
        world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
        world.getServer().runCommand("execute at @p run fill ~-3 ~-1 ~3 ~3 ~3 ~3 bookshelf");
        context.runOnClient(mc -> {
            mc.setScreen(null);
            Config.get().darkModeEnabled = false;
        });
        context.waitTicks(20);
        int plain = 0;
        for (Theme t : Theme.ALL) {
            String name = "glass-" + t.id() + "-";
            context.runOnClient(mc -> Config.get().theme = t.id());
            context.waitTicks(5);
            BufferedImage hud = picture(name + "hud");
            int hotbar = hud.getRGB(hud.getWidth() / 2 + 60 * scale(), hud.getHeight() - 2 * scale());
            if (!t.glass()) {
                plain = hotbar;
            } else {
                expect(t.id() + ": hotbar", hotbar != plain);
            }
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(4);
            BufferedImage inventory = picture(name + "inventory");
            int plate = plate(inventory);
            expect(t.id() + ": the plate of the inventory is " + Integer.toHexString(plate), (plate == 0xC6C6C6) != t.glass());
            if (t.glass()) {
                context.runOnClient(mc -> Config.get().glassContainers = false);
                context.waitTicks(3);
                BufferedImage off = picture(name + "inventory-off");
                int again = plate(off);
                expect(t.id() + ": the switch for containers, " + Integer.toHexString(again), again == 0xC6C6C6);
                context.runOnClient(mc -> Config.get().glassContainers = true);
                context.setScreen(() -> new PauseScreen(true));
                context.waitTicks(4);
                picture(name + "pause");
                context.setScreen(() -> new SoundOptionsScreen(null, Minecraft.getInstance().options));
                context.waitTicks(4);
                picture(name + "sliders");
                context.setScreen(() -> null);
                world.getServer().runCommand("gamemode creative @a");
                context.waitTicks(10);
                context.setScreen(() -> {
                    Minecraft mc = Minecraft.getInstance();
                    return new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false);
                });
                context.waitTicks(4);
                picture(name + "creative");
                context.setScreen(() -> null);
                world.getServer().runCommand("gamemode survival @a");
                context.waitTicks(10);
            }
            for (String page : List.of("MODS", "ZOOM", "THEMES")) {
                menu(page);
                picture(name + page.toLowerCase(java.util.Locale.ROOT));
            }
            context.setScreen(() -> null);
        }
    }

    /** A place of the inventory with nothing on it. */
    private int plate(BufferedImage inventory) {
        return context.computeOnClient(mc -> inventory.getRGB(((mc.screen.width - 176) / 2 + 140) * mc.getWindow().getGuiScale(),
                ((mc.screen.height - 166) / 2 + 75) * mc.getWindow().getGuiScale())) & 0xFFFFFF;
    }

    private int scale() {
        return context.computeOnClient(mc -> mc.getWindow().getGuiScale());
    }

    private BufferedImage picture(String name) {
        try {
            return ImageIO.read(context.takeScreenshot(name).toFile());
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private void menu(String page) {
        context.runOnClient(mc -> {
            try {
                var f = MenuScreen.class.getDeclaredField("lastPage");
                f.setAccessible(true);
                for (Object o : f.getType().getEnumConstants()) {
                    if (o.toString().equals(page)) {
                        f.set(null, o);
                    }
                }
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        context.setScreen(MenuScreen::new);
        context.waitTicks(25);
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
            LoggerFactory.getLogger("glass-test").error("PROBLEM: {}", what);
        }
    }
}
