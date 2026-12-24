package com.resurgence.test;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import com.resurgence.client.Config;
import com.resurgence.client.modules.ShieldImage;
import com.resurgence.client.modules.ShieldStatus;
import com.resurgence.client.modules.TournamentMode;
import com.sun.net.httpserver.HttpServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jcodec.api.SequenceEncoder;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Picture;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/** Side Shield and Shield Status, by what the shield looks like on screen. */
final class ShieldTest {
    private static final int OTHER_ID = -4242;

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private ShieldTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        ShieldTest t = new ShieldTest(context, world);
        t.all();
        LoggerFactory.getLogger("shield-test").info("SHIELDS CHECKED, {} problems", t.problems.size());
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
        context.waitTicks(60);
        commands("fill 1000 150 1000 1016 158 1020 gray_concrete hollow", "tp @a 1008.5 151 1003.5 0 0",
                "effect give @a night_vision infinite 0 true", "kill @e[type=!player]", "item replace entity @a weapon.offhand with shield");
        context.waitTicks(40);

        // ---- Side Shield: other position, small while blocking, and exactly the old one when it is off again
        int[] normal = shot("normal", c -> {});
        expect("the same picture twice", different(normal, shot("normal-again", c -> {})) < 50);
        int[] side = shot("side", c -> c.sideShieldEnabled = true);
        expect("side", different(normal, side) > 2000);
        int back = different(normal, shot("side-off", c -> {}));
        expect("off again: " + back + " pixels", back < 50);
        block(true);
        int[] blocking = shot("blocking", c -> {});
        int[] sideBlocking = shot("side-blocking", c -> c.sideShieldEnabled = true);
        expect("side, blocking", different(blocking, sideBlocking) > 2000 && different(side, sideBlocking) > 2000);
        int covered = wood(blocking);
        int coveredSide = wood(sideBlocking);
        expect("covers less while blocking: " + coveredSide + " instead of " + covered, coveredSide < covered);
        block(false);

        // ---- Shield Status, in the hand and on the icon next to the hotbar
        int green = count(normal, ShieldTest::green);
        int red = count(normal, ShieldTest::red);
        expect("plain shield: " + green + " green, " + red + " red", green < 50 && red < 50);
        int[] ready = shot("ready", c -> c.shieldStatusEnabled = true);
        expect("ready", count(ready, ShieldTest::green) > 2000);
        expect("ready icon: " + icon(ready, ShieldTest::green), icon(ready, ShieldTest::green) > 50);
        expect("gray", count(shot("gray", c -> c.shieldStatusEnabled = c.shieldStatusGray = true), ShieldTest::green) > 2000);
        block(true);
        int[] active = shot("status-blocking", c -> c.shieldStatusEnabled = c.shieldStatusBlocking = c.shieldStatusRaising = true);
        expect("blocking color", count(active, ShieldTest::cyan) > 2000);
        block(false);
        context.runOnClient(mc -> mc.player.getCooldowns().addCooldown(new ItemStack(Items.SHIELD), 200));
        int[] disabled = shot("disabled", c -> c.shieldStatusEnabled = true);
        expect("disabled", count(disabled, ShieldTest::red) > 2000 && count(disabled, ShieldTest::green) < 50);
        expect("disabled icon: " + icon(disabled, ShieldTest::red), icon(disabled, ShieldTest::red) > 50);
        expect("not yours", count(shot("only-others", c -> {
            c.shieldStatusEnabled = true;
            c.shieldStatusPlayers = 2;
        }), ShieldTest::red) < 50);
        context.waitTicks(200);
        expect("ready after the cooldown", count(shot("ready-again", c -> c.shieldStatusEnabled = true), ShieldTest::green) > 2000);

