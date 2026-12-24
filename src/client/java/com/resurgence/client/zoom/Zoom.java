package com.resurgence.client.zoom;

/*
 * Based on Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with the
 * author's permission. Same behaviour and options; the settings come from Resurgence's Config.
 */

import com.resurgence.client.Config;
import com.resurgence.client.Keybinds;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;

/** The Zoom module: key handling every tick, plus the numbers the mixins ask for every frame. */
public final class Zoom {
    private Zoom() {}

    private static boolean zooming = false;
    private static boolean secondaryZooming = false;
    private static double previousZoomDivisor = 1.0;
    private static int scrollSteps = 0;
    private static boolean shouldPlaySound = false;
    private static boolean wasEnabled = false;

    private static final ZoomHelper MAIN = ZoomHelper.regular(
            () -> Config.get().zoomInTransition,
            () -> Config.get().zoomOutTransition,
            () -> Config.get().zoomInTime,
            () -> Config.get().zoomOutTime,
            () -> Config.get().zoomInitial,
            () -> Config.get().zoomPerStep,
            () -> Config.get().zoomScrollSteps,
            () -> Config.get().zoomScrollSmoothness);

    private static final ZoomHelper SECONDARY = ZoomHelper.secondary(
            () -> Config.get().zoomSecondaryInTime,
            () -> Config.get().zoomSecondaryOutTime,
            () -> Config.get().zoomSecondaryAmount);

    public static boolean isZooming() {
        return Config.get().zoomEnabled && zooming;
    }

    public static boolean isSecondaryZooming() {
        return Config.get().zoomEnabled && secondaryZooming;
    }

    /** The zoom divisor of the last frame (1.0 = not zoomed). Used for sensitivity and view bobbing. */
    public static double previousZoomDivisor() {
        return previousZoomDivisor;
    }

    /** Game tick, called from the client tick event. */
    public static void tick(Minecraft mc) {
        Config cfg = Config.get();
        if (!cfg.zoomEnabled) {
            // Presses while the module is off must not fire all at once when it is turned on.
            drain(Keybinds.ZOOM);
            drain(Keybinds.ZOOM_SECONDARY);
            drain(Keybinds.ZOOM_IN);
            drain(Keybinds.ZOOM_OUT);
            if (wasEnabled) {
                wasEnabled = false;
                zooming = false;
                secondaryZooming = false;
                scrollSteps = 0;
                MAIN.setToZero();
                SECONDARY.setToZero();
            }
            return;
        }
        wasEnabled = true;

        boolean prevZooming = zooming;

        if (cfg.zoomKeyBehaviour == ZoomOptions.KeyBehaviour.HOLD) {
            zooming = Keybinds.ZOOM != null && Keybinds.ZOOM.isDown();
            drain(Keybinds.ZOOM); // or switching to "Toggle" would replay every press made in "Hold"
        } else {
            while (Keybinds.ZOOM != null && Keybinds.ZOOM.consumeClick()) {
                zooming = !zooming;
            }
        }
        while (Keybinds.ZOOM_SECONDARY != null && Keybinds.ZOOM_SECONDARY.consumeClick()) {
            secondaryZooming = !secondaryZooming;
        }

        if (cfg.zoomKeybindScrolling) {
            while (Keybinds.ZOOM_IN != null && Keybinds.ZOOM_IN.consumeClick()) {
                scrollSteps++;
            }
            while (Keybinds.ZOOM_OUT != null && Keybinds.ZOOM_OUT.consumeClick()) {
                scrollSteps--;
            }
            scrollSteps = Math.max(0, Math.min(cfg.zoomScrollSteps, scrollSteps));
        } else {
            drain(Keybinds.ZOOM_IN);
            drain(Keybinds.ZOOM_OUT);
        }

        handleSpyglass(mc, prevZooming);

        MAIN.tick(zooming, scrollSteps);
        SECONDARY.tick(secondaryZooming, scrollSteps);
    }

    /** Forgets the presses of a key that were not handled. */
    private static void drain(KeyMapping key) {
        while (key != null && key.consumeClick()) {
            // nothing: only the counter is emptied
        }
    }

