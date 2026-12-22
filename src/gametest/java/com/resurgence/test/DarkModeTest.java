package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.darkmode.DarkMode;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Runs a real client: checks that every dark texture is reachable and takes pictures of the screens. */
public class DarkModeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!FabricLoader.getInstance().isModLoaded("sodium")) {
            MixinEnvironment.getCurrentEnvironment().audit(); // applies every mixin now, so a wrong target fails here
        }

        // Textures and sprites first: they need no world, so they are verified even on a slow machine.
        context.runOnClient(DarkModeTest::check);
        context.getInput().resizeWindow(854, 480);
        LoggerFactory.getLogger("dark-mode-test").info("DARK MODE CHECKS PASSED: {} textures, {} sprites",
                DarkMode.textures().size(), DarkMode.sprites().size());

        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(40);
            context.runOnClient(mc -> mc.getToastManager().clear());

            for (boolean dark : new boolean[] {false, true}) {
                String mode = dark ? "dark" : "light";
                context.runOnClient(mc -> Config.get().darkModeEnabled = dark);
                context.waitTicks(2);
                context.takeScreenshot(mode + "-hud");

                world.getServer().runCommand("gamemode survival @a");
                world.getServer().runCommand("give @a minecraft:oak_log 16");
                context.waitTicks(5);
                context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
                context.waitTicks(5);
                context.takeScreenshot(mode + "-inventory");

                for (String block : List.of("chest", "furnace", "crafting_table")) {
                    openBlock(context, world, block);
                    context.takeScreenshot(mode + "-" + block);
                    context.runOnClient(mc -> mc.player.closeContainer());
                    context.waitTicks(3);
                }

                world.getServer().runCommand("gamemode creative @a");
                context.waitTicks(5);
                context.setScreen(() -> {
                    Minecraft mc = Minecraft.getInstance();
                    return new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false);
                });
                context.waitTicks(5);
                context.takeScreenshot(mode + "-creative");

                context.setScreen(MenuScreen::new);
                context.waitTicks(10);
                context.takeScreenshot(mode + "-resurgence-menu");

                if (FabricLoader.getInstance().isModLoaded("modmenu")) {
                    openModMenu(context);
                    context.takeScreenshot(mode + "-modmenu");
                }
                context.setScreen(() -> null);
                context.waitTicks(3);
            }
        }
    }

    private static void openBlock(ClientGameTestContext context, TestSingleplayerContext world, String block) {
        world.getServer().runCommand("execute at @a run setblock ~ ~ ~2 minecraft:" + block);
        context.runOnClient(mc -> mc.player.setYRot(0));
        context.runOnClient(mc -> mc.player.setXRot(35));
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(10);
    }

    private static void openModMenu(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            try {
                Class<?> api = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi");
                Object screen = api.getMethod("createModsScreen", net.minecraft.client.gui.screens.Screen.class)
                        .invoke(null, (Object) null);
                mc.setScreen((net.minecraft.client.gui.screens.Screen) screen);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        context.waitTicks(10);
    }

    private static void check(Minecraft mc) {
        List<String> problems = new ArrayList<>();
        Config.get().darkModeEnabled = true;

        // Every dark texture file is in the mod.
        for (Map.Entry<Identifier, Identifier> e : DarkMode.textures().entrySet()) {
            if (mc.getResourceManager().getResource(e.getValue()).isEmpty()) {
                problems.add("missing file " + e.getValue());
            }
            if (mc.getTextureManager().getTexture(e.getKey()) != mc.getTextureManager().getTexture(e.getValue())) {
                problems.add("not swapped " + e.getKey());
            }
        }
        // Every dark sprite of the vanilla GUI (and of JEI, when present) is stitched and answered.
        int vanilla = check(mc.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI), "minecraft", problems);
        if (vanilla == 0) {
            problems.add("no sprite was swapped");
        }
        if (FabricLoader.getInstance().isModLoaded("jei")) {
            TextureAtlas jei = jeiAtlas();
            if (check(jei, "jei", problems) == 0) {
                problems.add("no JEI sprite was swapped");
            }
        }
        if (DarkMode.textColor(0xFF404040) != 0xFFAAAAAA || DarkMode.textColor(0x80FFFFFF) != 0x80FFFFFF) {
            problems.add("wrong label colours");
        }

        // Toggling is only a setting: no reload starts, and light textures come back.
        Config.get().darkModeEnabled = false;
        Identifier inventory = Identifier.withDefaultNamespace("textures/gui/container/inventory.png");
        if (mc.getTextureManager().getTexture(inventory)
                == mc.getTextureManager().getTexture(DarkMode.textures().get(inventory))) {
            problems.add("still dark after turning off");
        }
        if (mc.getOverlay() != null) {
            problems.add("a loading screen appeared");
        }
        if (!problems.isEmpty()) {
            throw new AssertionError(String.join("\n", problems));
        }
    }

    /** JEI stitches an atlas of its own; ask JEI for it (by reflection: the test does not compile against JEI). */
    private static TextureAtlas jeiAtlas() {
        try {
            Object textures = Class.forName("mezz.jei.common.Internal").getMethod("getTextures").invoke(null);
            // The atlas is held by a field of Textures, directly or through JEI's atlas manager.
            for (java.lang.reflect.Field field : textures.getClass().getDeclaredFields()) {
                field.setAccessible(true);
                Object value = field.get(textures);
                if (value instanceof TextureAtlas atlas) {
                    return atlas;
                }
                if (value != null && value.getClass().getName().startsWith("mezz.jei")) {
                    for (java.lang.reflect.Method method : value.getClass().getMethods()) {
                        if (method.getReturnType() == TextureAtlas.class && method.getParameterCount() == 0) {
                            return (TextureAtlas) method.invoke(value);
                        }
                    }
                }
            }
            throw new AssertionError("JEI's atlas was not found in " + java.util.Arrays.toString(
                    textures.getClass().getDeclaredFields()));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static int check(TextureAtlas atlas, String namespace, List<String> problems) {
        int swapped = 0;
        for (Map.Entry<Identifier, Identifier> e : DarkMode.sprites().entrySet()) {
            if (!e.getKey().getNamespace().equals(namespace)) {
                continue;
            }
            if (atlas.getSprite(e.getKey()).contents().name().equals(e.getValue())) {
                swapped++;
            } else {
                problems.add("sprite not swapped " + e.getKey());
            }
        }
        return swapped;
    }
}
