package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.Keybinds;
import com.resurgence.client.account.Accounts;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.modules.TournamentMode;
import com.resurgence.client.ui.MenuScreen;
import com.resurgence.client.ui.TitleMenu;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/** Streamer and Tournament Mode in a world, then the main screen and the accounts outside of it. */
final class ModesTest {
    private final ClientGameTestContext context;
    private final List<String> problems = new ArrayList<>();

    private ModesTest(ClientGameTestContext context) {
        this.context = context;
    }

    static void inWorld(ClientGameTestContext context, TestSingleplayerContext world) {
        ModesTest t = new ModesTest(context);
        t.modes(world);
        t.end("MODES");
    }

    /** After the world was closed. */
    static void outside(ClientGameTestContext context) {
        ModesTest t = new ModesTest(context);
        t.title();
        t.accounts();
        t.end("TITLE");
    }

    private void end(String name) {
        LoggerFactory.getLogger("modes-test").info("{} CHECKED, {} problems", name, problems.size());
        if (!problems.isEmpty()) {
            throw new AssertionError(String.join("\n", problems));
        }
    }

    // ------------------------------------------------------------------ in a world

    private void modes(TestSingleplayerContext world) {
        String name = context.computeOnClient(mc -> mc.getUser().getName());
        try {
            context.runOnClient(mc -> {
                mc.setScreen(null);
                mc.options.hideGui = false;
                Config.get().coordsEnabled = true;
            });
            int plain = context.computeOnClient(mc -> mc.font.width("Player"));
            expect("untouched while it is off", context.computeOnClient(mc -> mc.font.width(name)) != plain || name.equals("Player"));
            set(c -> {
                c.streamerEnabled = true;
                c.streamerAlias = "Streamer";
                StreamerMode.refresh();
            });
            expect("the name is measured as the other one",
                    context.computeOnClient(mc -> mc.font.width(name) == mc.font.width("Streamer") && StreamerMode.replace("<" + name + "> hi").equals("<Streamer> hi")));
            expect("also in text with styles", context.computeOnClient(mc -> {
                StringBuilder s = new StringBuilder();
                StreamerMode.replace(Component.literal("a ").append(Component.literal(name).withStyle(net.minecraft.ChatFormatting.RED)).getVisualOrderText())
                        .accept((i, style, code) -> {
                            s.appendCodePoint(code);
                            return true;
                        });
                return s.toString().equals("a Streamer");
            }));
            expect("no coordinates in F3", context.computeOnClient(Minecraft::showOnlyReducedInfo));
            world.getServer().runCommand("say hello " + name);
            context.runOnClient(mc -> mc.gui.getChat().addMessage(Component.literal(name + " wrote this")));
            context.waitTicks(5);
            context.takeScreenshot("streamer-chat");
            set(c -> c.streamerEnabled = false);
            expect("coordinates again", !context.computeOnClient(Minecraft::showOnlyReducedInfo));

            set(c -> {
                c.hitboxEnabled = true;
                c.fullbrightEnabled = false;
                c.zoomEnabled = true;
                c.localTime = 1;
                c.localHour = 0;
                TournamentMode.allow("zoom", true);
                TournamentMode.set(true);
            });
            expect("hitboxes wait, zoom may stay", context.computeOnClient(mc -> !Config.get().hitboxEnabled && Config.get().zoomEnabled));
            expect("brings Streamer Mode along", StreamerMode.active());
            set(c -> c.fullbrightEnabled = true);
            context.waitTicks(3);
            expect("nothing is switched on meanwhile", !Config.get().fullbrightEnabled);
            expect("no time of its own", context.computeOnClient(mc -> mc.level.getDayTime() == mc.level.getLevelData().getDayTime()));
            String report = context.computeOnClient(mc -> TournamentMode.report());
            expect("the report: " + report, report.contains("Custom Hitboxes: paused") && report.contains("Zoom: ON") && report.contains("fabric-api") && !report.contains(name));
            for (String page : new String[] {"STREAMER", "TOURNAMENT"}) {
                open(page);
                context.takeScreenshot("menu-" + page.toLowerCase(java.util.Locale.ROOT));
            }
            set(c -> TournamentMode.set(false));
            expect("everything is back", context.computeOnClient(mc -> Config.get().hitboxEnabled && Config.get().fullbrightEnabled
                    && Config.get().zoomEnabled && Config.get().tournamentPaused.isEmpty()));
        } finally {
            set(c -> {
                Config d = new Config();
                c.streamerEnabled = c.tournamentEnabled = c.hitboxEnabled = c.fullbrightEnabled = c.zoomEnabled = c.coordsEnabled = false;
                c.streamerAlias = d.streamerAlias;
                c.localTime = 0;
                c.localHour = d.localHour;
                c.tournamentAllowed.clear();
                c.tournamentPaused.clear();
                StreamerMode.refresh();
            });
            context.runOnClient(mc -> mc.setScreen(null));
        }
    }

