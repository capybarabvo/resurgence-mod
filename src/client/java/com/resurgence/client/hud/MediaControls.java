package com.resurgence.client.hud;

import com.resurgence.client.Config;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;

/**
 * Mouse input of the Media Player card. The HUD can only be clicked while the cursor is free, so the
 * buttons and the progress bar work while the chat is open. Also holds the card's layout, so what is
 * drawn and what can be clicked always match.
 */
public final class MediaControls {
    private MediaControls() {}

    static final int BUTTON = 14;
    private static final int BUTTON_GAP = 6;

    private static int mouseX = -1;
    private static int mouseY = -1;
    /** The track being scrubbed (mouse button held on the bar), or null. */
    private static MediaPlayer.Track scrubbing;

    // ------------------------------------------------------------------ layout

    static int height(Config cfg) {
        return cfg.mediaProgress ? 52 : 46;
    }

    /** Left edge of button i (0 = previous, 1 = play / pause, 2 = next). */
    static int buttonX(int x, int w, int i) {
        return x + (w - BUTTON * 3 - BUTTON_GAP * 2) / 2 + i * (BUTTON + BUTTON_GAP);
    }

    static int buttonY(int y, Config cfg) {
        return y + (cfg.mediaProgress ? 35 : 29);
    }

    static int barX(int x) {
        return x + 6;
    }

    static int barWidth(Config cfg) {
        return cfg.mediaWidth - 12;
    }

    static int barY(int y) {
        return y + 30;
    }

    // ------------------------------------------------------------------ state for drawing

    /** True while the card can be clicked. */
    static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.screen instanceof ChatScreen && !mc.options.hideGui;
    }

    static boolean overButton(int x, int y, int i, Config cfg) {
        return active() && inside(mouseX, mouseY, buttonX(x, cfg.mediaWidth, i), buttonY(y, cfg), BUTTON, BUTTON);
    }

    static boolean overBar(int x, int y, Config cfg) {
        return active() && cfg.mediaProgress
                && inside(mouseX, mouseY, barX(x), barY(y) - 3, barWidth(cfg), 8);
    }

    static boolean isScrubbing(MediaPlayer.Track t) {
        return scrubbing != null && t != null && sameMedia(scrubbing, t);
    }

    /** Where the mouse is along the bar, 0..1. */
    static float mouseFraction(int x, Config cfg) {
        return Math.max(0f, Math.min(1f, (mouseX - barX(x)) / (float) barWidth(cfg)));
    }

    // ------------------------------------------------------------------ input

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) {
                return;
            }
            scrubbing = null;
            mouseX = -1;
            mouseY = -1;
            ScreenEvents.afterRender(screen).register((s, g, mx, my, delta) -> {
                mouseX = mx;
                mouseY = my;
            });
            ScreenMouseEvents.allowMouseClick(screen).register(
                    (s, event) -> event.button() != 0 || !press((int) event.x(), (int) event.y()));
            ScreenMouseEvents.allowMouseRelease(screen).register(
                    (s, event) -> event.button() != 0 || !release((int) event.x()));
            ScreenEvents.remove(screen).register(s -> scrubbing = null);
        });
    }

    /** Returns true when the click belonged to the card. */
    private static boolean press(int mx, int my) {
        Config cfg = Config.get();
        MediaPlayer.Track t = MediaPlayer.current();
        if (!cfg.mediaEnabled || t == null || !active()) {
            return false;
        }
        mouseX = mx;
        mouseY = my;
        int x = cfg.mediaX;
        int y = cfg.mediaY;
        if (overButton(x, y, 0, cfg)) {
            if (t.can(MediaPlayer.CAN_PREVIOUS)) {
                MediaPlayer.previous();
            }
            return true;
        }
        if (overButton(x, y, 1, cfg)) {
            if (t.can(MediaPlayer.CAN_TOGGLE)) {
                MediaPlayer.playPause();
            }
            return true;
        }
        if (overButton(x, y, 2, cfg)) {
            if (t.can(MediaPlayer.CAN_NEXT)) {
                MediaPlayer.next();
            }
            return true;
        }
        if (overBar(x, y, cfg) && t.seekable()) {
            scrubbing = t;
            return true;
        }
        return false;
    }

    /** The seek happens when the button is let go, so dragging does not flood the player. */
    private static boolean release(int mx) {
        MediaPlayer.Track from = scrubbing;
        if (from == null) {
            return false;
        }
        scrubbing = null;
        mouseX = mx;
        MediaPlayer.Track t = MediaPlayer.current();
        if (t != null && sameMedia(from, t) && t.seekable()) {
            Config cfg = Config.get();
            MediaPlayer.seek(mouseFraction(cfg.mediaX, cfg) * t.len());
        }
        return true;
    }

    private static boolean sameMedia(MediaPlayer.Track a, MediaPlayer.Track b) {
        return a.title().equals(b.title()) && a.artist().equals(b.artist());
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
