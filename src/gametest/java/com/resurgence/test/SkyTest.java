package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.sky.PackSkies;
import com.resurgence.client.sky.Sky;
import com.resurgence.client.sky.SkyPreset;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Visuals tab: every ready-made sky is drawn, a sky out of a resource pack too, and the rules for when and where hold. */
final class SkyTest {
    private static final String PACK = "pack:file/Sky Test.zip";

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private SkyTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        SkyTest t = new SkyTest(context, world);
        t.test();
        LoggerFactory.getLogger("sky-test").info("SKIES CHECKED, {} problems", t.problems.size());
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void test() {
        Path zip = context.computeOnClient(mc -> mc.getResourcePackDirectory().resolve("Sky Test.zip"));
        try {
            writePack(zip);
            context.runOnClient(mc -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
                mc.getResourcePackRepository().reload();
                PackSkies.forgetFound();
            });
            command("gamemode creative @a");
            command("weather clear");
            command("time set noon");
            command("gamerule advance_time false");
            command("effect clear @a");
            command("execute in minecraft:overworld run tp @a 0 -60 0 180 -28"); // another test may end in the Nether
            context.waitFor(mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && mc.screen == null, 1200);
            context.waitTicks(20);
            int[] normal = look("sky-normal");
            expect("nothing chosen, nothing drawn", !context.computeOnClient(mc -> Sky.active()));

            List<int[]> seen = new ArrayList<>(List.of(normal));
            for (SkyPreset p : SkyPreset.values()) {
                set(c -> c.skyChoice = p.id());
                int[] now = look("sky-" + p.id());
                for (int[] other : seen) {
                    expect(p + " looks like another sky", difference(now, other) > 3);
                }
                seen.add(now);
            }

            set(c -> {
                c.skyChoice = SkyPreset.NEBULA.id();
                c.skyWhen = 1; // at night
            });
            soon("night sky by day", false);
            command("time set midnight");
            soon("night sky at night", true);
            set(c -> {
                c.skyWhen = 0;
                c.skyHue = 120;
                c.skyShooting = true;
                c.skyMoon = false;
            });
            look("sky-nebula-green");

            set(c -> c.skyChoice = PACK);
            context.waitFor(mc -> Sky.active() && !Sky.covers(), 200); // the ready-made one covers, until it is gone
            int[] pack = look("sky-pack");
            expect("the pack is turned to green: " + pack[0] + " " + pack[1] + " " + pack[2],
                    pack[1] > 200 && pack[0] < 60 && pack[2] < 60); // red, 120 degrees further
            set(c -> c.skyHue = 0);
            command("time set noon");
            context.waitTicks(10);
            pack = look("sky-pack-day");
            expect("at noon the second layer adds blue: " + pack[0] + " " + pack[1] + " " + pack[2],
                    pack[0] > 200 && pack[1] < 60 && pack[2] > 100);
            expect("in the list", found().stream().anyMatch(f -> f.choice().equals(PACK) && f.picture() != null));
            menu("sky-menu");

            set(c -> {
                c.skyChoice = SkyPreset.AURORA.id();
                c.skyNether = true;
            });
            command("execute in minecraft:the_end run tp @a 100 60 0 60 -25");
            context.waitFor(mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.END && mc.screen == null, 1200);
            context.waitTicks(20);
            soon("in the End", true);
            look("sky-end");
            expect("the aurora is on screen in the End", green > 60);
            set(c -> c.skyEnd = false);
            soon("not in the End", false);
            command("execute in minecraft:the_nether run tp @a 0 100 0 90 -20");
            context.waitFor(mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.NETHER && mc.screen == null, 1200);
            context.waitTicks(20);
            soon("in the Nether", true);
            look("sky-nether");
            expect("the aurora is on screen in the Nether", green > 60);
            command("execute in minecraft:overworld run tp @a 0 -60 0");
            context.waitFor(mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && mc.screen == null, 1200);
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            context.runOnClient(mc -> {
                mc.options.hideGui = false;
                Config.resetModule("sky");
            });
            soon("back to normal", false);
            try {
                Files.deleteIfExists(zip);
            } catch (IOException e) {
                LoggerFactory.getLogger("sky-test").warn("The test pack stays", e);
            }
        }
    }

    /** Decided once per frame, and a slow computer runs several ticks in one. */
    private void soon(String what, boolean active) {
        for (int i = 0; i < 100; i++) {
            if (context.computeOnClient(mc -> Sky.active()) == active) {
                return;
            }
            context.waitTick();
        }
        expect(what, false);
    }

    private List<PackSkies.Found> found() {
        context.waitFor(mc -> PackSkies.found() != null, 600);
        return context.computeOnClient(mc -> PackSkies.found());
    }

    private void set(java.util.function.Consumer<Config> change) {
        context.runOnClient(mc -> change.accept(Config.get()));
    }

    private void command(String c) {
        world.getServer().runCommand(c);
    }

    /** How much greener than red the greenest point of the last picture was: only the aurora is that green. */
    private int green;

    /** Takes a picture and gives the average color of a part of the sky, and of a few smaller ones after it. */
    private int[] look(String name) {
        context.waitTicks(4);
        try {
            BufferedImage img = ImageIO.read(context.takeScreenshot(name).toFile());
            int[] out = new int[15];
            green = 0;
            for (int y = 0; y < img.getHeight() * 2 / 3; y += 2) {
                for (int x = 0; x < img.getWidth(); x += 2) {
                    int c = img.getRGB(x, y);
                    green = Math.max(green, (c >> 8 & 255) - (c >> 16 & 255));
                }
            }
            for (int part = 0; part < 5; part++) {
                int w = img.getWidth() / 5;
                int h = img.getHeight() / 3;
                long[] sum = new long[3];
                for (int y = 4; y < h; y++) {
                    for (int x = part * w; x < part * w + w; x++) {
                        int c = img.getRGB(x, y);
                        sum[0] += c >> 16 & 255;
                        sum[1] += c >> 8 & 255;
                        sum[2] += c & 255;
                    }
                }
                for (int i = 0; i < 3; i++) {
                    out[part * 3 + i] = (int) (sum[i] / ((long) w * (h - 4)));
                }
            }
            return out;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static int difference(int[] a, int[] b) {
        int most = 0;
        for (int i = 0; i < a.length; i++) {
            most = Math.max(most, Math.abs(a[i] - b[i]));
        }
        return most;
    }

    private void menu(String name) {
        context.runOnClient(mc -> {
            try {
                var f = MenuScreen.class.getDeclaredField("lastPage");
                f.setAccessible(true);
                for (Object o : f.getType().getEnumConstants()) {
                    if (o.toString().equals("VISUALS")) {
                        f.set(null, o);
                    }
                }
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        context.setScreen(MenuScreen::new);
        context.waitTicks(40);
        context.takeScreenshot(name);
        context.setScreen(() -> null);
    }

    /** A red sky that is always there, and a blue layer that is added by day. */
    private static void writePack(Path zip) throws IOException {
        Files.createDirectories(zip.getParent());
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            put(out, "pack.mcmeta", "{\"pack\":{\"pack_format\":1,\"description\":\"test\"}}".getBytes(StandardCharsets.UTF_8));
            String dir = "assets/minecraft/optifine/sky/world0/";
            put(out, dir + "sky1.properties", "source=./red.png\nblend=replace\nrotate=false\n".getBytes(StandardCharsets.UTF_8));
            put(out, dir + "red.png", png(0xFFF00000));
            put(out, dir + "sky2.properties", ("startFadeIn=5:00\nendFadeIn=6:00\nendFadeOut=19:00\nspeed=1.5\n"
                    + "axis=0.0 -0.5 1.0\nweather=clear rain thunder\n").getBytes(StandardCharsets.UTF_8));
            put(out, dir + "sky2.png", png(0xFF0000C0));
            put(out, "assets/minecraft/optifine/sky/world0/sky3.properties", "source=./missing.png\n".getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void put(ZipOutputStream out, String name, byte[] data) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(data);
    }

    private static byte[] png(int argb) throws IOException {
        BufferedImage img = new BufferedImage(96, 64, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 96 * 64; i++) {
            img.setRGB(i % 96, i / 96, argb);
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(img, "png", png);
        return png.toByteArray();
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
            LoggerFactory.getLogger("sky-test").error("PROBLEM: {}", what);
        }
    }
}
