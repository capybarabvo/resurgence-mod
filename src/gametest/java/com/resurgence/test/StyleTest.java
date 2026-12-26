package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.styles.AwerialCodes;
import com.resurgence.client.styles.StyleCategory;
import com.resurgence.client.styles.StyleLibrary;
import com.resurgence.client.styles.StylePack;
import com.resurgence.client.styles.Styles;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Styles tab: every style has a preview, a choice reaches the game, and it goes away again. */
final class StyleTest {
    private static final String PACK = "pack:file/Style Test.zip";

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private StyleTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        StyleTest t = new StyleTest(context, world);
        t.test();
        LoggerFactory.getLogger("style-test").info("STYLES CHECKED, {} problems", t.problems.size());
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void test() {
        Path zip = context.computeOnClient(mc -> mc.getResourcePackDirectory().resolve("Style Test.zip"));
        try {
            writePack(zip);
            context.runOnClient(mc -> {
                mc.setScreen(null);
                mc.getResourcePackRepository().reload();
                Config.get().darkModeEnabled = false;
            });
            previews();
            byte[] vanilla = read("textures/entity/end_crystal/end_crystal.png");
            expect("nothing to apply", !context.computeOnClient(mc -> Styles.pending()));

            choose(StyleCategory.CRYSTAL, "bauloo:crystal_aqua");
            choose(StyleCategory.INVENTORY, "bauloo:inventory_doge");
            choose(StyleCategory.OBSIDIAN, "color:crimson");
            choose(StyleCategory.TOTEM, PACK);
            choose(StyleCategory.GRASS, "bauloo:grass_blue");
            choose(StyleCategory.HEARTS, "color:frost");
            choose(StyleCategory.SWORD, "bauloo:gone");
            expect("waits for apply", context.computeOnClient(mc -> Styles.pending()));
            menu("STYLES", null, "styles");
            menu("STYLE", StyleCategory.CRYSTAL, "styles-crystal");
            menu("STYLE", StyleCategory.TOTEM, "styles-totem");
            long start = System.nanoTime();
            context.runOnClient(mc -> mc.screen.onClose());
            loaded();
            LoggerFactory.getLogger("style-test").info("reload took {} ms", (System.nanoTime() - start) / 1_000_000);

            expect("applied", !context.computeOnClient(mc -> Styles.pending()));
            expect("crystal", !java.util.Arrays.equals(vanilla, read("textures/entity/end_crystal/end_crystal.png")));
            int[] obsidian = pixel("textures/block/obsidian.png");
            expect("obsidian is red", obsidian[0] > obsidian[2] + 10);
            int[] totem = pixel("textures/item/totem_of_undying.png");
            expect("totem from the old pack", totem[0] == 0 && totem[1] == 255 && totem[2] == 255);
            expect("not in the list of packs", context.computeOnClient(mc -> mc.getResourcePackRepository().getAvailableIds().stream()
                    .noneMatch(id -> id.contains("resurgence-styles"))));

            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("execute at @p run setblock ~1 ~-1 ~3 obsidian");
            world.getServer().runCommand("execute at @p run summon end_crystal ~1 ~ ~3");
            world.getServer().runCommand("give @p totem_of_undying");
            context.waitTicks(20);
            context.takeScreenshot("styles-world");
            for (boolean dark : new boolean[] {false, true}) { // the chosen inventory wins over Dark Mode
                context.runOnClient(mc -> Config.get().darkModeEnabled = dark);
                context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
                context.waitTicks(5);
                context.takeScreenshot("styles-inventory" + (dark ? "-dark" : ""));
            }
            expect("dark mode leaves it alone", context.computeOnClient(mc -> StylePack.hasTexture(
                    Identifier.withDefaultNamespace("textures/gui/container/inventory.png"))
                    && StylePack.hasSprite(Identifier.withDefaultNamespace("container/slot"))
                    && !StylePack.hasSprite(Identifier.withDefaultNamespace("widget/button"))));
            context.runOnClient(mc -> Config.get().darkModeEnabled = false);

            context.runOnClient(mc -> {
                mc.setScreen(null);
                Config.load(); // as after a restart
            });
            expect("kept in the config file", context.computeOnClient(mc -> Styles.chosen(StyleCategory.TOTEM)).equals(PACK));
            for (StyleCategory c : StyleCategory.values()) {
                choose(c, "");
            }
            context.runOnClient(mc -> Styles.apply());
            loaded();
            expect("back to normal", java.util.Arrays.equals(vanilla, read("textures/entity/end_crystal/end_crystal.png")));
            otherItems();
            sizes();
            codes();
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            context.runOnClient(mc -> {
                Config.get().styles.clear();
                Config.get().stylesBefore = null;
                Config.resetModule("texture");
            });
            try {
                Files.deleteIfExists(zip);
            } catch (IOException e) {
                LoggerFactory.getLogger("style-test").warn("The test pack stays", e);
            }
        }
    }

