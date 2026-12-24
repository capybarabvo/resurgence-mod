package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.cosmetics.CapeServices;
import com.resurgence.client.cosmetics.Capes;
import com.sun.net.httpserver.HttpServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.level.Level;
import org.jcodec.api.SequenceEncoder;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Picture;
import org.slf4j.LoggerFactory;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/** Capes, by what they look like from behind: pictures, movement, services and files. */
final class CapesTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private CapesTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        CapesTest t = new CapesTest(context, world);
        t.all();
        LoggerFactory.getLogger("capes-test").info("CAPES CHECKED, {} problems", t.problems.size());
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void all() {
        HttpServer server = null;
        Path file = null;
        try {
            context.runOnClient(mc -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                Config.resetModule("cape");
                Config.resetModule("cosmetic");
            });
            for (String s : new String[] {"gamemode creative @a", "weather clear", "time set noon", "gamerule advance_time false", "clear @a", "effect clear @a",
                    "kill @e[type=!player]", "execute in minecraft:overworld run tp @a 0 -60 0 0 0"}) {
                world.getServer().runCommand(s);
            }
            context.waitFor(mc -> mc.level != null && mc.level.dimension() == Level.OVERWORLD && mc.screen == null, 1200);
            context.waitTicks(10);

            Path dir = Files.createTempDirectory("capes");
            settle();
            BufferedImage bare = shot("cape-none");
            pictures(dir, bare);
            movement(dir);
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            services(server);
            file = files();
            menu(dir);
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            if (server != null) {
                server.stop(0);
            }
            try {
                if (file != null) {
                    Files.deleteIfExists(file);
                }
            } catch (IOException e) {
                throw new AssertionError(e);
            }
            context.runOnClient(mc -> {
                Config.resetModule("cape");
                Capes.again();
                Config.get().theme = "default";
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                mc.setScreen(null);
            });
        }
    }

    private void pictures(Path dir, BufferedImage bare) throws IOException {
        Path png = dir.resolve("picture.png");
        ImageIO.write(plain(200, 320, 0xFF00FF00), "png", png.toFile());
        Path jpg = dir.resolve("picture.jpeg");
        ImageIO.write(plain(BufferedImage.TYPE_INT_RGB, 200, 320, 0xFFFF0000), "jpeg", jpg.toFile());
        Path gif = dir.resolve("two.gif");
        gif(gif, 0xFFFF0000, 0xFF00FF00);
        Path mp4 = dir.resolve("video.mp4");
        video(mp4);

        expect("without a cape nothing is green", count(bare, CapesTest::green) < 20);
        expect("PNG: " + status(), count(picture("png", png, c -> {}), CapesTest::green) > 4000);
        expect("JPEG: " + status(), count(picture("jpeg", jpg, c -> {}), CapesTest::red) > 4000);
        expect("GIF: " + status(), both("gif", gif));
        expect("MP4: " + status(), both("mp4", mp4));
        expect("only colors", count(picture("plain", null, c -> c.capeColor = 0xFF00FF00), CapesTest::green) > 4000);
        for (int i = 1; i < Capes.PATTERNS.length; i++) {
            int n = i;
            BufferedImage b = picture("pattern-" + i, null, c -> {
                c.capePattern = n;
                c.capeColor = 0xFF00FF00;
                c.capeColor2 = 0xFFFF0000;
            });
            expect("pattern " + Capes.PATTERNS[i], count(b, CapesTest::green) > 500 && count(b, CapesTest::red) > 500);
        }
        BufferedImage whole = picture("whole", png, c -> {
            c.capeFit = 1;
            c.capeColor = 0xFFFF0000;
        });
        Path wide = dir.resolve("wide.png");
        ImageIO.write(plain(400, 100, 0xFF00FF00), "png", wide.toFile());
        BufferedImage band = picture("band", wide, c -> {
            c.capeFit = 1;
            c.capeColor = 0xFFFF0000;
        });
        expect("the whole picture, the color around it", count(whole, CapesTest::red) < count(band, CapesTest::red) && count(band, CapesTest::green) > 500);

        // A texture of a cape: the outer side is green, everything else red. It has to be seen the right way round.
        Path cape = dir.resolve("cape.png");
        ImageIO.write(cape(0xFF00FF00, 0xFF0000FF, 0xFFFF0000), "png", cape.toFile());
        BufferedImage own = picture("texture", cape, c -> {});
        expect("texture of a cape", count(own, CapesTest::green) > 1500 && count(own, CapesTest::blue) > 1500);
        expect("not mirrored", middle(own, CapesTest::green) < middle(own, CapesTest::blue));
        BufferedImage forced = picture("texture-as-picture", cape, c -> {
            c.capeLayout = 1;
            c.capeFit = 2;
        });
        expect("the same as a picture", count(forced, CapesTest::red) > 100);
        expect("the same shape as in the game", difference(own, picture("texture-ours", cape, c -> c.capeGlow = true)) < 1.5);
        picture("glint", cape, c -> c.capeGlint = true);
        expect("off again", difference(bare, picture("off", png, c -> c.capeEnabled = false)) < 0.5);
    }

    private void movement(Path dir) {
        Path png = dir.resolve("picture.png");
        for (int kind = 0; kind < 2; kind++) {
            int n = kind;
            BufferedImage a = picture("wave-" + n, png, c -> {
                c.capeWave = true;
                c.capeMove = n;
                c.capeWind = 200;
            });
            context.waitTicks(13);
            BufferedImage b = shot("cape-wave-later-" + n);
            expect("it moves by itself, " + Capes.MOVEMENTS[n] + ": " + difference(a, b), difference(a, b) > 0.05 && count(b, CapesTest::green) > 3000);
        }
        for (String kind : new String[] {"still", "bend", "cloth", "blocks"}) {
            picture("before-" + kind, png, c -> {
                c.capeWave = !kind.equals("still");
                c.capeMove = kind.equals("bend") ? 1 : 0;
                c.capeBlocks = kind.equals("blocks");
            });
            context.runOnClient(mc -> {
                mc.player.setYRot(90);
                mc.player.setXRot(10);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.options.keyUp.setDown(true);
                mc.options.keySprint.setDown(true);
            });
            context.waitTicks(25);
            context.runOnClient(mc -> mc.player.setYHeadRot(90));
            shot("cape-run-" + kind);
            // from the side
            context.runOnClient(mc -> {
                mc.player.setYRot(0);
                mc.options.keyUp.setDown(false);
                mc.options.keyLeft.setDown(true);
            });
            context.waitTicks(12);
            shot("cape-side-" + kind);
            context.runOnClient(mc -> {
                mc.options.keyLeft.setDown(false);
                mc.options.keySprint.setDown(false);
            });
            world.getServer().runCommand("tp @a 0 -60 0 0 0");
            context.waitTicks(15);
        }
        context.runOnClient(mc -> mc.options.keyShift.setDown(true));
        context.waitTicks(15);
        shot("cape-sneak");
        context.runOnClient(mc -> mc.options.keyShift.setDown(false));
        context.waitTicks(10);
        long before = context.computeOnClient(mc -> System.nanoTime());
        context.waitTicks(20);
        long after = context.computeOnClient(mc -> System.nanoTime());
        LoggerFactory.getLogger("capes-test").info("20 ticks with a waving cape: {} ms", (after - before) / 1_000_000);
    }

    /** A service on this computer: the answers of the real ones are not ours to test. */
    private void services(HttpServer server) throws IOException {
        AtomicInteger asked = new AtomicInteger();
        AtomicReference<String> path = new AtomicReference<>("");
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        byte[] old = png(small(0xFF00FF00));
        BufferedImage frames = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = frames.createGraphics();
        g.drawImage(cape(0xFF00FF00, 0xFF00FF00, 0), 0, 0, null);
        g.drawImage(cape(0xFFFF0000, 0xFFFF0000, 0), 0, 32, null);
        g.dispose();
        byte[] moving = png(frames);
        server.createContext("/", e -> {
            asked.incrementAndGet();
            String p = e.getRequestURI().getPath();
            path.set(p);
            byte[] b = p.startsWith("/old/") ? old : p.startsWith("/moving") ? moving
                    : p.startsWith("/json/") ? ("{\"animatedCape\":true,\"animated_cape_url\":\"" + base + "/moving.png\"}").getBytes() : new byte[0];
            e.sendResponseHeaders(b.length == 0 ? 404 : 200, b.length == 0 ? -1 : b.length);
            if (b.length > 0) {
                e.getResponseBody().write(b);
            }
            e.close();
        });
        server.start();

        context.runOnClient(mc -> {
            Config.resetModule("cape");
            Config.get().capeAddress = base + "/old/$name";
        });
        context.waitTicks(10);
        expect("nobody is asked while everything is off", asked.get() == 0);
        context.runOnClient(mc -> CapeServices.place(CapeServices.Service.OWN, 1));
        answer();
        BufferedImage first = shot("cape-service");
        String name = context.computeOnClient(mc -> mc.player.getGameProfile().name());
        expect("cape of a service: " + serviceStatus() + ", " + path.get(), count(first, CapesTest::green) > 2500 && path.get().equals("/old/" + name));
        context.waitTicks(20);
        expect("asked once", asked.get() == 1);

        context.runOnClient(mc -> Config.get().capeAddress = base + "/json/$id");
        answer();
        boolean red = false;
        boolean green = false;
        for (int i = 0; i < 14 && !(red && green); i++) { // ten in a second
            BufferedImage b = shot("cape-service-moving");
            red |= count(b, CapesTest::red) > 2500;
            green |= count(b, CapesTest::green) > 2500;
            pause(130 + i * 23); // not always at the same place of its round
        }
        expect("one that moves", red && green);
        context.runOnClient(mc -> Config.get().capeAddress = base + "/none/$name");
        answer();
        expect("a player without one", count(shot("cape-service-none"), p -> green(p) || red(p)) < 20);
        context.runOnClient(mc -> Config.resetModule("cape"));
        context.waitTicks(3);
    }

    private void answer() {
        for (int i = 0; i < 40; i++) {
            context.waitTicks(2);
            pause(50);
            if (i > 2 && !serviceStatus().contains("on the way")) {
                return;
            }
        }
    }

    private String serviceStatus() {
        return context.computeOnClient(mc -> CapeServices.status());
    }

    private Path files() throws IOException {
        String name = context.computeOnClient(mc -> mc.player.getGameProfile().name());
        Files.createDirectories(Capes.folder());
        Path f = Capes.folder().resolve(name + ".png");
        ImageIO.write(plain(200, 320, 0xFFFF0000), "png", f.toFile());
        context.runOnClient(mc -> Capes.again());
        settle();
        expect("a file with the name of the player", count(shot("cape-file"), CapesTest::red) > 4000);
        Files.delete(f);
        context.runOnClient(mc -> Capes.again());
        context.waitTicks(5);
        expect("and without it", count(shot("cape-file-gone"), CapesTest::red) < 20);
        return f;
    }

    private void menu(Path dir) throws IOException {
        Path art = dir.resolve("art.png");
        BufferedImage b = new BufferedImage(400, 640, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = b.createGraphics();
        for (int y = 0; y < 640; y++) {
            g.setColor(Color.getHSBColor(0.62f + y / 2600f, 0.75f, 0.35f + y / 1100f));
            g.fillRect(0, y, 400, 1);
        }
        g.setColor(new Color(0xFFE8A0));
        g.fillOval(130, 110, 140, 140);
        g.setColor(new Color(0x191430));
        g.fillPolygon(new int[] {0, 120, 210, 300, 400, 400, 0}, new int[] {470, 330, 420, 310, 450, 640, 640}, 7);
        g.dispose();
        ImageIO.write(b, "png", art.toFile());
        for (String theme : new String[] {"default", "liquid", "liquid_dark"}) {
            picture("menu-" + theme, art, c -> {
                c.capeWave = true;
                c.theme = theme;
            });
            for (String page : new String[] {"CAPE", "SHIELD_IMAGE", "COSMETICS"}) {
                WearTest.open(context, page);
                context.waitTicks(6);
                context.takeScreenshot("cape-menu-" + theme + "-" + page.toLowerCase(java.util.Locale.ROOT));
                if (page.equals("CAPE")) {
                    context.getInput().setCursorPos(700, 500);
                    for (int i = 0; i < 4; i++) {
                        context.getInput().scroll(-20);
                        context.waitTicks(2);
                        context.takeScreenshot("cape-menu-" + theme + "-cape-" + i);
                    }
                }
            }
            context.runOnClient(mc -> mc.setScreen(null));
        }
    }

    // ------------------------------------------------------------------ helpers

    private BufferedImage picture(String name, Path file, Consumer<Config> change) {
        context.runOnClient(mc -> {
            Config.resetModule("cape");
            Config c = Config.get();
            c.capeEnabled = true;
            c.capeSource = file == null ? "" : file.toString();
            change.accept(c);
        });
        settle();
        return shot("cape-" + name);
    }

    private void settle() {
        context.runOnClient(mc -> { // earlier tests leave the body turned to one side, and the cape would be seen from there
            mc.player.yBodyRot = mc.player.yBodyRotO = mc.player.yHeadRot = mc.player.yHeadRotO = mc.player.getYRot();
        });
        for (int i = 0; i < 12; i++) { // drawn often enough to be unpacked, however fast the ticks go
            context.waitTicks(2);
            pause(40);
        }
    }

    private boolean both(String name, Path file) {
        boolean red = false;
        boolean green = false;
        picture(name, file, c -> {});
        for (int i = 0; i < 14 && !(red && green); i++) { // it follows the clock, not the ticks
            BufferedImage b = shot("cape-" + name);
            red |= count(b, CapesTest::red) > 3500;
            green |= count(b, CapesTest::green) > 3500;
            pause(260);
        }
        return red && green;
    }

    private void pause(long ms) {
        context.runOnClient(mc -> {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        });
    }

    private String status() {
        return context.computeOnClient(mc -> Capes.status());
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
            LoggerFactory.getLogger("capes-test").warn("PROBLEM {}", what);
        }
    }

    private BufferedImage shot(String name) {
        context.waitTicks(2);
        Path file = context.takeScreenshot(name);
        try (var in = Files.newInputStream(file)) {
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static int count(BufferedImage a, IntPredicate p) {
        int n = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = a.getWidth() / 3; x < a.getWidth() * 2 / 3; x++) {
                n += p.test(a.getRGB(x, y)) ? 1 : 0;
            }
        }
        return n;
    }

    private static double middle(BufferedImage a, IntPredicate p) {
        long sum = 0;
        int n = 1;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = a.getWidth() / 3; x < a.getWidth() * 2 / 3; x++) {
                if (p.test(a.getRGB(x, y))) {
                    sum += x;
                    n++;
                }
            }
        }
        return sum / (double) n;
    }

    private static double difference(BufferedImage a, BufferedImage b) {
        long sum = 0;
        int n = 0;
        for (int y = 0; y < a.getHeight(); y += 2) {
            for (int x = a.getWidth() / 3; x < a.getWidth() * 2 / 3; x += 2) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                sum += Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                n += 3;
            }
        }
        return sum / (double) n;
    }

    private static boolean green(int p) {
        return (p >> 8 & 255) > 90 && (p >> 16 & 255) < (p >> 8 & 255) * 0.3 && (p & 255) < (p >> 8 & 255) * 0.3;
    }

    private static boolean red(int p) {
        return (p >> 16 & 255) > 90 && (p >> 8 & 255) < (p >> 16 & 255) * 0.3 && (p & 255) < (p >> 16 & 255) * 0.3;
    }

    private static boolean blue(int p) {
        return (p & 255) > 90 && (p >> 8 & 255) < (p & 255) * 0.3 && (p >> 16 & 255) < (p & 255) * 0.3;
    }

    private static BufferedImage plain(int w, int h, int argb) {
        return plain(BufferedImage.TYPE_INT_ARGB, w, h, argb);
    }

    private static BufferedImage plain(int type, int w, int h, int argb) {
        BufferedImage b = new BufferedImage(w, h, type);
        Graphics2D g = b.createGraphics();
        g.setColor(new Color(argb, true));
        g.fillRect(0, 0, w, h);
        g.dispose();
        return b;
    }

    /** 64 x 32, as the game wants it: the outer side in two halves, the rest in another color. */
    private static BufferedImage cape(int left, int right, int rest) {
        BufferedImage b = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 17; y++) {
            for (int x = 0; x < 22; x++) {
                b.setRGB(x, y, y > 0 && x >= 1 && x < 6 ? left : y > 0 && x >= 6 && x < 11 ? right : rest);
            }
        }
        return b;
    }

    /** As small as the oldest ones: 22 x 17. */
    private static BufferedImage small(int argb) {
        return plain(22, 17, argb);
    }

    private static byte[] png(BufferedImage b) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(b, "png", out);
        return out.toByteArray();
    }

    private static void gif(Path to, int... colors) throws IOException {
        ImageWriter w = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(to.toFile())) {
            w.setOutput(out);
            w.prepareWriteSequence(null);
            for (int c : colors) {
                for (int i = 0; i < 6; i++) { // without a delay a frame lasts a tenth of a second
                    w.writeToSequence(new IIOImage(plain(BufferedImage.TYPE_INT_RGB, 100, 160, c), null, null), null);
                }
            }
            w.endWriteSequence();
        } finally {
            w.dispose();
        }
    }

    private static void video(Path to) throws IOException {
        SequenceEncoder encoder = SequenceEncoder.createSequenceEncoder(to.toFile(), 10);
        for (int i = 0; i < 20; i++) {
            Picture p = Picture.create(64, 112, ColorSpace.RGB);
            byte[] rgb = p.getPlaneData(0);
            for (int k = 0; k < rgb.length; k++) {
                rgb[k] = (byte) ((k % 3 == (i < 10 ? 0 : 1) ? 220 : 10) - 128);
            }
            encoder.encodeNativeFrame(p);
        }
        encoder.finish();
    }
}
