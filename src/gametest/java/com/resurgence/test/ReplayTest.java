package com.resurgence.test;

import com.resurgence.client.modules.ReplayLink;
import com.resurgence.client.modules.ReplayLink.State;
import com.resurgence.client.modules.ReplayLink.Switch;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** The Flashback page: without the mod it says so; with it (-PflashbackJar) it really records. */
final class ReplayTest {
    private ReplayTest() {}

    static void run(ClientGameTestContext context) {
        context.setScreen(() -> null);
        context.waitTicks(2);
        boolean installed = FabricLoader.getInstance().isModLoaded("flashback");
        if (!installed) {
            check("missing", state(context) == State.MISSING);
            context.runOnClient(mc -> { // nothing of this may do anything
                ReplayLink.toggle();
                ReplayLink.togglePause();
                ReplayLink.discard();
                ReplayLink.openReplays(null);
                ReplayLink.set(Switch.QUICK_SAVE, true);
                check("no screen", mc.screen == null && !ReplayLink.get(Switch.QUICK_SAVE));
            });
            page(context);
            check("says what to do", labels(context).equals(List.of("Flashback is not installed")));
            context.takeScreenshot("replay-missing");
        } else {
            check("ready", state(context) == State.READY);
            boolean quick = context.computeOnClient(mc -> ReplayLink.get(Switch.QUICK_SAVE));
            context.runOnClient(mc -> ReplayLink.set(Switch.QUICK_SAVE, true));
            check("its own setting", context.computeOnClient(mc -> ReplayLink.get(Switch.QUICK_SAVE)));
            page(context);
            check("record", labels(context).contains("Record"));
            context.takeScreenshot("replay-ready");
            context.runOnClient(mc -> ReplayLink.toggle());
            context.waitTicks(20);
            check("recording", state(context) == State.RECORDING);
            check("the page follows", labels(context).contains("Stop and save") && !labels(context).contains("Record"));
            context.takeScreenshot("replay-recording");
            context.runOnClient(mc -> ReplayLink.togglePause());
            check("paused", state(context) == State.PAUSED);
            context.runOnClient(mc -> ReplayLink.togglePause());
            check("goes on", state(context) == State.RECORDING);
            context.runOnClient(mc -> ReplayLink.discard());
            check("thrown away", state(context) == State.READY);

            int before = replays(context);
            context.runOnClient(mc -> ReplayLink.toggle());
            context.waitTicks(40);
            context.runOnClient(mc -> ReplayLink.toggle());
            context.waitTicks(40);
            check("saved: " + before + " -> " + replays(context), replays(context) == before + 1);
            context.runOnClient(mc -> ReplayLink.set(Switch.QUICK_SAVE, quick));

            context.runOnClient(mc -> ReplayLink.openReplays(new MenuScreen()));
            context.waitTicks(20);
            check("the list opens", context.computeOnClient(mc -> mc.screen.getClass().getSimpleName().equals("SelectReplayScreen")));
            context.takeScreenshot("replay-list");
            context.runOnClient(mc -> mc.screen.onClose());
            context.waitTicks(2);
            check("and goes back", context.computeOnClient(mc -> mc.screen instanceof MenuScreen));
            context.runOnClient(mc -> ReplayLink.openSettings(mc.screen));
            context.waitTicks(5);
            check("the settings open", context.computeOnClient(mc -> mc.screen != null && !(mc.screen instanceof MenuScreen)));
            context.takeScreenshot("replay-settings");
        }
        context.setScreen(() -> null);
        context.waitTicks(2);
        LoggerFactory.getLogger("replay-test").info("REPLAYS CHECKED ({}), 0 problems", installed ? "with Flashback" : "without Flashback");
    }

    private static State state(ClientGameTestContext context) {
        return context.computeOnClient(mc -> ReplayLink.state());
    }

    private static int replays(ClientGameTestContext context) {
        return context.computeOnClient(mc -> {
            try {
                var dir = (java.nio.file.Path) Class.forName("com.moulberry.flashback.Flashback").getMethod("getReplayFolder").invoke(null);
                String[] files = dir.toFile().list((d, n) -> n.endsWith(".zip"));
                return files == null ? 0 : files.length;
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private static List<String> labels(ClientGameTestContext context) {
        return context.computeOnClient(mc -> {
            List<String> all = new ArrayList<>();
            for (Object p : ColorTest.placed(mc.screen)) {
                all.add((String) ColorTest.call(ColorTest.call(p, "e"), "label"));
            }
            return all;
        });
    }

    private static void page(ClientGameTestContext context) {
        ColorTest.page(context, "FLASHBACK");
    }

    private static void check(String what, boolean ok) {
        if (!ok) {
            throw new AssertionError("Replays: " + what);
        }
    }
}
