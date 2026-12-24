package com.resurgence.client.mixin;

/*
 * Hooks taken from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with
 * the author's permission (the Minecraft 1.21.11 version).
 */

import com.resurgence.client.Config;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.zoom.Zoom;
import com.resurgence.client.zoom.ZoomOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    /** CPS counter: clicks in menus do not count, so this looks at the screen before the click changes it. */
    @Inject(method = "onButton", at = @At("HEAD"), require = 0)
    private void resurgence$countClick(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS && Minecraft.getInstance().screen == null) {
            Hud.onClick(button.button());
        }
    }

    /** Scroll zoom: while zooming the wheel changes the zoom instead of the hotbar. */
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void resurgence$scrollZoom(long window, double xOffset, double yOffset, CallbackInfo ci) {
        Config cfg = Config.get();
        double delta = yOffset + xOffset;
        if (cfg.zoomEnabled && cfg.zoomScroll && !cfg.zoomKeybindScrolling && Zoom.isZooming()
                && delta != 0 && Minecraft.getInstance().screen == null) {
            Zoom.mouseZoom(delta);
            ci.cancel();
        }
    }

    /** Cinematic camera and secondary zoom: use the smooth camera of vanilla. */
    @Redirect(method = "turnPlayer",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;smoothCamera:Z", opcode = Opcodes.GETFIELD),
            require = 0)
    private boolean resurgence$smoothCamera(Options options) {
        Config cfg = Config.get();
        return options.smoothCamera
                || Zoom.isSecondaryZooming()
                || (Zoom.isZooming() && cfg.zoomCinematic > 0);
    }

    /** Relative sensitivity: the mouse gets slower the more you zoom. */
    @Redirect(method = "turnPlayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;", ordinal = 0),
            require = 0)
    private Object resurgence$relativeSensitivity(OptionInstance<?> instance) {
        Object value = instance.get();
        Config cfg = Config.get();
        if (!cfg.zoomEnabled || !(value instanceof Double sensitivity)) {
            return value;
        }
        double divisor = Zoom.previousZoomDivisor();
        double amount = cfg.zoomRelativeSensitivity / 100.0;
        return sensitivity / (1.0 + amount * (divisor - 1.0)); // lerp(amount, 1, divisor)
    }

    /** With any spyglass behaviour except "Combine" the vanilla spyglass sensitivity is left out. */
    @Redirect(method = "turnPlayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isScoping()Z"),
            require = 0)
    private boolean resurgence$spyglassSensitivity(LocalPlayer player) {
        Config cfg = Config.get();
        if (cfg.zoomEnabled && cfg.zoomSpyglassBehaviour != ZoomOptions.SpyglassBehaviour.COMBINE) {
            return false;
        }
        return player.isScoping();
    }

    /** Cinematic camera strength. */
    @ModifyArg(method = "turnPlayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/SmoothDouble;getNewDeltaValue(DD)D"),
            index = 1,
            require = 0)
    private double resurgence$cinematicSmoothness(double smoother) {
        Config cfg = Config.get();
        if (Zoom.isZooming() && cfg.zoomCinematic > 0) {
            return smoother / (cfg.zoomCinematic / 100.0);
        }
        return smoother;
    }
}
