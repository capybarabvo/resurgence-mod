package com.resurgence.client.hud;

import com.resurgence.client.Config;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;

/**
 * Mouse input of the Media Player card. The HUD can only be clicked while the cursor is free, so the
 * buttons and the progress bar work while the chat is open.
 */
public final class MediaControls {
    private MediaControls() {}

    /** What the player must accept for button i to work. */
    static final int[] CONTROL = {MediaPlayer.CAN_PREVIOUS, MediaPlayer.CAN_TOGGLE, MediaPlayer.CAN_NEXT};

    private static int mouseX = -1;
    private static int mouseY = -1;
    /** The track being scrubbed (mouse button held on the bar), or null. */
    private static MediaPlayer.Track scrubbing;

    // ------------------------------------------------------------------ state for drawing

    /** True while the card can be clicked. */
    static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.screen instanceof ChatScreen && !mc.options.hideGui;
    }

    static boolean overButton(int i, Config cfg) {
        MediaLayout l = MediaLayout.now();
        return active() && inside(localX(l), localY(l), l.buttonX(i), l.buttonY(), MediaLayout.BUTTON, MediaLayout.BUTTON);
    }

    static boolean overBar(Config cfg) {
        MediaLayout l = MediaLayout.now();
        return active() && cfg.mediaProgress && inside(localX(l), localY(l), l.barX(), l.barY() - 3, l.barW(), 8);
    }

    /** The mouse in the pixels of the card. */
    private static float localX(MediaLayout l) {
        return (mouseX - Hud.getX(Hud.Module.MEDIA)) / l.scale();
    }

    private static float localY(MediaLayout l) {
        return (mouseY - Hud.getY(Hud.Module.MEDIA)) / l.scale();
    }

    static boolean isScrubbing(MediaPlayer.Track t) {
        return scrubbing != null && t != null && sameMedia(scrubbing, t);
    }

    /** Where the mouse is along the bar, 0..1. */
    static float mouseFraction(Config cfg) {
        MediaLayout l = MediaLayout.now();
        return Math.max(0f, Math.min(1f, (localX(l) - l.barX()) / l.barW()));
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
        if (overButton(0, cfg)) {
            if (t.can(MediaPlayer.CAN_PREVIOUS)) {
                MediaPlayer.previous();
            }
            return true;
        }
        if (overButton(1, cfg)) {
            if (t.can(MediaPlayer.CAN_TOGGLE)) {
                MediaPlayer.playPause();
            }
            return true;
        }
        if (overButton(2, cfg)) {
            if (t.can(MediaPlayer.CAN_NEXT)) {
                MediaPlayer.next();
            }
            return true;
        }
        if (overBar(cfg) && t.seekable()) {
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
            MediaPlayer.seek(mouseFraction(cfg) * t.len());
        }
        return true;
    }

    private static boolean sameMedia(MediaPlayer.Track a, MediaPlayer.Track b) {
        return a.title().equals(b.title()) && a.artist().equals(b.artist());
    }

    private static boolean inside(float mx, float my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
