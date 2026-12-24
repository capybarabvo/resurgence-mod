package com.resurgence.client.modules;

import com.resurgence.client.Config;
import com.resurgence.client.cosmetics.Capes;
import com.resurgence.client.cosmetics.Cosmetics;
import com.resurgence.client.cosmetics.Looks;
import com.resurgence.client.hud.InfoHud;
import com.resurgence.client.hud.MediaPlayer;
import com.resurgence.client.ui.TitleMenu;
import com.resurgence.client.world.DeathEffects;
import com.resurgence.client.world.LocalWorld;
import com.resurgence.client.zoom.Zoom;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

import java.util.Locale;

/**
 * Every-tick work of the modules that have no HUD box of their own: Zoom, the window border and Auto GG.
 * Chat Timestamps lives in ChatTimestamps + the mixin.
 */
public final class Modules {
    private Modules() {}

    // Auto GG
    private static long tick = 0L;
    private static volatile long ggAtTick = -1L;
    private static long lastGgMs = 0L;
    private static final long GG_COOLDOWN_MS = 20_000L;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(Modules::onTick);
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                onGameMessage(message.getString());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ggAtTick = -1L;
            ReachDisplay.clear();
            Combo.clear();
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            Session.join();
            ShieldStatus.join();
        });
        Cosmetics.register();
        DeathEffects.register();
        ReachDisplay.register();
        Combo.register();
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> MediaPlayer.setActive(false));
    }

    private static void onTick(Minecraft mc) {
        tick++;
        MediaPlayer.setActive(Config.get().mediaEnabled); // starts / stops the background reader
        Zoom.tick(mc);
        WindowBorder.tick(mc);
        Motion.tick(mc.isPaused() ? null : mc.player);
        InfoHud.tick();
        ShieldImage.tick();
        TitleMenu.tickBackground();
        Cosmetics.tick(mc);
        Capes.tick(mc);
        Looks.tick(mc);
        StreamerMode.tick(mc);
        TournamentMode.tick();
        LocalWorld.tick(mc);
        tickAutoGg(mc);
    }

    // ------------------------------------------------------------------ Auto GG

    private static void onGameMessage(String raw) {
        Config cfg = Config.get();
        if (!cfg.autoGgEnabled || cfg.autoGgTriggers == null || ggAtTick >= 0L) {
            return;
        }
        if (System.currentTimeMillis() - lastGgMs < GG_COOLDOWN_MS) {
            return;
        }
        String text = raw.toLowerCase(Locale.ROOT);
        for (String t : cfg.autoGgTriggers) {
            if (t != null && !t.isBlank() && text.contains(t.toLowerCase(Locale.ROOT))) {
                ggAtTick = tick + Math.max(0, cfg.autoGgDelay) * 20L;
                return;
            }
        }
    }

    private static void tickAutoGg(Minecraft mc) {
        if (ggAtTick < 0L || tick < ggAtTick) {
            return;
        }
        ggAtTick = -1L;
        lastGgMs = System.currentTimeMillis();
        String msg = cleanMessage(Config.get().autoGgMessage);
        if (mc.player != null && !msg.isEmpty()) {
            mc.player.connection.sendChat(msg);
        }
    }

    /** One plain chat line: no control characters or section signs (servers kick for those), never a command, at most 256 characters. */
    static String cleanMessage(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c >= ' ' && c != '\u007f' && c != '\u00a7') {
                sb.append(c);
            }
        }
        String t = sb.toString().strip();
        while (t.startsWith("/")) {
            t = t.substring(1).stripLeading();
        }
        return t.length() > 256 ? t.substring(0, 256) : t;
    }
}