        // ---- a shield with a banner, first from behind and then on the icon
        commands("item replace entity @a weapon.offhand with shield[base_color=white,banner_patterns=[{pattern:\"creeper\",color:black}]]");
        context.waitTicks(20);
        int[] banner = shot("banner", c -> {});
        int[] bannerReady = shot("banner-ready", c -> c.shieldStatusEnabled = true);
        expect("banner", count(banner, ShieldTest::green) < 50 && count(bannerReady, ShieldTest::green) > 1000);
        expect("banner icon", icon(bannerReady, ShieldTest::green) > 50);

        // ---- another player: only the sound of the server says that the shield is gone
        commands("item replace entity @a weapon.offhand with air");
        context.runOnClient(mc -> {
            Other p = new Other(mc.level);
            p.setId(OTHER_ID);
            p.snapTo(1009.5, 151, 1006.5, 180, 0);
            p.yHeadRot = p.yHeadRotO = p.yBodyRot = p.yBodyRotO = 180;
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
            mc.level.addEntity(p);
            p.raise();
        });
        context.waitTicks(20);
        expect("other player, ready", count(shot("other-ready", ShieldTest::clearColors), ShieldTest::magenta) > 500);
        context.runOnClient(mc -> ShieldStatus.onSound(new ClientboundSoundPacket(SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS,
                1009.5, 151, 1006.5, 1f, 1f, 0L)));
        int knockedOut = count(shot("other-disabled", ShieldTest::clearColors), ShieldTest::cyan);
        expect("other player, disabled: " + knockedOut, knockedOut > 5000);
        // Not zero: the arm sways, and the trousers behind the shield are bluish as well.
        expect("only you", count(shot("only-you", c -> {
            clearColors(c);
            c.shieldStatusPlayers = 1;
        }), ShieldTest::cyan) < knockedOut / 3);
        context.waitTicks(110);
        expect("other player, ready again", count(shot("other-again", ShieldTest::clearColors), ShieldTest::magenta) > 500);
        context.runOnClient(mc -> {
            mc.level.removeEntity(OTHER_ID, Entity.RemovalReason.DISCARDED);
            Config.resetModule("shieldStatus");
            Config.resetModule("sideShield");
        });
        images();
    }

    /** Shield Image: a file, a GIF, a video and a link, in the hand and on the icon. */
    private void images() {
        commands("item replace entity @a weapon.offhand with shield");
        context.waitTicks(20);
        HttpServer server = null;
        try {
            Path dir = Files.createTempDirectory("shield-image");
            Path png = dir.resolve("my picture.png");
            ImageIO.write(plain(200, 400, 0xFF00FF00), "png", png.toFile());
            Path wide = dir.resolve("wide.png");
            BufferedImage halves = plain(800, 200, 0xFFFF0000);
            halves.setRGB(400, 0, 400, 200, plain(400, 200, 0xFF00FF00).getRGB(0, 0, 400, 200, null, 0, 400), 0, 400);
            ImageIO.write(halves, "png", wide.toFile());
            Path mp4 = dir.resolve("video.mp4");
            SequenceEncoder encoder = SequenceEncoder.createSequenceEncoder(mp4.toFile(), 10);
            for (int i = 0; i < 20; i++) {
                Picture p = Picture.create(64, 128, ColorSpace.RGB);
                byte[] rgb = p.getPlaneData(0);
                for (int k = 0; k < rgb.length; k++) {
                    rgb[k] = (byte) ((k % 3 == (i < 10 ? 0 : 1) ? 220 : 10) - 128);
                }
                encoder.encodeNativeFrame(p);
            }
            encoder.finish();
            byte[] bytes = Files.readAllBytes(png);
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/a.png", e -> {
                e.sendResponseHeaders(200, bytes.length);
                e.getResponseBody().write(bytes);
                e.close();
            });
            server.start();
            String link = "http://127.0.0.1:" + server.getAddress().getPort() + "/a.png";

            int[] picture = image("png", png.toString(), c -> {});
            for (int i = 0; i < 20 && count(picture, ShieldTest::green) <= 2000; i++) { // a busy computer takes longer for the first one
                picture = image("png", png.toString(), c -> {});
            }
            expect("picture: " + status(), count(picture, ShieldTest::green) > 2000 && icon(picture, ShieldTest::green) > 40);
            expect("picture, outside only", count(image("outside", png.toString(), c -> c.shieldImageInside = false), ShieldTest::green) < 50);
            expect("with Shield Status", count(image("with-status", png.toString(), c -> {}), ShieldTest::cyan) > 500);
            int[] left = image("left", wide.toString(), c -> c.shieldImageAcross = 0);
            int[] right = image("right", wide.toString(), c -> c.shieldImageAcross = 100);
            expect("left part", count(left, ShieldTest::red) > 2000 && count(left, ShieldTest::green) < 50);
            expect("right part", count(right, ShieldTest::green) > 2000 && count(right, ShieldTest::red) < 50);
            expect("link: " + status(), count(image("link", link, c -> {}), ShieldTest::green) > 2000 && !status().contains("Loading"));
            expect("not found", count(image("missing", dir.resolve("no.png").toString(), c -> {}), ShieldTest::green) < 50
                    && status().startsWith("File not found"));

            boolean red = false;
            boolean green = false;
            for (int i = 0; i < 12 && !(red && green); i++) { // it follows the clock, not the ticks
                int[] video = image("video-" + i, mp4.toString(), c -> {});
                red |= count(video, ShieldTest::red) > 2000;
                green |= count(video, ShieldTest::green) > 2000;
                int pause = 300 + i * 150; // never the same: every two seconds would always show the same half
                context.runOnClient(mc -> sleep(pause));
            }
            expect("video: " + status(), red && green && status().contains("2 s"));

            context.runOnClient(mc -> mc.player.getCooldowns().addCooldown(new ItemStack(Items.SHIELD), 100));
            expect("another picture while disabled", count(image("disabled", png.toString(), c -> {
                c.shieldImageOther = true;
                c.shieldImageOtherSource = wide.toString();
                c.shieldImageAcross = 0;
            }), ShieldTest::red) > 2000);
            context.runOnClient(mc -> {
                mc.player.getCooldowns().addCooldown(new ItemStack(Items.SHIELD), 200);
                TournamentMode.set(true);
            });
            int[] tournament = image("disabled-tournament", png.toString(), c -> {
                c.shieldImageOther = true;
                c.shieldImageOtherSource = wide.toString();
                c.shieldImageAcross = 0;
            });
            expect("the usual picture in a tournament", count(tournament, ShieldTest::red) < 50 && count(tournament, ShieldTest::green) > 2000);
            context.runOnClient(mc -> {
                TournamentMode.set(false);
                mc.player.getCooldowns().removeCooldown(mc.player.getCooldowns().getCooldownGroup(new ItemStack(Items.SHIELD)));
                Config.resetModule("shieldImage");
            });
            context.waitTicks(100);
            expect("off again", count(shot("image-off", c -> {}), ShieldTest::green) < 50);
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            if (server != null) {
                server.stop(0);
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private int[] image(String name, String source, Consumer<Config> change) {
        context.runOnClient(mc -> {
            Config.resetModule("shieldImage");
            Config.get().shieldImageEnabled = true;
            Config.get().shieldImageSource = source;
            change.accept(Config.get());
        });
        context.waitTicks(2);
        context.waitFor(mc -> !ShieldImage.status(false).startsWith("Loading"), 1200); // a download takes longer on a busy computer
        for (int i = 0; i < 10; i++) { // drawn at least once, so that it is unpacked, however fast the ticks go
            context.waitTicks(2);
            context.runOnClient(mc -> sleep(40));
        }
        return shot("image-" + name, c -> {
            c.shieldStatusEnabled = name.equals("with-status");
            c.shieldStatusReadyColor = 3;
        });
    }

    private String status() {
        return context.computeOnClient(mc -> ShieldImage.status(false));
    }

    private static BufferedImage plain(int w, int h, int argb) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] p = new int[w * h];
        java.util.Arrays.fill(p, argb);
        img.setRGB(0, 0, w, h, p, 0, w);
        return img;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    /** Always the same id, so always the same skin. A player as the server would describe one: holding up a shield is a flag, not something they do themselves. */
    private static final class Other extends RemotePlayer {
        Other(ClientLevel level) {
            super(level, new GameProfile(new UUID(0, 1), "Other"));
        }

        void raise() {
            setLivingEntityFlag(1, true);
        }
    }

    /** Colors the clothes of the other player do not have. */
    private static void clearColors(Config c) {
        c.shieldStatusEnabled = c.shieldStatusGray = true;
        c.shieldStatusReadyColor = 5;
        c.shieldStatusDisabledColor = 3;
    }

    private static boolean magenta(int p) {
        int g = p >> 8 & 255;
        return (p >> 16 & 255) > 40 && (p >> 16 & 255) > g * 1.6 && (p & 255) > g * 1.6;
    }

    private void block(boolean on) {
        context.runOnClient(mc -> mc.options.keyUse.setDown(on));
        context.waitTicks(20);
    }

    private int width;

    private int[] shot(String name, Consumer<Config> change) {
        context.runOnClient(mc -> {
            Config.resetModule("shieldStatus");
            Config.resetModule("sideShield");
            change.accept(Config.get());
            mc.gui.getChat().clearMessages(true);
            mc.getToastManager().clear();
        });
        context.waitTicks(10);
        try (InputStream in = Files.newInputStream(context.takeScreenshot("shield-" + name)); NativeImage img = NativeImage.read(in)) {
            width = img.getWidth();
            return img.getPixels();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Left of your bare hand, whose light changes a little after a teleport. */
    private int different(int[] a, int[] b) {
        int n = 0;
        for (int i = 0; i < a.length; i++) {
            n += i % width < width * 2 / 3 && Math.abs((a[i] >> 8 & 255) - (b[i] >> 8 & 255)) > 12 ? 1 : 0;
        }
        return n;
    }

    /** Pixels above the hotbar. */
    private int count(int[] p, IntPredicate color) {
        int n = 0;
        for (int i = 0; i < p.length * 85 / 100; i++) {
            n += color.test(p[i]) ? 1 : 0;
        }
        return n;
    }

    /** Pixels of the shield in the slot to the left of the hotbar. */
    private int icon(int[] p, IntPredicate color) {
        int n = 0;
        for (int i = p.length * 90 / 100; i < p.length; i++) {
            int x = i % width;
            n += x > width * 0.2 && x < width * 0.35 && color.test(p[i]) ? 1 : 0;
        }
        return n;
    }

    /** Everything that is not the gray room, left of the hand. */
    private int wood(int[] p) {
        int n = 0;
        for (int i = 0; i < p.length * 85 / 100; i++) {
            int spread = Math.max(p[i] >> 16 & 255, Math.max(p[i] >> 8 & 255, p[i] & 255))
                    - Math.min(p[i] >> 16 & 255, Math.min(p[i] >> 8 & 255, p[i] & 255));
            n += i % width < width * 2 / 3 && spread > 20 ? 1 : 0;
        }
        return n;
    }

    private static boolean green(int p) {
        int r = p >> 16 & 255;
        int g = p >> 8 & 255;
        return g > 30 && g > r * 1.35 && g > (p & 255) * 1.35;
    }

    private static boolean red(int p) {
        int r = p >> 16 & 255;
        return r > 30 && r > (p >> 8 & 255) * 2.1 && r > (p & 255) * 2.1;
    }

    private static boolean cyan(int p) {
        int r = p >> 16 & 255;
        return (p >> 8 & 255) > 30 && (p >> 8 & 255) > r * 2 && (p & 255) > r * 1.3;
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