    /** Called by the camera for every frame: how many times the FOV is divided. */
    public static float getZoomDivisor(float partialTick) {
        Config cfg = Config.get();
        if (!cfg.zoomEnabled) {
            previousZoomDivisor = 1.0;
            return 1.0f;
        }
        if (!zooming) {
            if (!cfg.zoomRetainSteps) {
                scrollSteps = 0;
            }
            MAIN.reset();
        }
        double main = MAIN.getZoomDivisor(partialTick);
        previousZoomDivisor = main;
        return (float) (main * SECONDARY.getZoomDivisor(partialTick));
    }

    /** One scroll of the mouse wheel while zooming. */
    public static void mouseZoom(double delta) {
        if (delta > 0) {
            scrollSteps++;
        } else if (delta < 0) {
            scrollSteps--;
        }
        scrollSteps = Math.max(0, Math.min(Config.get().zoomScrollSteps, scrollSteps));
    }

    // ------------------------------------------------------------------ spyglass

    private static boolean carriesSpyglass(AbstractClientPlayer p) {
        return p.getInventory().hasAnyMatching(stack -> stack.is(Items.SPYGLASS));
    }

    private static void handleSpyglass(Minecraft mc, boolean prevZooming) {
        Entity camera = mc.getCameraEntity();
        if (!(camera instanceof AbstractClientPlayer player)) {
            return;
        }
        Config cfg = Config.get();
        boolean scoping = player.isScoping();

        switch (cfg.zoomSpyglassBehaviour) {
            case ONLY_ZOOM_WHILE_HOLDING -> {
                if (!player.isHolding(Items.SPYGLASS)) {
                    zooming = false;
                }
            }
            case ONLY_ZOOM_WHILE_CARRYING -> {
                if (!carriesSpyglass(player)) {
                    zooming = false;
                }
            }
            case OVERRIDE -> {
                if (scoping) {
                    zooming = zooming && mc.options.getCameraType().isFirstPerson();
                }
            }
            default -> { }
        }

        boolean requiresSpyglass = cfg.zoomSpyglassBehaviour != ZoomOptions.SpyglassBehaviour.COMBINE;
        if (requiresSpyglass && scoping) {
            zooming = true;
        }

        if (shouldPlaySound && !zooming && prevZooming) {
            player.playSound(SoundEvents.SPYGLASS_STOP_USING, 1f, 1f);
        }

        shouldPlaySound = switch (cfg.zoomSoundBehaviour) {
            case NEVER -> false;
            case ALWAYS -> true;
            case ONLY_SPYGLASS -> scoping || (requiresSpyglass && zooming && player.isHolding(Items.SPYGLASS));
            case WITH_OVERLAY -> shouldRenderOverlay(player, mc.options.getCameraType().isFirstPerson() && scoping)
                    && requiresSpyglass;
        };

        if (shouldPlaySound && zooming && !prevZooming) {
            player.playSound(SoundEvents.SPYGLASS_USE, 1f, 1f);
        }
    }

    /** Whether the black spyglass overlay is drawn. isUsingSpyglass is what vanilla would decide. */
    public static boolean shouldRenderOverlay(AbstractClientPlayer player, boolean isUsingSpyglass) {
        Config cfg = Config.get();
        if (!cfg.zoomEnabled || player == null) {
            return isUsingSpyglass;
        }
        return switch (cfg.zoomOverlayVisibility) {
            case NEVER -> false;
            case ALWAYS -> zooming;
            case HOLDING -> isUsingSpyglass
                    || (zooming && player.isHolding(Items.SPYGLASS)
                    && cfg.zoomSpyglassBehaviour != ZoomOptions.SpyglassBehaviour.COMBINE);
            case CARRYING -> zooming && carriesSpyglass(player);
        };
    }

    /** Whether the spyglass use / stop sound may play (the vanilla sound, not Zoomify's own). */
    public static boolean shouldPlaySpyglassSound() {
        Config cfg = Config.get();
        if (!cfg.zoomEnabled) {
            return true;
        }
        if (cfg.zoomSoundBehaviour == ZoomOptions.SoundBehaviour.NEVER) {
            return false;
        }
        return !(cfg.zoomSoundBehaviour == ZoomOptions.SoundBehaviour.WITH_OVERLAY
                && cfg.zoomOverlayVisibility == ZoomOptions.OverlayVisibility.NEVER);
    }
}
