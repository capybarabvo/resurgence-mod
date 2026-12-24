package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.cosmetics.Looks;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/** Another name, skin and armor for yourself, and that nobody else gets to know. Needs a world. */
final class LooksTest {
    private LooksTest() {}

    private static final Logger LOG = LoggerFactory.getLogger("looks-test");
    private static int problems;

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        problems = 0;
        Path wide = skin("wide.png", 64, 64, false);
        Path slim = skin("slim.png", 64, 64, true);
        Path wrong = skin("wrong.png", 64, 40, false);
        String theme = context.computeOnClient(mc -> Config.get().theme);
        String user = context.computeOnClient(mc -> mc.getUser().getName());
        context.runOnClient(mc -> {
            Config.resetModule("self");
            mc.setScreen(null);
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        context.waitTicks(20);
        int real = context.computeOnClient(mc -> mc.font.width(user));
        String before = context.computeOnClient(mc -> mc.player.getSkin().body().texturePath().toString());
        BufferedImage was = shot(context, "looks-before");

        // The name, typed into the menu.
        context.runOnClient(mc -> mc.setScreen(new MenuScreen()));
        open(context);
        click(context, "Name");
        context.getInput().typeChars("Sir Resurgence");
        context.waitTick();
        context.takeScreenshot("looks-typing");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        context.waitTicks(3);
        check("the name is on", context.computeOnClient(mc -> Config.get().selfName && "Sir Resurgence".equals(Looks.name())));
        check("drawn everywhere", context.computeOnClient(mc -> mc.font.width("<" + user + ">") == mc.font.width("<Sir Resurgence>") && mc.font.width(user) != real));
        check("the real one stays", context.computeOnClient(mc -> mc.player.getGameProfile().name().equals(user)));
        change(context, c -> {
            c.selfNameColored = true;
            c.selfNameColor = 0xFFFF2020;
        });
        open(context);
        context.takeScreenshot("looks-menu-name");
        change(context, c -> {
            c.streamerEnabled = true;
            c.streamerName = true;
        });
        check("your own choice goes before Streamer Mode", context.computeOnClient(mc -> StreamerMode.replace(user).equals("Sir Resurgence")));
        change(context, c -> {
            c.streamerOthers = true;
            c.selfNameText = user; // the real one, typed on purpose
        });
        check("also the real name", context.computeOnClient(mc -> StreamerMode.replace(StreamerMode.replace(user)).equals(user)));
        change(context, c -> {
            c.streamerOthers = false;
            c.selfName = false;
        });
        check("without one it hides you", context.computeOnClient(mc -> StreamerMode.replace(user).equals(Config.get().streamerAlias)));
        change(context, c -> {
            c.selfName = true;
            c.selfNameText = "Sir Resurgence";
        });
        change(context, c -> c.streamerEnabled = false);

        // Skins out of files.
        context.runOnClient(mc -> mc.setScreen(null));
        change(context, c -> {
            c.selfSkin = true;
            c.selfSkinSource = wide.toString();
        });
        context.waitTicks(40);
        check("another skin", !context.computeOnClient(mc -> mc.player.getSkin().body().texturePath().toString()).equals(before));
        check("wide arms", model(context) == PlayerModelType.WIDE);
        BufferedImage now = shot(context, "looks-skin");
        check("it can be seen: " + pink(now), pink(now) > 300 && pink(was) < 20);
        change(context, c -> c.selfSkinSource = slim.toString());
        context.waitTicks(40);
        check("slim arms", model(context) == PlayerModelType.SLIM);
        shot(context, "looks-slim");
        change(context, c -> c.selfArms = 1);
        check("unless you want wide ones", model(context) == PlayerModelType.WIDE);
        change(context, c -> c.selfSkinSource = wrong.toString());
        context.waitTicks(40);
        check("not a skin: " + status(context), status(context).startsWith("Not a skin")
                && context.computeOnClient(mc -> mc.player.getSkin().body().texturePath().toString()).equals(before));

        // Armor over what is worn, and nothing of it on the server.
        world.getServer().runCommand("item replace entity @p armor.head with minecraft:carved_pumpkin");
        change(context, c -> {
            c.selfSkinSource = wide.toString();
            c.selfArmor = true;
            c.selfHelmet = 8;
            c.selfChestplate = 7;
            c.selfLeggings = 2;
            c.selfBoots = 6;
            c.selfTrimPattern = 11;
            c.selfTrimMaterial = 9;
            c.selfLeather = 0xFF20C0C0;
        });
        context.waitTicks(30);
        HumanoidRenderState s = state(context);
        check("netherite, diamond, leather, gold", s.headEquipment.is(Items.NETHERITE_HELMET) && s.chestEquipment.is(Items.DIAMOND_CHESTPLATE)
                && s.legsEquipment.is(Items.LEATHER_LEGGINGS) && s.feetEquipment.is(Items.GOLDEN_BOOTS));
        check("with a trim", s.headEquipment.get(net.minecraft.core.component.DataComponents.TRIM) != null);
        check("no pumpkin over it", s.headItem.isEmpty());
        shot(context, "looks-armor");
        check("the server knows of nothing", world.getServer().computeOnServer(server -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            return p.getItemBySlot(EquipmentSlot.HEAD).is(Items.CARVED_PUMPKIN) && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && p.getGameProfile().name().equals(user);
        }));
        check("nor does your inventory", context.computeOnClient(mc -> mc.player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
        change(context, c -> {
            c.selfHelmet = 1;
            c.selfChestplate = 9;
            c.selfArmorGlint = true;
        });
        s = state(context);
        check("nothing on the head, wings", s.headEquipment.isEmpty() && s.headItem.isEmpty() && s.chestEquipment.is(Items.ELYTRA));
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        shot(context, "looks-wings");
        long start = System.nanoTime();
        context.waitTicks(20);
        LOG.info("20 ticks with all of it: {} ms, {} fps", (System.nanoTime() - start) / 1_000_000, context.computeOnClient(mc -> mc.getFps()));

        // Every trim there is, so that no name is wrong.
        for (int i = 1; i < Looks.PATTERNS.length; i++) {
            int n = i;
            change(context, c -> {
                c.selfHelmet = 8;
                c.selfTrimPattern = n;
                c.selfTrimMaterial = n % Looks.MATERIALS.length;
            });
            check(Looks.PATTERNS[n] + ", " + Looks.MATERIALS[n % Looks.MATERIALS.length],
                    state(context).headEquipment.get(net.minecraft.core.component.DataComponents.TRIM) != null);
        }

        context.runOnClient(mc -> mc.setScreen(new MenuScreen()));
        for (String t : List.of("default", "liquid", "block_dark")) {
            context.runOnClient(mc -> Config.get().theme = t);
            open(context);
            context.takeScreenshot("looks-menu-" + t);
            for (int page = 1; page < 4; page++) {
                context.getInput().scroll(-15);
                context.waitTicks(3);
                context.takeScreenshot("looks-menu-" + t + "-" + page);
            }
        }

        // The skin of somebody else needs the internet: here it only must not do any harm.
        change(context, c -> {
            c.selfSkinFrom = 1;
            c.selfSkinPlayer = "Notch";
        });
        for (int i = 0; i < 20 && status(context).startsWith("Asking"); i++) {
            context.waitTicks(10);
        }
        LOG.info("a skin by name: {}", status(context));
        check("an answer", !status(context).startsWith("Asking") && context.computeOnClient(mc -> mc.player.getSkin()) != null);

        context.runOnClient(mc -> {
            Config.resetModule("self");
            Config.get().theme = theme;
            StreamerMode.refresh();
            mc.player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setScreen(null);
        });
        world.getServer().runCommand("item replace entity @p armor.head with minecraft:air");
        context.waitTicks(5);
        check("back to normal", context.computeOnClient(mc -> mc.font.width(user) == real && mc.player.getSkin().body().texturePath().toString().equals(before)));
        LOG.info("LOOKS CHECKED, {} problems", problems);
        if (problems > 0) {
            throw new AssertionError(problems + " problems with the looks, see looks-test in the log");
        }
    }

    private static HumanoidRenderState state(ClientGameTestContext context) {
        return context.computeOnClient(mc -> (HumanoidRenderState) mc.getEntityRenderDispatcher().getRenderer(mc.player).createRenderState(mc.player, 1f));
    }

    private static PlayerModelType model(ClientGameTestContext context) {
        return context.computeOnClient(mc -> mc.player.getSkin().model());
    }

    private static String status(ClientGameTestContext context) {
        return context.computeOnClient(mc -> Looks.skinStatus());
    }

    private static void change(ClientGameTestContext context, Consumer<Config> c) {
        context.runOnClient(mc -> {
            c.accept(Config.get());
            StreamerMode.refresh();
        });
        context.waitTicks(3);
    }

    /** All of it pink, with holes where a skin may have none, and where the arm of a slim one ends. */
    private static Path skin(String name, int w, int h, boolean slim) {
        BufferedImage i = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean second = x >= 32 && y < 16 || y >= 32 && y < 48 || y >= 48 && (x < 16 || x >= 48);
                boolean gap = slim && y >= 20 && y < 32 && x >= 54 && x < 56;
                i.setRGB(x, y, second || gap || x == 11 && y == 11 ? 0 : new Color(255, 40 + (x / 4 + y / 4) % 2 * 60, 200).getRGB());
            }
        }
        try {
            Path f = FabricLoader.getInstance().getGameDir().resolve(name);
            ImageIO.write(i, "png", f.toFile());
            return f;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static int pink(BufferedImage a) {
        int n = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                Color c = new Color(a.getRGB(x, y));
                if (c.getRed() > 90 && c.getBlue() > c.getGreen() * 1.5 && c.getRed() > c.getGreen() * 1.8) {
                    n++;
                }
            }
        }
        return n;
    }

    private static BufferedImage shot(ClientGameTestContext context, String name) {
        try {
            return ImageIO.read(context.takeScreenshot(name).toFile());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void open(ClientGameTestContext context) {
        context.runOnClient(mc -> ((MenuScreen) mc.screen).open("SELF"));
        context.waitTicks(3);
    }

    private static void click(ClientGameTestContext context, String option) {
        int[] at = context.computeOnClient(mc -> ((MenuScreen) mc.screen).spot("option", option, 0));
        context.waitTicks(3);
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos((at[0] + 0.5) * scale, (at[1] + 0.5) * scale);
        context.waitTick();
        context.getInput().pressMouse(0);
        context.waitTicks(2);
    }

    private static void check(String what, boolean good) {
        if (!good) {
            problems++;
            LOG.warn("PROBLEM {}", what);
        }
    }
}
