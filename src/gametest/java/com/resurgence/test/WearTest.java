package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.cosmetics.Cosmetics;
import com.resurgence.client.ui.MenuScreen;
import com.resurgence.client.world.DeathEffects;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Cosmetics, the time, weather and light of your own screen, and the death animations. */
final class WearTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private WearTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        WearTest t = new WearTest(context, world);
        t.test();
        LoggerFactory.getLogger("wear-test").info("COSMETICS CHECKED, {} problems", t.problems.size());
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void test() {
        try {
            context.runOnClient(mc -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
            });
            for (String s : new String[] {"gamemode creative @a", "weather clear", "time set noon", "gamerule advance_time false", "gamerule advance_weather false",
                    "effect clear @a", "clear @a", "kill @e[type=!player]", "execute in minecraft:overworld run tp @a 0 -60 0 0 0"}) {
                command(s);
            }
            context.waitFor(mc -> mc.level != null && mc.level.dimension() == Level.OVERWORLD && mc.screen == null, 1200);
            cosmetics();
            time();
            weather();
            light();
            deaths();
        } finally {
            Config d = new Config();
            set(c -> {
                c.cosmeticBack = "";
                c.localTime = c.localWeather = c.localLightWarmth = c.localLightMinimum = 0;
                c.localLightSky = 100;
                c.localLightning = true;
                c.deathEffect = c.deathBody = c.deathWho = 0;
                c.localHour = d.localHour;
            });
            context.runOnClient(mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                mc.setScreen(null);
            });
        }
    }

    private void cosmetics() {
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(10);
        BufferedImage bare = shot("wear-nothing");
        for (Cosmetics.Entry e : Cosmetics.READY_MADE) {
            set(c -> c.cosmeticBack = e.id());
            context.waitTicks(3);
            BufferedImage now = shot("wear-" + e.id());
            double d = difference(bare, now);
            expect(e.id() + " can be seen: " + d, d > 0.2);
        }
        set(c -> c.cosmeticBack = "void_sword");
        command("give @a minecraft:diamond_sword");
        context.waitTicks(10);
        command("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.waitTicks(10);
        BufferedImage held = shot("wear-hidden");
        set(c -> c.cosmeticHideHeld = false);
        context.waitTicks(3);
        BufferedImage both = shot("wear-held");
        expect("hidden while a sword is in the hand", difference(held, both) > 0.4);
        set(c -> c.cosmeticHideHeld = true);
        command("clear @a");
        for (String theme : new String[] {"default", "liquid", "liquid_dark"}) {
            set(c -> c.theme = theme);
            page("Cosmetics");
            context.takeScreenshot("menu-cosmetics-" + theme);
        }
        set(c -> c.theme = "default");
        close();
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        set(c -> c.cosmeticBack = "");
    }

    private void time() {
        command("tp @a 0 -60 0 0 -35");
        context.waitTicks(10);
        BufferedImage day = shot("local-day");
        set(c -> {
            c.localTime = 1;
            c.localHour = 0;
        });
        context.waitTicks(15);
        BufferedImage night = shot("local-night");
        expect("night on this screen", brightness(night) < brightness(day) * 0.6);
        expect("time asked of the level", context.computeOnClient(mc -> mc.level.getDayTime() % 24000 == 18000));
        expect("the server keeps its time", context.computeOnClient(mc -> mc.getSingleplayerServer().overworld().getDayTime() % 24000 == 6000
                && mc.level.getLevelData().getDayTime() % 24000 == 6000));
        set(c -> c.localTime = 0);
        context.waitTicks(15);
        expect("day again", brightness(shot("local-day-again")) > brightness(day) * 0.9);
    }

    private void weather() {
        set(c -> c.localWeather = 2);
        context.waitTicks(15);
        BufferedImage rain = shot("local-rain");
        expect("rain to see, none for the rules", context.computeOnClient(mc -> mc.level.getRainLevel(1f) == 1f && !mc.level.isRaining()
                && !mc.getSingleplayerServer().overworld().isRaining()));
        set(c -> c.localWeather = 4);
        context.waitTicks(5);
        BufferedImage snow = shot("local-snow");
        expect("snow is not rain", difference(rain, snow) > 0.5);
        set(c -> c.localWeather = 3);
        context.waitFor(mc -> { // a lightning that only this client has
            for (var e : mc.level.entitiesForRendering()) {
                if (e.getType() == EntityType.LIGHTNING_BOLT) {
                    return e.getId() < 0;
                }
            }
            return false;
        }, 2400);
        context.takeScreenshot("local-thunder");
        command("weather rain 1000000");
        set(c -> c.localWeather = 1);
        context.waitFor(mc -> mc.level.isRaining(), 400);
        expect("clear on this screen, rain for the rules", context.computeOnClient(mc -> mc.level.getRainLevel(1f) == 0f));
        set(c -> c.localWeather = 0);
        command("weather clear");
        context.waitFor(mc -> mc.level.getRainLevel(1f) == 0f, 400);
    }

    private void light() {
        command("tp @a 0 -60 0 0 45");
        context.waitTicks(10);
        BufferedImage normal = shot("light-normal");
        set(c -> c.localLightSky = 30);
        context.waitTicks(5);
        expect("less light from the sky", brightness(shot("light-less")) < brightness(normal) * 0.8);
        set(c -> {
            c.localLightSky = 100;
            c.localLightWarmth = 100;
        });
        context.waitTicks(5);
        BufferedImage warm = shot("light-warm");
        expect("warm light has less blue", blue(warm) < blue(normal) * 0.7);
        set(c -> c.localLightWarmth = 0);
        command("time set midnight");
        context.waitTicks(20);
        BufferedImage dark = shot("light-midnight");
        set(c -> c.localLightMinimum = 100);
        context.waitTicks(5);
        expect("least light at night", brightness(shot("light-minimum")) > brightness(dark) * 1.5);
        set(c -> c.localLightMinimum = 0);
        command("time set noon");
    }

    private void deaths() {
        command("tp @a 0 -60 0 0 5");
        for (int i = 1; i < DeathEffects.EFFECTS.length; i++) {
            int effect = i;
            int body = 1 + i % (DeathEffects.BODIES.length - 1);
            set(c -> {
                c.deathEffect = effect;
                c.deathBody = body;
                c.deathWho = 1;
            });
            command("summon minecraft:pig 0 -60 5 {NoAI:1b,Tags:[\"d\"]}");
            context.waitTicks(8);
            command("kill @e[type=pig]");
            context.waitFor(mc -> DeathEffects.running() > 0, 40);
            context.waitTicks(10);
            context.takeScreenshot("death-" + DeathEffects.EFFECTS[i].toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
            context.waitFor(mc -> DeathEffects.running() == 0, 100);
        }
        set(c -> c.deathWho = 0);
        command("summon minecraft:pig 0 -60 5 {NoAI:1b}");
        context.waitTicks(5);
        command("kill @e[type=pig]");
        context.waitTicks(4);
        expect("only for players", context.computeOnClient(mc -> DeathEffects.running() == 0));
        page("Visuals");
        for (String tab : new String[] {"WORLD", "DEATHS"}) {
            open(tab);
            context.takeScreenshot("menu-" + tab.toLowerCase(java.util.Locale.ROOT));
        }
        close();
    }

    // ------------------------------------------------------------------ helpers

    private void page(String name) {
        open(name.toUpperCase(java.util.Locale.ROOT));
    }

    /** Opens the menu at a page, as if it had been left there. */
    private void open(String page) {
        open(context, page);
    }

    static void open(ClientGameTestContext context, String page) {
        context.runOnClient(mc -> {
            ModesTest.lastPage(page);
            Config.get().menuAnimation = false;
            mc.setScreen(new MenuScreen());
        });
        context.waitTicks(8);
    }

    private void close() {
        context.runOnClient(mc -> mc.setScreen(null));
        context.waitTicks(3);
    }

    private void command(String s) {
        world.getServer().runCommand(s);
        context.waitTicks(1);
    }

    private void set(Consumer<Config> change) {
        context.runOnClient(mc -> change.accept(Config.get()));
        context.waitTicks(1);
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
            LoggerFactory.getLogger("wear-test").warn("PROBLEM {}", what);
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

    private static double difference(BufferedImage a, BufferedImage b) {
        long sum = 0;
        int n = 0;
        for (int y = 0; y < a.getHeight(); y += 3) {
            for (int x = 0; x < a.getWidth(); x += 3) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                sum += Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                n += 3;
            }
        }
        return sum / (double) n;
    }

    private static double brightness(BufferedImage a) {
        return channel(a, 16) + channel(a, 8) + channel(a, 0);
    }

    private static double blue(BufferedImage a) {
        return channel(a, 0);
    }

    private static double channel(BufferedImage a, int shift) {
        long sum = 0;
        int n = 0;
        for (int y = 0; y < a.getHeight(); y += 4) {
            for (int x = 0; x < a.getWidth(); x += 4) {
                sum += a.getRGB(x, y) >> shift & 255;
                n++;
            }
        }
        return sum / (double) n;
    }
}