    // ------------------------------------------------------------------ the main screen

    private void title() {
        context.waitForScreen(TitleScreen.class);
        expect("the main screen of the game unless you want another", context.computeOnClient(mc -> mc.screen.getClass() == TitleScreen.class));
        context.waitTicks(5);
        context.takeScreenshot("title-minecraft");
        context.getInput().pressKey(Keybinds.OPEN);
        context.waitTick();
        expect("the key of the menu works there", context.computeOnClient(mc -> mc.screen instanceof MenuScreen));
        context.runOnClient(mc -> mc.screen.onClose());
        expect("and back", context.computeOnClient(mc -> mc.screen.getClass() == TitleScreen.class));
        set(c -> c.titleResurgence = true);
        context.setScreen(TitleScreen::new);
        expect("the main screen is ours", context.computeOnClient(mc -> mc.screen instanceof TitleMenu));
        context.waitTicks(15);
        context.takeScreenshot("title-default");
        buttons();
        column();
        String first = splash();
        context.setScreen(TitleScreen::new);
        context.waitTicks(2);
        expect("splash texts of ours, and another one each time: " + first + ", " + splash(),
                TitleMenu.SPLASHES.contains(first) && TitleMenu.SPLASHES.contains(splash()) && !first.equals(splash()));
        for (String splash : TitleMenu.SPLASHES) { // the long one has to fit too
            context.runOnClient(mc -> reflect(() -> {
                splashField().set(mc.screen, new TitleMenu.Splash(splash));
                return null;
            }));
            context.waitTicks(2);
            context.takeScreenshot("title-splash-" + TitleMenu.SPLASHES.indexOf(splash));
        }

        int[] size = context.computeOnClient(mc -> new int[] {mc.getWindow().getScreenWidth(), mc.getWindow().getScreenHeight()});
        context.getInput().resizeWindow(854, 480);
        context.waitTicks(5);
        context.takeScreenshot("title-small");
        buttons();
        context.getInput().resizeWindow(size[0], size[1]);
        context.waitTicks(3);

        backgrounds();
        modMenu();

        context.clickScreenButton("menu.singleplayer");
        expect("the buttons still do their work", context.computeOnClient(mc -> !(mc.screen instanceof TitleScreen)));
        set(c -> c.titleResurgence = false);
        context.setScreen(TitleScreen::new);
        expect("back to the one of the game", context.computeOnClient(mc -> mc.screen.getClass() == TitleScreen.class));
    }

    /** One column in the middle, whoever added the button; yours comes after the options. */
    private void column() {
        List<String> names = context.computeOnClient(mc -> mc.screen.children().stream().filter(e -> e instanceof AbstractWidget w && w.getWidth() == 160
                && Math.abs(w.getX() * 2 + 160 - mc.screen.width) <= 1).map(e -> (AbstractWidget) e)
                .sorted(java.util.Comparator.comparingInt(AbstractWidget::getY)).map(w -> w.getMessage().getString()).toList());
        expect("the column: " + names, names.size() >= 5 && names.getFirst().equals("Singleplayer") && names.getLast().equals("Quit Game")
                && names.indexOf("Resurgence") == names.indexOf("Options...") + 1);
    }

