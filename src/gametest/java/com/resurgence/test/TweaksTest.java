package com.resurgence.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.resurgence.client.Config;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.modules.MotionBlur;
import com.resurgence.client.modules.ReachDisplay;
import com.resurgence.client.modules.WindowBorder;
import com.resurgence.client.ui.HudEditScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;

/** Every small module, switched off and on in the same scene: the picture must change, in the right direction. */
final class TweaksTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private TweaksTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        TweaksTest t = new TweaksTest(context, world);
        t.all();
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void all() {
        config(c -> {
            c.fpsEnabled = c.cpsEnabled = c.crosshairEnabled = c.invHudEnabled = false;
            c.potionHudEnabled = c.armorHudEnabled = c.darkModeEnabled = false;
        });
        commands("effect clear @a", "clear @a", "gamemode survival @a", "time set noon", "weather clear",
                "effect give @a fire_resistance infinite 0 true", "effect give @a resistance infinite 4 true",
                "gamemode creative @a", "tp @a 1008.5 170 1003.5 0 0");
        context.waitTicks(60); // the chunks must be there before anything is built in them
        // a closed dark room with a busy wall
        commands("gamemode survival @a", "fill 1000 150 1000 1016 158 1016 yellow_glazed_terracotta hollow", "tp @a 1008.5 151 1003.5 0 0");
        context.waitTicks(40);

        // ---- light
        int[][] p = pair("fullbright", c -> c.fullbrightEnabled = true);
        expect("Fullbright", brightness(p[1]) > brightness(p[0]) + 40);
        commands("effect give @a night_vision infinite 0 true");
        context.waitTicks(5);
        p = pair("night-vision", c -> c.nightVisionEnabled = true);
        expect("No Night Vision", brightness(p[1]) < brightness(p[0]) - 40);

        // ---- first person (the light of night vision stays on, so there is something to see)
        commands("give @a diamond_block");
        context.waitTicks(20);
        changes("Item Scaling", c -> {
            c.itemScaleEnabled = true;
            c.setItemScale(Items.DIAMOND_BLOCK.getDescriptionId(), 30);
        });
        commands("clear @a", "item replace entity @a weapon.offhand with shield");
        context.waitTicks(20);
        changes("Low Shield", c -> c.lowShieldEnabled = true);
        world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst()
                .startAutoSpinAttack(60, 0f, new ItemStack(Items.TRIDENT)));
        context.waitTicks(5);
        changes("Riptide Shield Fix", c -> c.riptideShieldEnabled = true);
        context.waitTicks(60);
        boatMap();

        // ---- overlays
        commands("item replace entity @a armor.head with carved_pumpkin");
        context.waitTicks(5);
        changes("Pumpkin", c -> c.overlaysEnabled = true);
        commands("clear @a", "give @a spyglass");
        context.waitTicks(20);
        context.getInput().holdKey(o -> o.keyUse);
        context.waitTicks(20);
        changes("Spyglass", c -> {
            c.overlaysEnabled = true;
            c.overlaysSpyglass = false;
        });
        context.getInput().releaseKey(o -> o.keyUse);
        commands("clear @a");
        context.waitTicks(20);
        int[] empty = shot("overlay-none");
        int[] big = animation("totem-100", false, 100);
        int[] small = animation("totem-30", false, 30);
        expect("Totem size", changed(empty, small) > 0.0005 && changed(empty, small) < changed(empty, big) * 0.5);
        int[] ghost = animation("guardian-shown", true, 100);
        config(c -> {
            c.overlaysEnabled = true;
            c.overlaysElderGuardian = false;
        });
        int[] noGhost = animation("guardian-hidden", true, 100);
        config(c -> Config.resetModule("overlays"));
        expect("Elder guardian", changed(empty, ghost) > 0.02 && changed(empty, noGhost) < 0.005);
        world.getServer().runOnServer(srv -> srv.getPlayerList().getPlayers().getFirst().igniteForSeconds(20));
        context.waitTicks(5);
        // The flames move on their own, so both are compared with the room without fire.
        double[] fire = average("low-fire", c -> c.lowFireEnabled = true, p2 -> changed(empty, p2));
        expect("Low Fire: " + fire[1] + " covered instead of " + fire[0], fire[1] < fire[0] * 0.8);
        extinguish();

        // ---- fog
        commands("effect give @a blindness infinite 0 true");
        context.waitTicks(40);
        fog("Blindness", c -> c.fogBlindness = false);
        commands("effect clear @a blindness", "effect give @a darkness infinite 0 true");
        context.waitTicks(60);
        // The effect pulses, so one picture says nothing: without its fog the far wall is lighter on average.
        double[] dark = average("fog-darkness", c -> {
            c.fogEnabled = c.fogAtmospheric = c.fogWater = c.fogLava = c.fogPowderSnow = c.fogBlindness = true;
        }, TweaksTest::brightness);
        expect("Fog Darkness: brightness " + dark[1] + " instead of " + dark[0], dark[1] > dark[0] * 1.1);
        commands("effect clear @a darkness");
        context.waitTicks(30);
        extinguish(); // burning would melt the powder snow
        for (String fluid : List.of("powder_snow", "water")) {
            commands("fill 1006 151 1002 1010 154 1006 " + fluid);
            context.waitTicks(20);
            fog(fluid, c -> {
                if (fluid.equals("water")) c.fogWater = false;
                if (fluid.equals("powder_snow")) c.fogPowderSnow = false;
            });
            commands("fill 1006 151 1002 1010 154 1006 air");
        }
        extinguish(); // water left over would turn the lava into obsidian
        // Flames cover a different part of every picture, so this is an average too: without fog the lava is lighter.
        commands("fill 1006 151 1002 1010 154 1006 lava");
        context.waitTicks(20);
        double[] lava = average("fog-lava", c -> {
            c.fogEnabled = c.fogAtmospheric = c.fogWater = c.fogPowderSnow = c.fogBlindness = c.fogDarkness = true;
        }, TweaksTest::brightness);
        expect("Fog lava: brightness " + lava[1] + " instead of " + lava[0], lava[1] > lava[0] * 1.1);
        extinguish();

        motionBlur();
        reach();
        scoreboard();
        gamemodeSwitcher();
        if ("Windows 11".equals(System.getProperty("os.name"))) {
            config(c -> c.windowBorderEnabled = true);
            context.waitTicks(3);
            expect("Dark Window Border", (boolean) read(WindowBorder.class, null, "applied"));
            config(c -> c.windowBorderEnabled = false);
            context.waitTicks(3);
            expect("Window border back", !(boolean) read(WindowBorder.class, null, "applied"));
        }
        // Last: the thick fog of the Nether. A tunnel to look through.
        commands("execute in the_nether run tp @a 0.5 70 0.5 0 0");
        context.waitTicks(60);
        commands("execute in the_nether run fill -3 69 -3 3 75 60 air", "execute in the_nether run fill -3 69 -3 3 69 60 obsidian",
                "execute in the_nether run tp @a 0.5 70 0.5 0 0");
        context.waitTicks(80); // the colour of the fog fades in
        context.waitTicks(20);
        // Whoever arrives in lava burns for a while, and the flames look different in every picture.
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(net.minecraft.world.entity.Entity::clearFire));
        context.waitFor(mc -> !mc.player.isOnFire(), 100);
        fog("Atmospheric", c -> c.fogAtmospheric = false);
        LoggerFactory.getLogger("tweaks-test").info("TWEAKS CHECKED, {} problems", problems.size());
    }

    // ------------------------------------------------------------------ modules

    /** Puts the fire on the player out and leaves an empty room. */
    private void extinguish() {
        commands("setblock 1008 151 1003 water");
        context.waitTicks(10);
        commands("fill 1001 151 1001 1015 157 1015 air", "tp @a 1008.5 151 1003.5 0 0");
        context.waitTicks(20);
    }

    private void boatMap() {
        commands("clear @a", "give @a filled_map[map_id=0]", "summon oak_boat 1008.5 151 1006.5",
                "ride @p mount @e[type=oak_boat,limit=1]");
        for (boolean on : new boolean[] {false, true}) {
            config(c -> c.boatMapEnabled = on);
            context.getInput().holdKey(o -> o.keyUp);
            context.waitTicks(20);
            float height = context.computeOnClient(mc ->
                    (float) read(ItemInHandRenderer.class, mc.getEntityRenderDispatcher().getItemInHandRenderer(), "mainHandHeight"));
            shot("boat-map-" + on);
            context.getInput().releaseKey(o -> o.keyUp);
            expect("Boat Map " + on + ": " + height, on ? height > 0.9f : height < 0.1f);
        }
        config(c -> c.boatMapEnabled = false);
        commands("kill @e[type=oak_boat]", "tp @a 1008.5 151 1003.5 0 0", "clear @a");
        context.waitTicks(20);
    }

    /** Turning in front of the patterned wall: a blurred picture has weaker edges than a sharp one. */
    private void motionBlur() {
        double sharp = edges(turning("blur-off"));
        for (int view = 0; view < 2; view++) {
            int v = view;
            context.runOnClient(mc -> mc.options.setCameraType(v == 0 ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK));
            for (int i = 0; i < (v == 0 ? MotionBlur.ALGORITHMS.length : 1); i++) {
                int a = i;
                config(c -> {
                    c.motionBlurEnabled = true;
                    c.motionBlurAlgorithm = a;
                    c.motionBlurStrength = 200;
                });
                String name = MotionBlur.ALGORITHMS[a] + (v == 0 ? "" : " third person");
                double e = edges(turning("blur-" + name.replace(' ', '-')));
                LoggerFactory.getLogger("tweaks-test").info("MOTION BLUR {}: edges {} of {}", name, e, sharp);
                expect("Motion Blur " + name + ": " + e + " of " + sharp, e < sharp * 0.9);
            }
        }
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        // Standing still nothing is blurred.
        config(c -> c.motionBlurAlgorithm = 0);
        context.waitTicks(5);
        int[] still = shot("blur-still");
        config(c -> Config.resetModule("motionBlur"));
        context.waitTicks(3);
        expect("Motion Blur while still", changed(still, shot("blur-still-off")) < 0.01);
        expect("Motion Blur failed", !(boolean) read(MotionBlur.class, null, "failed"));
        expect("Motion Blur keeps memory", ((List<?>) read(MotionBlur.class, null, "history")).isEmpty()
                && read(MotionBlur.class, null, "trail") == null);
    }

    private int[] turning(String name) {
        context.runOnClient(mc -> mc.player.setYRot(-20f));
        for (int i = 0; i < 6; i++) {
            context.runOnClient(mc -> mc.player.turn(30, 0));
            context.waitTick();
        }
        context.runOnClient(mc -> mc.player.turn(30, 0));
        return shot(name);
    }

    private void reach() {
        config(c -> c.reachEnabled = true);
        commands("summon zombie 1008.5 151 1006 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
        context.runOnClient(mc -> {
            mc.player.setYRot(0);
            mc.player.setXRot(0);
        });
        context.waitTicks(10);
        shot("reach-before");
        double distance = context.computeOnClient(mc -> mc.level.getEntitiesOfClass(Zombie.class, mc.player.getBoundingBox().inflate(5))
                .getFirst().getBoundingBox().minZ - mc.player.getZ());
        context.getInput().pressKey(o -> o.keyAttack);
        context.waitTicks(2);
        shot("reach-after");
        // Looking straight ahead: from the eyes to the front of the zombie, which the hit pushes back a little.
        double shown = Double.parseDouble(ReachDisplay.text());
        expect("Reach Display: " + shown + " instead of " + distance, Math.abs(shown - distance) < 0.011);
        commands("kill @e[type=zombie]");
        context.waitTicks(60);
        config(c -> Config.resetModule("reach"));
    }

    private void scoreboard() {
        commands("scoreboard objectives add t dummy \"Test board\"", "scoreboard objectives setdisplay sidebar t",
                "scoreboard players set Alpha t 30", "scoreboard players set Beta t 20", "scoreboard players set Gamma t 10");
        context.waitTicks(30);
        shot("scoreboard-vanilla");
        changes("Scoreboard", c -> c.scoreboardEnabled = true);
        changes("Scoreboard hidden", c -> c.scoreboardEnabled = c.scoreboardHide = true);
        config(c -> {
            c.scoreboardEnabled = c.scoreboardNumbers = true;
            c.reachEnabled = true;
            c.scoreboardScale = 150;
        });
        context.runOnClient(mc -> {
            Hud.setPos(Hud.Module.SCOREBOARD, 40, 60);
            expect("Scoreboard moved", Hud.getX(Hud.Module.SCOREBOARD) == 40 && Hud.getY(Hud.Module.SCOREBOARD) == 60);
        });
        context.waitTicks(2);
        shot("scoreboard-moved");
        context.setScreen(HudEditScreen::new);
        context.waitTicks(3);
        shot("scoreboard-editor");
        context.setScreen(() -> null);
        config(c -> {
            Config.resetPositions();
            Config.resetModule("scoreboard");
            Config.resetModule("reach");
        });
        commands("scoreboard objectives remove t");
    }

    private void gamemodeSwitcher() {
        context.runOnClient(mc -> mc.player.setPermissions(PermissionSet.NO_PERMISSIONS));
        for (boolean on : new boolean[] {false, true}) {
            config(c -> c.gamemodeSwitcherEnabled = on);
            context.getInput().holdKey(InputConstants.KEY_F3);
            context.getInput().pressKey(InputConstants.KEY_F4);
            context.waitTick();
            boolean open = context.computeOnClient(mc -> mc.screen instanceof GameModeSwitcherScreen);
            context.getInput().releaseKey(InputConstants.KEY_F3);
            context.waitTicks(3);
            context.setScreen(() -> null);
            expect("Gamemode Switcher " + on, open == on);
        }
        config(c -> c.gamemodeSwitcherEnabled = false);
    }

    /** Ten ticks into the totem or elder guardian animation. */
    private int[] animation(String name, boolean guardian, int size) {
        if (!guardian) {
            config(c -> {
                c.overlaysEnabled = true;
                c.overlaysTotemSize = size;
            });
        }
        context.runOnClient(mc -> {
            if (guardian) {
                mc.level.addParticle(ParticleTypes.ELDER_GUARDIAN, mc.player.getX(), mc.player.getY(), mc.player.getZ(), 0, 0, 0);
            } else {
                mc.gameRenderer.displayItemActivation(new ItemStack(Items.TOTEM_OF_UNDYING));
            }
        });
        context.waitTicks(15);
        int[] s = shot(name);
        context.waitTicks(45);
        return s;
    }

    // ------------------------------------------------------------------ helpers

    private void fog(String name, Consumer<Config> hide) {
        changes("Fog " + name, c -> {
            c.fogEnabled = c.fogAtmospheric = c.fogWater = c.fogLava = true;
            c.fogPowderSnow = c.fogBlindness = c.fogDarkness = true;
            hide.accept(c);
        });
    }

    /** The picture differs more between off and on than between two pictures with the module off. */
    private void changes(String name, Consumer<Config> on) {
        int[][] p = pair(name.toLowerCase().replace(' ', '-'), on);
        double change = changed(p[0], p[1]);
        double noise = changed(p[0], p[2]);
        LoggerFactory.getLogger("tweaks-test").info("{}: {} changed, noise {}", name, change, noise);
        expect(name + ": " + change + " changed, noise " + noise, change > 0.003 && change > noise * 1.5);
    }

    /** Off, on, off again. Afterwards every module of BactroMod is off. */
    private int[][] pair(String name, Consumer<Config> on) {
        int[] off = shot(name + "-off");
        config(on);
        context.waitTicks(2);
        int[] with = shot(name + "-on");
        config(c -> {
            for (String m : List.of("fullbright", "nightVision", "fog", "lowFire", "lowShield", "itemScale", "overlays",
                    "riptideShield", "scoreboard")) {
                Config.resetModule(m);
            }
        });
        context.waitTicks(2);
        return new int[][] {off, with, shot(name + "-off2")};
    }

    /** Mean of a measure with the module off and on, over pictures taken in turns: for scenes that move on their own. */
    private double[] average(String name, Consumer<Config> on, ToDoubleFunction<int[]> measure) {
        double[] sum = new double[2];
        int rounds = 5;
        for (int i = 0; i < rounds; i++) {
            int[][] p = pair(name, on);
            sum[0] += (measure.applyAsDouble(p[0]) + measure.applyAsDouble(p[2])) / 2 / rounds;
            sum[1] += measure.applyAsDouble(p[1]) / rounds;
            context.waitTicks(3);
        }
        LoggerFactory.getLogger("tweaks-test").info("{}: average {} off, {} on", name, sum[0], sum[1]);
        return sum;
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
        }
    }

    private void config(Consumer<Config> change) {
        context.runOnClient(mc -> change.accept(Config.get()));
    }

    private void commands(String... commands) {
        for (String c : commands) {
            world.getServer().runCommand(c);
        }
    }

    private int[] shot(String name) {
        context.runOnClient(mc -> {
            mc.gui.getChat().clearMessages(true);
            mc.getToastManager().clear();
        });
        try (InputStream in = Files.newInputStream(context.takeScreenshot("tweak-" + name)); NativeImage img = NativeImage.read(in)) {
            width = img.getWidth();
            return img.getPixels();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private int width;

    private static int grey(int c) {
        return ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) / 3;
    }

    private static double brightness(int[] p) {
        long sum = 0;
        for (int c : p) {
            sum += grey(c);
        }
        return (double) sum / p.length;
    }

    private static double changed(int[] a, int[] b) {
        int n = 0;
        for (int i = 0; i < a.length; i++) {
            n += Math.abs(grey(a[i]) - grey(b[i])) > 6 ? 1 : 0;
        }
        return (double) n / a.length;
    }

    /** Mean difference between neighbouring blocks of 4x4 pixels in a row: single pixels carry the grain of the blur. */
    private double edges(int[] p) {
        int w = width / 4;
        int h = p.length / width / 4;
        int[] small = new int[w * h];
        for (int y = 0; y < h * 4; y++) {
            for (int x = 0; x < w * 4; x++) {
                small[y / 4 * w + x / 4] += grey(p[y * width + x]);
            }
        }
        long sum = 0;
        for (int i = 1; i < small.length; i++) {
            sum += i % w == 0 ? 0 : Math.abs(small[i] - small[i - 1]);
        }
        return sum / 16.0 / small.length;
    }

    private static Object read(Class<?> type, Object from, String field) {
        try {
            var f = type.getDeclaredField(field);
            f.setAccessible(true);
            return f.get(from);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
