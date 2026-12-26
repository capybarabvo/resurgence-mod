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
import net.minecraft.client.resources.metadata.gui.GuiMetadataSection;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Runs a real client: checks that every dark texture is reachable and takes pictures of the screens. */
public class DarkModeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        LostSignal.watch();
        if (!FabricLoader.getInstance().isModLoaded("sodium")) {
            MixinEnvironment.getCurrentEnvironment().audit(); // applies every mixin now, so a wrong target fails here
        }

        // Textures and sprites first: they need no world, so they are verified even on a slow machine.
        context.runOnClient(DarkModeTest::check);
        context.getInput().resizeWindow(854, 480);
        LoggerFactory.getLogger("dark-mode-test").info("DARK MODE CHECKS PASSED: {} textures, {} sprites",
                DarkMode.textures().size(), DarkMode.sprites().size());

        try (TestSingleplayerContext world = newWorld(context)) {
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
            HudTest.run(context, world);
            ColorTest.run(context);
            ReplayTest.run(context);
            InfoTest.run(context, world);
            HitboxTest.run(context, world);
            ShieldTest.run(context, world);
            TweaksTest.run(context, world);
            StyleTest.run(context, world);
            GlassTest.run(context, world);
            SkyTest.run(context, world);
            WearTest.run(context, world);
            CapesTest.run(context, world);
            MenuTest.run(context);
            LooksTest.run(context, world);
            HostTest.run(context, world);
            CrosshairTest.run(context, world);
            ModesTest.inWorld(context, world);
        }
        ModesTest.outside(context);
    }

    /**
     * A new world, loaded behind a small window. The server steps together with the client, and a server that is late
     * loads no chunks at all: without a graphics card (GitHub) a big window takes longer than a tick, and the world
     * never comes.
     */
    static TestSingleplayerContext newWorld(ClientGameTestContext context) {
        int[] size = context.computeOnClient(mc -> new int[] {mc.getWindow().getScreenWidth(), mc.getWindow().getScreenHeight()});
        context.getInput().resizeWindow(320, 240);
        TestSingleplayerContext world = context.worldBuilder().create();
        context.getInput().resizeWindow(size[0], size[1]);
        return world;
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
        // Every dark sprite is stitched into the GUI atlas and answered in place of the normal one.
        TextureAtlas gui = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI);
        boolean jei = FabricLoader.getInstance().isModLoaded("jei");
        int jeiSprites = 0;
        for (Map.Entry<Identifier, Identifier> e : DarkMode.sprites().entrySet()) {
            if (!gui.getSprite(e.getKey()).contents().name().equals(e.getValue())) {
                problems.add("sprite not swapped " + e.getKey());
            }
            if (jei && e.getKey().getNamespace().equals("jei")) {
                // The installed JEI must really have a sprite of this name, or the dark one is never asked for.
                Config.get().darkModeEnabled = false;
                if (gui.getSprite(e.getKey()).contents().name().equals(e.getKey())) {
                    jeiSprites++;
                    // Same stretching rules as JEI's own, or panels and buttons would be distorted.
                    Object expected = gui.getSprite(e.getKey()).contents().getAdditionalMetadata(GuiMetadataSection.TYPE);
                    Config.get().darkModeEnabled = true;
                    Object actual = gui.getSprite(e.getKey()).contents().getAdditionalMetadata(GuiMetadataSection.TYPE);
                    if (!expected.equals(actual)) {
                        problems.add("scaling differs for " + e.getKey() + ": " + expected + " / " + actual);
                    }
                } else {
                    LoggerFactory.getLogger("dark-mode-test").info("DARK MODE: this JEI has no sprite {}", e.getKey());
                }
                Config.get().darkModeEnabled = true;
            }
        }
        if (jei) {
            LoggerFactory.getLogger("dark-mode-test").info("DARK MODE: {} JEI sprites in use", jeiSprites);
            if (jeiSprites == 0) {
                problems.add("JEI uses none of the dark sprites");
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
        // The setting is written to the config file and read back, as after a restart.
        for (boolean value : new boolean[] {true, false}) {
            Config.get().darkModeEnabled = value;
            Config.save();
            Config.get().darkModeEnabled = !value;
            Config.load();
            if (Config.get().darkModeEnabled != value) {
                problems.add("setting not persisted: " + value);
            }
        }

        // For the other installed mods: how many of the pack's textures they still ship under those names.
        Map<String, int[]> used = new TreeMap<>();
        for (Identifier normal : DarkMode.textures().keySet()) {
            String mod = normal.getNamespace();
            if (!mod.equals("minecraft") && !mod.equals("jei") && FabricLoader.getInstance().isModLoaded(mod)) {
                int[] count = used.computeIfAbsent(mod, k -> new int[2]);
                count[0] += mc.getResourceManager().getResource(normal).isPresent() ? 1 : 0;
                count[1]++;
            }
        }
        used.forEach((mod, count) -> LoggerFactory.getLogger("dark-mode-test")
                .info("DARK MODE: {} still has {} of the {} textures covered", mod, count[0], count[1]));

        if (!problems.isEmpty()) {
            throw new AssertionError(String.join("\n", problems));
        }
    }
}
