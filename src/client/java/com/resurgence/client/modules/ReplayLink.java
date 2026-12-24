package com.resurgence.client.modules;

import com.resurgence.ResurgenceClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;

/**
 * Buttons and keys for Flashback by Moulberry (https://modrinth.com/mod/flashback), if it is in the mods folder too. Nothing of
 * it is part of this mod: its public methods are looked up by name. If another version has changed them, the page says so and
 * the rest of the game goes on.
 */
public final class ReplayLink {
    private ReplayLink() {}

    public enum State { MISSING, BROKEN, NO_WORLD, READY, RECORDING, PAUSED, REPLAY }

    /** A switch of Flashback's own settings. */
    public enum Switch {
        AUTO_START("automaticallyStart"), AUTO_FINISH("automaticallyFinish"), QUICK_SAVE("quicksave"), TOASTS("showRecordingToasts");

        private final String field;

        Switch(String field) {
            this.field = field;
        }
    }

    public static final URI PAGE = URI.create("https://modrinth.com/mod/flashback");

    private static final Logger LOGGER = LoggerFactory.getLogger(ResurgenceClient.MOD_ID + "/replays");
    private static final String MAIN = "com.moulberry.flashback.Flashback";
    private static final String REPLAYS = "com.moulberry.flashback.screen.select_replay.SelectReplayScreen";
    private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("flashback");
    private static boolean broken;

    private interface Call<T> {
        T run() throws ReflectiveOperationException;
    }

    /** The first thing that goes wrong switches the link off, so that it cannot do so in every frame. */
    private static <T> T attempt(Call<T> call, T otherwise) {
        if (!INSTALLED || broken) {
            return otherwise;
        }
        try {
            return call.run();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            broken = true;
            LOGGER.error("This version of Flashback cannot be controlled from the menu", e);
            return otherwise;
        }
    }

    private static Object recorder() throws ReflectiveOperationException {
        return Class.forName(MAIN).getField("RECORDER").get(null);
    }

    private static Object call(String method) throws ReflectiveOperationException {
        return Class.forName(MAIN).getMethod(method).invoke(null);
    }

    public static State state() {
        State s = attempt(() -> {
            if ((boolean) call("isInReplay")) {
                return State.REPLAY;
            }
            Object recorder = recorder();
            if (recorder != null) {
                return (boolean) recorder.getClass().getMethod("isPaused").invoke(recorder) ? State.PAUSED : State.RECORDING;
            }
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null || mc.player == null ? State.NO_WORLD : State.READY;
        }, null);
        return s != null ? s : INSTALLED ? State.BROKEN : State.MISSING;
    }

    public static boolean recording() {
        State s = state();
        return s == State.RECORDING || s == State.PAUSED;
    }

    /** Starts, or ends and keeps it: Flashback asks for a name, unless its quick save is on. */
    public static void toggle() {
        State s = state();
        if (s == State.READY) {
            attempt(() -> call("startRecordingReplay"), null);
        } else if (s == State.RECORDING || s == State.PAUSED) {
            attempt(() -> call("finishRecordingReplay"), null);
        }
    }

    public static void togglePause() {
        if (recording()) {
            boolean pause = state() == State.RECORDING;
            attempt(() -> Class.forName(MAIN).getMethod("pauseRecordingReplay", boolean.class).invoke(null, pause), null);
        }
    }

    /** Ends the recording and deletes it. */
    public static void discard() {
        if (recording()) {
            attempt(() -> call("cancelRecordingReplay"), null);
        }
    }

    /** The list with all recordings. */
    public static void openReplays(Screen parent) {
        Screen list = attempt(() -> (Screen) Class.forName(REPLAYS).getConstructor(Screen.class).newInstance(parent), null);
        if (list != null) {
            Minecraft.getInstance().setScreen(list);
        }
    }

    public static void openSettings(Screen parent) {
        Screen settings = attempt(() -> (Screen) Class.forName(MAIN).getMethod("createConfigScreen", Screen.class).invoke(null, parent), null);
        if (settings != null) {
            Minecraft.getInstance().setScreen(settings);
        }
    }

    private static Object settings() throws ReflectiveOperationException {
        Object config = call("getConfig");
        return config.getClass().getField("recordingControls").get(config);
    }

    public static boolean get(Switch s) {
        return attempt(() -> {
            Object settings = settings();
            return settings.getClass().getField(s.field).getBoolean(settings);
        }, false);
    }

    public static void set(Switch s, boolean on) {
        attempt(() -> {
            Object settings = settings();
            settings.getClass().getField(s.field).setBoolean(settings, on);
            Object config = call("getConfig");
            return config.getClass().getMethod("delayedSaveToDefaultFolder").invoke(config);
        }, null);
    }
}