    private static <T> T reflect(Callable<T> work) {
        try {
            return work.call();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static Field splashField() {
        try {
            Field f = TitleScreen.class.getDeclaredField("splash");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private String splash() {
        return context.computeOnClient(mc -> reflect(() -> {
            Field f = SplashRenderer.class.getDeclaredField("splash");
            f.setAccessible(true);
            return ((Component) f.get(splashField().get(mc.screen))).getString();
        }));
    }

    private void backgrounds() {
        try {
            set(c -> {
                c.titleColor = 0xFFFF7A3C;
                c.titleSparks = c.titlePlayer = false;
            });
            context.setScreen(TitleScreen::new);
            context.waitTicks(5);
            context.takeScreenshot("title-own");
            expect("without the character", context.computeOnClient(mc -> mc.screen.children().stream()
                    .noneMatch(e -> e instanceof net.minecraft.client.gui.components.PlayerSkinWidget)));
            set(c -> c.titleBackground = "minecraft");
            context.waitTicks(3);
            context.takeScreenshot("title-panorama");
            set(c -> c.titleBackground = "aurora");
            context.waitTicks(5);
            context.takeScreenshot("title-aurora");
            // a picture of one color, which nothing else has
            Path file = Files.createTempFile("resurgence-title", ".png");
            BufferedImage img = new BufferedImage(640, 200, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < 200; y++) {
                for (int x = 0; x < 640; x++) {
                    img.setRGB(x, y, 0xC02080);
                }
            }
            ImageIO.write(img, "png", file.toFile());
            set(c -> TitleMenu.choose('"' + file.toString() + '"'));
            context.waitFor(mc -> TitleMenu.status().equals(file.getFileName().toString()), 400);
            context.waitTicks(5);
            expect("your picture up to the corners", corner("title-picture", 0xC02080));
            set(c -> c.titleDim = 50);
            context.waitTicks(2);
            expect("darker", corner("title-picture-dark", 0x601040));
            context.clickScreenButton("menu.options");
            context.waitTicks(5);
            context.takeScreenshot("title-picture-options");
            expect("behind the other screens too", context.computeOnClient(mc -> !(mc.screen instanceof TitleScreen)));
            context.setScreen(TitleScreen::new);
            set(c -> {
                c.titleDim = 0;
                TitleMenu.choose("C:/there/is/no/such.png");
            });
            context.waitFor(mc -> !TitleMenu.status().startsWith("Loading"), 400);
            context.waitTicks(3);
            expect("the panorama when the file is gone", !corner("title-missing", 0x000000));
            Files.delete(file);
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            set(c -> {
                Config.resetModule("title");
                c.titleResurgence = true;
            });
        }
    }

    /** Whether the four corners have this color. */
    private boolean corner(String name, int rgb) {
        try (var in = Files.newInputStream(context.takeScreenshot(name))) {
            BufferedImage img = ImageIO.read(in);
            int w = img.getWidth() - 3, h = img.getHeight() / 2;
            for (int[] at : new int[][] {{2, 2}, {w, 2}, {2, h}, {w, h}}) {
                int p = img.getRGB(at[0], at[1]);
                if (Math.abs((p >> 16 & 255) - (rgb >> 16 & 255)) + Math.abs((p >> 8 & 255) - (rgb >> 8 & 255)) + Math.abs((p & 255) - (rgb & 255)) > 9) {
                    return false;
                }
            }
            return true;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private void modMenu() {
        boolean button = context.computeOnClient(mc -> mc.screen.children().stream().anyMatch(e -> e instanceof AbstractWidget w
                && w.getClass().getName().startsWith("com.terraformersmc.modmenu")));
        expect("the button of Mod Menu", button == FabricLoader.getInstance().isModLoaded("modmenu"));
        if (!button) {
            return;
        }
        // what its settings button does
        context.runOnClient(mc -> reflect(() -> {
            Screen before = mc.screen;
            Object entry = FabricLoader.getInstance().getEntrypointContainers("modmenu", Object.class).stream()
                    .filter(c -> c.getProvider().getMetadata().getId().equals("resurgence-client")).findFirst().orElseThrow().getEntrypoint();
            Object factory = entry.getClass().getMethod("getModConfigScreenFactory").invoke(entry);
            Method create = Class.forName("com.terraformersmc.modmenu.api.ConfigScreenFactory").getMethod("create", Screen.class);
            mc.setScreen((Screen) create.invoke(factory, before));
            expect("opens the menu", mc.screen instanceof MenuScreen);
            mc.screen.onClose();
            expect("and comes back", mc.screen == before);
            return null;
        }));
        context.waitTicks(3);
    }

    /** All of them inside the window, and none over another. */
    private void buttons() {
        String wrong = context.computeOnClient(mc -> {
            List<AbstractWidget> l = new ArrayList<>();
            mc.screen.children().forEach(c -> {
                if (c instanceof AbstractWidget w && w.visible) {
                    l.add(w);
                }
            });
            StringBuilder s = new StringBuilder(l.size() < 8 ? "only " + l.size() + " buttons" : "");
            for (int i = 0; i < l.size(); i++) {
                AbstractWidget a = l.get(i);
                if (a.getX() < 0 || a.getY() < 0 || a.getRight() > mc.screen.width || a.getBottom() > mc.screen.height) {
                    s.append(a.getMessage().getString()).append(" is outside; ");
                }
                for (int k = i + 1; k < l.size(); k++) {
                    AbstractWidget b = l.get(k);
                    if (a.getX() < b.getRight() && b.getX() < a.getRight() && a.getY() < b.getBottom() && b.getY() < a.getBottom()) {
                        s.append(a.getMessage().getString()).append(" is over ").append(b.getMessage().getString()).append("; ");
                    }
                }
            }
            return s.toString();
        });
        expect("buttons: " + wrong, wrong.isEmpty());
    }

    // ------------------------------------------------------------------ accounts

    private void accounts() {
        User before = context.computeOnClient(Minecraft::getUser);
        UUID id = UUID.fromString("00000000-0000-4000-8000-000000000001");
        try {
            context.runOnClient(mc -> apply(new User("Another_One", id, "0", Optional.empty(), Optional.empty())));
            context.waitTicks(5);
            expect("another account", context.computeOnClient(mc -> mc.getUser().getName().equals("Another_One") && mc.getGameProfile().id().equals(id)));
            expect("the one of the launcher stays in the list",
                    context.computeOnClient(mc -> Accounts.all().stream().anyMatch(a -> a.launcher() && !a.active() && a.name().equals(before.getName()))));
            open("ACCOUNTS");
            context.takeScreenshot("menu-accounts");
            // Nobody listens there: a test must not bother Microsoft, nor open the browser.
            Object real = hosts(null);
            try {
                context.runOnClient(mc -> Accounts.add());
                context.waitFor(mc -> !Accounts.busy(), 600);
                expect("no answer: " + Accounts.status(), Accounts.status().equals("No connection to the sign-in servers") && Accounts.waiting() == null);
            } finally {
                hosts(real);
            }
            context.runOnClient(mc -> mc.setScreen(null));
            context.waitForScreen(TitleScreen.class);
            // a world that is really entered with it
            try (TestSingleplayerContext world = context.worldBuilder().create()) {
                context.waitTicks(10);
                expect("the world knows the other name", context.computeOnClient(mc -> mc.player.getGameProfile().name().equals("Another_One")));
                expect("not while playing", context.computeOnClient(mc -> {
                    Accounts.use(before.getProfileId());
                    return mc.getUser().getName().equals("Another_One");
                }));
            }
            context.waitForScreen(TitleScreen.class);
            context.waitTicks(10);
            context.takeScreenshot("title-after-world");
            context.runOnClient(mc -> Accounts.use(before.getProfileId()));
            expect("back to the first", context.computeOnClient(mc -> mc.getUser() == before));
        } finally {
            context.runOnClient(mc -> apply(before));
        }
    }

    /** Puts other addresses for the sign-in (null: closed ones) and gives back the ones before. */
    private static Object hosts(Object other) {
        try {
            Field f = Accounts.class.getDeclaredField("hosts");
            f.setAccessible(true);
            Object before = f.get(null);
            if (other == null) {
                var c = f.getType().getDeclaredConstructor(String.class, String.class, String.class, String.class);
                c.setAccessible(true);
                String closed = "http://127.0.0.1:9";
                other = c.newInstance(closed, closed, closed, closed);
            }
            f.set(null, other);
            return before;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void apply(User user) {
        try {
            Method m = Accounts.class.getDeclaredMethod("apply", User.class);
            m.setAccessible(true);
            m.invoke(null, user);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** The page the menu opens at. */
    static void lastPage(String name) {
        try {
            Class<?> pages = Arrays.stream(MenuScreen.class.getDeclaredClasses()).filter(c -> c.getSimpleName().equals("Page")).findFirst().orElseThrow();
            Field f = MenuScreen.class.getDeclaredField("lastPage");
            f.setAccessible(true);
            Object page = Arrays.stream(pages.getEnumConstants()).filter(p -> p.toString().equals(name)).findFirst().orElseThrow();
            f.set(null, page);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private void open(String page) {
        context.runOnClient(mc -> {
            lastPage(page);
            Config.get().menuAnimation = false;
            mc.setScreen(new MenuScreen());
        });
        context.waitTicks(8);
    }

    private void set(Consumer<Config> change) {
        context.runOnClient(mc -> change.accept(Config.get()));
        context.waitTicks(1);
    }

    private void expect(String what, boolean ok) {
        if (!ok) {
            problems.add(what);
            LoggerFactory.getLogger("modes-test").warn("PROBLEM {}", what);
        }
    }
}