    /** All of them, painted the way the menu does it. */
    private void previews() {
        StyleLibrary library = context.computeOnClient(mc -> new StyleLibrary());
        List<String> missing = new ArrayList<>();
        int[] count = new int[1];
        long start = System.nanoTime();
        while (System.nanoTime() - start < 60_000_000_000L) { // a busy computer takes longer, a style that fails forever
            missing.clear();
            count[0] = 0;
            context.runOnClient(mc -> {
                for (int k = 0; k < 20; k++) {
                    library.frame();
                }
                for (StyleCategory c : StyleCategory.values()) {
                    List<Styles.Style> all = new ArrayList<>(List.of(Styles.NONE));
                    all.addAll(Styles.bundled(c));
                    all.addAll(Styles.colors(c));
                    List<Styles.Style> packs = library.packs(c);
                    if (packs == null) {
                        missing.add("packs of " + c);
                    } else {
                        all.addAll(packs);
                        boolean has = packs.stream().anyMatch(s -> s.id().equals(PACK) && s.name().equals("Style Test"));
                        if (has != (c == StyleCategory.TOTEM)) {
                            missing.add("test pack for " + c + ": " + has);
                        }
                    }
                    for (Styles.Style s : all) {
                        count[0]++;
                        if (library.preview(c, s.id()) == null) {
                            missing.add("no preview: " + c + " " + s.id());
                        }
                    }
                }
                try {
                    Thread.sleep(30);
                } catch (InterruptedException e) {
                    throw new AssertionError(e);
                }
            });
            if (missing.isEmpty()) {
                break;
            }
            context.waitTick();
        }
        LoggerFactory.getLogger("style-test").info("{} previews in {} ms", count[0], (System.nanoTime() - start) / 1_000_000);
        problems.addAll(missing);
        expect("97 styles come with the mod", context.computeOnClient(mc -> {
            int n = 0;
            for (StyleCategory c : StyleCategory.values()) {
                n += Styles.bundled(c).size();
            }
            return n;
        }) == 97);
        context.runOnClient(mc -> library.close());
    }

