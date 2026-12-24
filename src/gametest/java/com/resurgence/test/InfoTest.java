package com.resurgence.test;

import com.resurgence.client.Config;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.hud.InfoHud;
import com.resurgence.client.modules.Combo;
import com.resurgence.client.modules.Motion;
import com.resurgence.client.ui.HudEditScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The information modules in a real fight and on a real walk: what they show must match what happened. */
final class InfoTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final List<String> problems = new ArrayList<>();

    private InfoTest(ClientGameTestContext context, TestSingleplayerContext world) {
        this.context = context;
        this.world = world;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        InfoTest t = new InfoTest(context, world);
        t.all();
        LoggerFactory.getLogger("info-test").info("INFO CHECKED, {} problems", t.problems.size());
        if (!t.problems.isEmpty()) {
            throw new AssertionError(String.join("\n", t.problems));
        }
    }

    private void all() {
        config(c -> {
            c.fpsEnabled = c.cpsEnabled = c.invHudEnabled = c.potionHudEnabled = c.armorHudEnabled = false;
            c.totemEnabled = c.comboEnabled = c.coordsEnabled = c.keysEnabled = c.pingEnabled = true;
            c.directionEnabled = c.speedEnabled = c.clockEnabled = c.sessionEnabled = c.chatTimestampsEnabled = true;
        });
        commands("effect clear @a", "clear @a", "gamemode creative @a", "time set noon", "tp @a 1008.5 170 1003.5 0 0");
        context.waitTicks(60); // the chunks must be there before anything is built in them
        commands("fill 1000 150 1000 1016 150 1030 stone", "fill 1000 151 1000 1016 158 1030 air",
                "tp @a 1008.5 151 1003.5 0 0", "effect give @a night_vision infinite 0 true");
        context.waitTicks(20); // on the ground before a fall can hurt
        commands("gamemode survival @a");
        context.waitTicks(20);

        // ---- values while standing still
        expectText(Hud.Module.TOTEMS, "0");
        commands("give @a totem_of_undying", "give @a totem_of_undying", "item replace entity @a weapon.offhand with totem_of_undying");
        context.waitTicks(10);
        expectText(Hud.Module.TOTEMS, "3");
        expectText(Hud.Module.COORDS, "value=1008,", "value=151,", "value=1003,");
        expectText(Hud.Module.SPEED, "value=0.0 m/s");
        expectText(Hud.Module.PING, " ms,");
        expectText(Hud.Module.SESSION, "value=0:0");
        config(c -> {
            c.directionStyle = 1;
            c.directionDegrees = c.coordsOther = c.coordsBiome = c.coordsDecimals = true;
            c.clockSource = 1;
        });
        context.waitTicks(2);
        expectText(Hud.Module.DIRECTION, "South 180\u00b0");
        expectText(Hud.Module.COORDS, "value=1008.5,", "label=Nether, value=126 125", "label=Biome");
        expectText(Hud.Module.CLOCK, "value=12:0");
        context.runOnClient(mc -> mc.getToastManager().clear());
        context.takeScreenshot("info-other-options");

        // ---- walking
        config(c -> {
            c.directionStyle = 0;
            c.coordsOther = c.coordsBiome = c.coordsDecimals = false;
            c.clockSource = 0;
        });
        context.getInput().holdKey(o -> o.keyUp);
        context.waitTicks(25);
        double speed = context.computeOnClient(mc -> Motion.speed(false));
        context.runOnClient(mc -> mc.player.setYRot(-60));
        context.waitTicks(1);
        context.takeScreenshot("info-walking");
        context.getInput().releaseKey(o -> o.keyUp);
        expect("Speed " + speed, speed > 4.2 && speed < 4.45); // 4.317 is the walking speed of the game

        // ---- a fight
        commands("tp @a 1008.5 151 1003.5 0 0", "summon husk 1008.5 151 1006 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:500f,"
                + "attributes:[{id:\"max_health\",base:500},{id:\"knockback_resistance\",base:1}]}");
        context.waitTicks(10);
        for (int i = 0; i < 3; i++) {
            context.getInput().pressKey(o -> o.keyAttack);
            context.waitTicks(3);
            context.getInput().pressKey(o -> o.keyAttack); // too early: it cannot be hurt again yet
            context.waitTicks(12);
        }
        expectCombo("three hits", 3);
        context.takeScreenshot("info-combo");
        commands("damage @p 1 fall");
        context.waitTicks(15);
        expectCombo("fall damage", 3);
        commands("damage @p 1 mob_attack by @e[type=husk,limit=1]");
        context.waitTicks(5);
        expectCombo("hit back", 0);
        commands("kill @e[type=husk]");

        // ---- chat
        context.runOnClient(mc -> mc.gui.getChat().clearMessages(true));
        commands("say hello");
        context.waitTicks(5);
        context.takeScreenshot("info-chat");

        // ---- moving the boxes
        context.setScreen(HudEditScreen::new);
        context.waitTicks(5);
        context.takeScreenshot("info-editor");
        context.setScreen(() -> null);
        context.runOnClient(mc -> {
            for (Hud.Module m : List.of(Hud.Module.TOTEMS, Hud.Module.KEYSTROKES, Hud.Module.DIRECTION, Hud.Module.SESSION)) {
                Hud.setPos(m, 30, 40);
                expect(m + " moved", Hud.getX(m) == 30 && Hud.getY(m) == 40);
            }
            Config.resetPositions();
            for (String m : List.of("totem", "combo", "coords", "keys", "ping", "direction", "speed", "clock", "session", "chatTimestamps")) {
                Config.resetModule(m);
            }
        });
        context.waitTicks(2);
        context.takeScreenshot("info-all-off");
    }

    // ------------------------------------------------------------------ helpers

    private void expectCombo(String when, int hits) {
        int shown = context.computeOnClient(mc -> Combo.count());
        expect("Combo after " + when + ": " + shown, shown == hits);
    }

    private void expectText(Hud.Module m, String... parts) {
        String shown = context.computeOnClient(mc -> text(m));
        LoggerFactory.getLogger("info-test").info("{}: {}", m, shown);
        for (String p : parts) {
            expect(m + " shows " + shown + " instead of " + p, shown.contains(p));
        }
    }

    private static String text(Hud.Module m) {
        try {
            var f = m == Hud.Module.TOTEMS ? InfoHud.class.getDeclaredMethod("totemText")
                    : InfoHud.class.getDeclaredMethod("lines", Hud.Module.class);
            f.setAccessible(true);
            return String.valueOf(m == Hud.Module.TOTEMS ? f.invoke(null) : f.invoke(null, m));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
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
}
