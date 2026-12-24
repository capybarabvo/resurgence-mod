package com.resurgence.test;

import com.mojang.blaze3d.platform.NativeImage;
import com.resurgence.client.Config;
import com.resurgence.client.hud.CrosshairShape;
import com.resurgence.client.modules.HitboxStyle;
import com.resurgence.client.modules.Hitboxes;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/** Custom Hitboxes, one option at a time, by counting the pixels in the color that was chosen. */
final class HitboxTest {
    // see Colors
    private static final int WHITE = 0;
    private static final int RED = 2;
    private static final int CYAN = 3;
    private static final int YELLOW = 4;
    private static final int MAGENTA = 5;
    private static final int RAINBOW = 9;

    private static final int PLAYERS = 1;
    private static final int HOSTILE = 2;

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private HitboxTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        HitboxTest t = new HitboxTest(context, world);
        t.all();
        LoggerFactory.getLogger("hitbox-test").info("HITBOXES CHECKED, {} problems", t.problems.size());
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void all() {
        context.runOnClient(mc -> {
            Config c = Config.get();
            c.fpsEnabled = c.cpsEnabled = c.crosshairEnabled = c.invHudEnabled = c.potionHudEnabled = c.armorHudEnabled = false;
        });
        commands("effect clear @a", "clear @a", "gamemode creative @a", "time set noon", "tp @a 1008.5 170 1003.5 0 0");
        context.waitTicks(60); // the chunks must be there before anything is built in them
        // A dark grey room: no pixel of it has one of the colors.
        commands("fill 1000 150 1000 1016 158 1020 gray_concrete hollow", "tp @a 1008.5 151 1003.5 0 0",
                "effect give @a night_vision infinite 0 true",
                "summon husk 1008.5 151 1010 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[150f,0f],Health:500f,"
                        + "attributes:[{id:\"max_health\",base:500},{id:\"knockback_resistance\",base:1}]}",
                "summon pig 1011.5 151 1010 {NoAI:1b,Silent:1b}");
        context.waitTicks(40);

        // ---- lines, and who gets them
        style(MAGENTA, s -> {});
        context.runOnClient(mc -> Config.get().hitboxEnabled = false);
        expect("off", count("off", MAGENTA) == 0);
        int both = lines("lines", MAGENTA, s -> {});
        expect("lines: " + both, both > 300);
        int thick = lines("thick", MAGENTA, s -> s.lineWidth = 80);
        expect("thick lines: " + thick + " after " + both, thick > both * 1.5);
        style(MAGENTA, s -> {});
        context.runOnClient(mc -> Config.get().hitboxStyles[HOSTILE].show = false);
        int pig = count("only-the-pig", MAGENTA);
        expect("one kind hidden: " + pig + " of " + both, pig > 50 && pig < both * 0.7);
        style(MAGENTA, s -> {});
        context.runOnClient(mc -> Hitboxes.edit(HOSTILE).lineColor = CYAN);
        expect("own style", count("own-style", CYAN) > 100 && count("own-style-2", MAGENTA) == pig);

        // ---- gradient, fill, extras
        lines("gradient", MAGENTA, s -> {
            s.lineGradient = s.fill = s.fillGradient = true;
            s.fillColor = MAGENTA;
            s.lineGradientColor = s.fillGradientColor = CYAN;
        });
        expect("gradient", count("gradient-2", MAGENTA) > 30 && count("gradient-3", CYAN) > 30);
        style(MAGENTA, s -> {
            s.lines = false;
            s.fill = true;
            s.fillColor = MAGENTA;
            s.fillOpacity = 100;
        });
        int fill = count("fill", MAGENTA);
        expect("fill: " + fill, fill > both * 4);
        style(MAGENTA, s -> {
            s.lines = false;
            s.look = s.eyes = true;
            s.lookColor = CYAN;
            s.eyesColor = YELLOW;
        });
        int look = count("look-and-eyes", CYAN);
        int eyes = count("look-and-eyes-2", YELLOW);
        expect("look " + look + ", eyes " + eyes, look > 20 && eyes > 40);
        style(RAINBOW, s -> {});
        int first = count("rainbow", RED);
        boolean moved = false;
        for (int i = 0; i < 8 && !moved; i++) {
            context.runOnClient(mc -> sleep(500)); // it follows the clock, not the ticks
            moved = count("rainbow-" + i, RED) != first || lastHash != hash;
        }
        expect("rainbow", moved);

        // ---- highlights
        lines("not-targeted", MAGENTA, s -> s.targeted = s.inRange = s.hurt = true);
        expect("nothing to highlight", count("idle", YELLOW) == 0 && count("idle-2", RED) == 0);
        commands("tp @a 1008.5 151 1007.5 0 0");
        context.waitTicks(10);
        expect("targeted", count("targeted", YELLOW) > 100);
        context.runOnClient(mc -> mc.player.setYRot(-12));
        context.waitTicks(5);
        style(MAGENTA, s -> s.targeted = false);
        context.runOnClient(mc -> {
            Config.get().hitboxStyles[0].inRange = true;
            Config.get().hitboxStyles[0].hurt = true;
        });
        expect("in range", count("in-range", 1) > 100);
        commands("damage @e[type=husk,limit=1] 1 generic");
        context.waitTicks(2);
        expect("hurt", count("hurt", RED) > 100);
        context.waitTicks(20);

        // ---- vanish: the husk is 2.5 blocks away, the pig a little more
        style(MAGENTA, s -> s.vanish = true);
        expect("vanished", count("vanish", MAGENTA) == 0);
        commands("tp @a 1008.5 151 1003.5 0 0");
        context.waitTicks(10);
        expect("back when far", count("vanish-far", MAGENTA) > 100);

        // ---- F3+B: only on request, and never the vanilla boxes as well
        style(MAGENTA, s -> {});
        context.runOnClient(mc -> Config.get().hitboxShow = 1);
        expect("F3+B off", count("f3b-off", MAGENTA) == 0);
        context.runOnClient(mc -> mc.debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, DebugScreenEntryStatus.ALWAYS_ON));
        expect("F3+B on", count("f3b-on", MAGENTA) > 300 && count("f3b-on-2", WHITE) == 0);
        context.runOnClient(mc -> Config.get().hitboxEnabled = false);
        expect("vanilla hitboxes back", count("f3b-vanilla", WHITE) > 100 && count("f3b-vanilla-2", MAGENTA) == 0);
        context.runOnClient(mc -> mc.debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, DebugScreenEntryStatus.NEVER));

        // ---- yourself, and your team
        commands("kill @e[type=husk]", "kill @e[type=pig]");
        context.waitTicks(30);
        commands("kill @e[type=!player]"); // what they dropped has a hitbox too
        style(MAGENTA, s -> {});
        expect("nobody in first person", count("self-first", MAGENTA) == 0);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        expect("yourself", count("self", MAGENTA) > 100);
        commands("team add hb", "team modify hb color yellow", "team join hb @a");
        context.waitTicks(5);
        context.runOnClient(mc -> Config.get().hitboxTeams = true);
        expect("team color", count("team", MAGENTA) == 0 && countRgb("team-2", 0xFFFF55) > 100);
        commands("team remove hb");
        context.waitTicks(5);
        context.runOnClient(mc -> Config.get().hitboxGliding = true);
        expect("not gliding", count("not-gliding", MAGENTA) == 0);
        context.runOnClient(mc -> {
            Config.get().hitboxGliding = false;
            Config.get().hitboxSelf = false;
        });
        expect("not yourself", count("not-self", MAGENTA) == 0);
        context.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            Config.resetModule("hitbox");
        });
        expect("reset", !context.computeOnClient(mc -> Config.get().hitboxEnabled || Config.get().hitboxStyles[PLAYERS].own));
    }

    // ------------------------------------------------------------------ helpers

    private int lines(String name, int color, Consumer<HitboxStyle> change) {
        style(color, change);
        return count(name, color);
    }

    /** Module on, default style in one color plus a change. */
    private void style(int color, Consumer<HitboxStyle> change) {
        context.runOnClient(mc -> {
            Config.resetModule("hitbox");
            Config.get().hitboxEnabled = true;
            HitboxStyle s = Config.get().hitboxStyles[0];
            s.lineColor = color;
            change.accept(s);
        });
    }

    private int count(String name, int color) {
        return countRgb(name, CrosshairShape.COLORS[color]);
    }

    private int hash;
    private int lastHash;

    /** Pixels of this color in the upper part of the picture (hearts and hotbar are below, the hand is on the right). */
    private int countRgb(String name, int rgb) {
        context.waitTick();
        context.runOnClient(mc -> {
            mc.gui.getChat().clearMessages(true);
            mc.getToastManager().clear();
        });
        int n = 0;
        try (NativeImage img = picture()) {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");
            Files.createDirectories(dir);
            img.writeToFile(dir.resolve("hitbox-" + name + ".png"));
            int w = img.getWidth();
            int[] p = img.getPixels();
            lastHash = hash;
            hash = java.util.Arrays.hashCode(p);
            for (int i = 0; i < p.length * 4 / 5; i++) {
                int x = i % w;
                int y = i / w;
                boolean crosshair = Math.abs(x - w / 2) < 12 && Math.abs(y - img.getHeight() / 2) < 12;
                n += !crosshair && near(p[i], rgb) ? 1 : 0;
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        LoggerFactory.getLogger("hitbox-test").info("{}: {}", name, n);
        return n;
    }

    /**
     * takeScreenshot of the test API renders outside the place where Minecraft collects gizmos, so it shows no hitboxes
     * at all, not even those of F3+B. This renders a frame the way the game loop does.
     */
    private NativeImage picture() {
        AtomicReference<NativeImage> done = new AtomicReference<>();
        context.runOnClient(mc -> {
            try (var gizmos = mc.levelRenderer.collectPerFrameGizmos()) {
                mc.gameRenderer.render(DeltaTracker.ONE, true);
            }
            Screenshot.takeScreenshot(mc.getMainRenderTarget(), done::set);
        });
        context.waitFor(mc -> done.get() != null);
        return done.get();
    }

    private static boolean near(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) < 12 && Math.abs((a >> 8 & 255) - (b >> 8 & 255)) < 12
                && Math.abs((a & 255) - (b & 255)) < 12;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
        }
    }

    private void commands(String... commands) {
        for (String c : commands) {
            world.getServer().runCommand(c);
        }
    }
}