    /** A pack for Minecraft 1.8: only the totem, under its old name. */
    private static void writePack(Path zip) throws IOException {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 256; i++) {
            img.setRGB(i % 16, i / 16, 0xFF00FFFF);
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(img, "png", png);
        Files.createDirectories(zip.getParent());
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            out.putNextEntry(new ZipEntry("pack.mcmeta"));
            out.write("{\"pack\":{\"pack_format\":1,\"description\":\"test\"}}".getBytes(StandardCharsets.UTF_8));
            out.putNextEntry(new ZipEntry("assets/minecraft/textures/items/totem.png"));
            out.write(png.toByteArray());
            out.putNextEntry(new ZipEntry("assets/minecraft/textures/item/netherite_spear.png"));
            out.write(png.toByteArray());
        }
    }

    /** The spear is no category of its own, but the test pack has one. */
    private void otherItems() throws IOException {
        StyleLibrary library = context.computeOnClient(mc -> new StyleLibrary());
        context.waitFor(mc -> library.items() != null, 600);
        String found = context.computeOnClient(mc -> library.items().stream().map(StyleCategory::id).toList().toString());
        expect("only the netherite spear: " + found, found.equals("[netherite_spear]"));
        StyleCategory spear = context.computeOnClient(mc -> library.items().stream().filter(c -> c.id().equals("netherite_spear")).findFirst().orElseThrow());
        expect("its name", spear.label.equals("Netherite Spear"));
        choose(spear, PACK);
        context.runOnClient(mc -> {
            library.close();
            Styles.apply();
        });
        loaded();
        expect("spear from the pack", pixel("textures/item/netherite_spear.png")[2] == 255);
        choose(spear, "color:#ff0000");
        menu("STYLES", null, "styles-items");
        context.runOnClient(mc -> mc.screen.onClose());
        loaded();
        BufferedImage red = ImageIO.read(new java.io.ByteArrayInputStream(read("textures/item/netherite_spear.png")));
        int n = 0;
        for (int i = 0; i < red.getWidth() * red.getHeight(); i++) {
            int p = red.getRGB(i % red.getWidth(), i / red.getWidth());
            n += p >>> 24 != 0 && (p >> 16 & 255) > (p >> 8 & 255) + 20 && (p >> 8 & 255) == (p & 255) ? 1 : 0;
        }
        expect("spear in your own color: " + n, n > 10);
        choose(spear, "");
    }

    private void sizes() {
        int[] normal = popTicks(0);
        int[] fast = popTicks(1);
        expect("totem animation " + normal[0] + ", fast " + fast[0], normal[0] > 30 && Math.abs(fast[0] - normal[0] / 2) <= 1);
        expect("no totem animation", popTicks(2)[0] == 0);
        world.getServer().runCommand("item replace entity @p weapon.mainhand with totem_of_undying");
        world.getServer().runCommand("item replace entity @p weapon.offhand with shield");
        context.waitTicks(20);
        context.takeScreenshot("styles-size-normal");
        context.runOnClient(mc -> {
            Config c = Config.get();
            c.textureTotemSize = 2;
            c.textureSmallShield = true;
            c.textureCrosshairSize = 4;
            c.textureStillFire = true;
        });
        context.waitTicks(5);
        context.takeScreenshot("styles-size-small");
        expect("still fire waits for apply", context.computeOnClient(mc -> Styles.pending()));
        context.runOnClient(mc -> Styles.apply());
        loaded();
        expect("fire is one square", square("textures/block/fire_0.png") && square("textures/block/fire_1.png"));
        world.getServer().runCommand("item replace entity @p weapon.mainhand with diamond_sword[enchantment_glint_override=true]");
        context.waitTicks(10);
        expect("glint", context.computeOnClient(mc -> mc.player.getMainHandItem().hasFoil()));
        expect("no glint", context.computeOnClient(mc -> {
            Config.get().textureNoGlint = true;
            return !mc.player.getMainHandItem().hasFoil();
        }));
        for (boolean off : new boolean[] {false, true}) {
            expect("explosion cloud, switched off: " + off, off == context.computeOnClient(mc -> {
                Config.get().textureNoExplosions = off;
                return mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.EXPLOSION, mc.player.getX(), mc.player.getY(), mc.player.getZ(), 0, 0, 0) == null;
            }));
        }
        menu("STYLE_OPTIONS", null, "styles-options");
        context.runOnClient(mc -> {
            mc.setScreen(null);
            Config.resetModule("texture");
            Styles.apply();
        });
        loaded();
        expect("fire moves again", !square("textures/block/fire_0.png"));
    }

    /** How long the animation is there. */
    private int[] popTicks(int kind) {
        context.runOnClient(mc -> {
            Config.get().textureTotemPop = kind;
            mc.gameRenderer.displayItemActivation(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
        });
        int n = 0;
        while (n < 100 && context.computeOnClient(mc -> {
            try {
                var effects = net.minecraft.client.renderer.GameRenderer.class.getDeclaredField("screenEffectRenderer");
                effects.setAccessible(true);
                var item = net.minecraft.client.renderer.ScreenEffectRenderer.class.getDeclaredField("itemActivationItem");
                item.setAccessible(true);
                return item.get(effects.get(mc.gameRenderer)) != null;
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        })) {
            context.waitTick();
            n++;
        }
        return new int[] {n};
    }

    private boolean square(String path) {
        try {
            BufferedImage img = ImageIO.read(new java.io.ByteArrayInputStream(read(path)));
            return img.getWidth() == img.getHeight();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** A code with shared textures, from a website of our own; then the way back. */
    private void codes() throws IOException {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 256; i++) {
            img.setRGB(i % 16, i / 16, 0xFF00FF00);
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bytes);
        String png = java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
        String folder = "assets/minecraft/textures/";
        String answer = "{\"groups\":[{\"categories\":[\"ender_pearl\",\"netherite_helmet\"],\"files\":{\"" + folder + "item/ender_pearl.png\":\"" + png
                + "\",\"" + folder + "item/netherite_helmet.png\":\"" + png + "\",\"" + folder + "../../../../evil.png\":\"" + png + "\"}},"
                + "{\"categories\":[\"ape_extras\"],\"files\":{\"" + folder + "ape/items/bow.png\":\"" + png + "\",\"" + folder + "ape/items/../up.png\":\"" + png + "\"}}]}";
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/looks/abcdef123", e -> {
            byte[] b = answer.getBytes(StandardCharsets.UTF_8);
            e.sendResponseHeaders(200, b.length);
            e.getResponseBody().write(b);
            e.close();
        });
        server.start();
        Path pack = context.computeOnClient(mc -> mc.getResourcePackDirectory().resolve("Shared look abcdef123.zip"));
        try {
            site("http://127.0.0.1:" + server.getAddress().getPort() + "/");
            choose(StyleCategory.CRYSTAL, "color:frost");
            String clean = AwerialCodes.READY_MADE.get("Clean Crystal PvP");
            use("nonsense");
            expect("no code: " + AwerialCodes.status(), AwerialCodes.status().contains("no code") && !AwerialCodes.canGoBack());
            use(clean + "~abcdef123");
            loaded();
            LoggerFactory.getLogger("style-test").info("code: {}", AwerialCodes.status());
            expect("shared pearl", pixel("textures/item/ender_pearl.png")[1] == 255 && pixel("textures/item/ender_pearl.png")[0] == 0);
            expect("painted bow", pixel("textures/item/bow.png")[1] == 255);
            expect("options", context.computeOnClient(mc -> {
                Config c = Config.get();
                return c.textureTotemSize == 1 && c.textureSmallGapples && c.textureSmallPearls && c.textureSmallShield && c.textureNoExplosions
                        && c.lowFireEnabled && c.textureCrosshairSize == 2 && c.shieldStatusEnabled && c.shieldStatusDisabled
                        && !c.styles.containsKey("crystal");
            }));
            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(pack.toFile())) {
                List<String> names = zip.stream().map(ZipEntry::getName).toList();
                expect("only what is known: " + names, names.equals(List.of("pack.mcmeta", folder + "item/bow.png", folder + "item/ender_pearl.png", folder + "item/netherite_helmet.png")));
            }
            menu("STYLE_CODES", null, "styles-codes");
            context.runOnClient(mc -> {
                mc.setScreen(null);
                AwerialCodes.goBack();
            });
            loaded();
            expect("back to before", context.computeOnClient(mc -> Config.get().styles.equals(java.util.Map.of("crystal", "color:frost"))
                    && !Config.get().textureSmallGapples && !Config.get().lowFireEnabled && !AwerialCodes.canGoBack()));
            use(AwerialCodes.READY_MADE.get("Neon"));
            loaded();
            context.takeScreenshot("styles-neon"); // the crosshair too
            expect("neon", context.computeOnClient(mc -> Config.get().styles.get("obsidian").equals("color:neon") && StylePack.hasSprite(Identifier.withDefaultNamespace("hud/crosshair"))));
            context.runOnClient(mc -> AwerialCodes.goBack());
            loaded();
            choose(StyleCategory.CRYSTAL, "");
            context.runOnClient(mc -> Styles.apply()); // or it happens during a later test
            loaded();
        } finally {
            server.stop(0);
            site("https://awerial.awerial.workers.dev/api/");
            try (var files = Files.list(pack.getParent())) {
                for (Path p : files.filter(p -> p.getFileName().toString().startsWith("Shared look ")).toList()) {
                    Files.deleteIfExists(p);
                }
            }
        }
    }

    private void use(String code) {
        int before = context.computeOnClient(mc -> {
            AwerialCodes.use(code);
            return AwerialCodes.version();
        });
        if (code.startsWith("APE")) {
            context.waitFor(mc -> AwerialCodes.version() > before || AwerialCodes.status().contains("Nothing"), 1200);
        }
    }

    private void site(String url) {
        context.runOnClient(mc -> {
            try {
                var f = AwerialCodes.class.getDeclaredField("site");
                f.setAccessible(true);
                f.set(null, url);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private void choose(StyleCategory c, String style) {
        context.runOnClient(mc -> Styles.choose(c, style));
    }

    private void loaded() {
        context.waitFor(mc -> mc.getOverlay() == null, 1200);
        context.waitTicks(10);
    }

    private byte[] read(String path) {
        return context.computeOnClient(mc -> {
            try (InputStream in = mc.getResourceManager().open(Identifier.withDefaultNamespace(path))) {
                return in.readAllBytes();
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        });
    }

    private int[] pixel(String path) {
        try {
            int p = ImageIO.read(new java.io.ByteArrayInputStream(read(path))).getRGB(5, 5);
            return new int[] {p >> 16 & 255, p >> 8 & 255, p & 255};
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Opens the menu on a page; which one it opens on is private. */
    private void menu(String page, StyleCategory category, String name) {
        context.runOnClient(mc -> {
            try {
                var f = MenuScreen.class.getDeclaredField("lastPage");
                f.setAccessible(true);
                for (Object o : f.getType().getEnumConstants()) {
                    if (o.toString().equals(page)) {
                        f.set(null, o);
                    }
                }
                if (category != null) {
                    var c = MenuScreen.class.getDeclaredField("styleCategory");
                    c.setAccessible(true);
                    c.set(null, category);
                }
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        context.setScreen(MenuScreen::new);
        context.waitTicks(60);
        context.takeScreenshot(name);
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
        }
    }
}
