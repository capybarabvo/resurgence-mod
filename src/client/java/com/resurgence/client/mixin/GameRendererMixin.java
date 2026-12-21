package com.resurgence.client.mixin;

/*
 * Hooks taken from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with
 * the author's permission (the Minecraft 1.21.11 version).
 */

import com.resurgence.client.Config;
import com.resurgence.client.zoom.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.entity.ClientAvatarState;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    protected abstract float getFov(Camera camera, float partialTick, boolean useFovSetting);

    /** The zoom: the field of view is divided. */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void resurgence$zoomFov(Camera camera, float partialTick, boolean useFovSetting,
                                    CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(cir.getReturnValue() / Zoom.getZoomDivisor(partialTick));
    }

    /** "Relative view bobbing": the walking sway shrinks as the zoom grows. */
    @Redirect(method = "bobView",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/ClientAvatarState;getInterpolatedBob(F)F"),
            require = 0)
    private float resurgence$relativeBobbing(ClientAvatarState state, float partialTick) {
        float bob = state.getInterpolatedBob(partialTick);
        Config cfg = Config.get();
        if (!cfg.zoomEnabled || !cfg.zoomRelativeBobbing) {
            return bob;
        }
        double divisor = Zoom.previousZoomDivisor();
        return (float) (bob / (1.0 + 0.2 * (divisor - 1.0))); // lerp(0.2, 1, divisor)
    }

    /** "Affect hand FOV" off: the second getFov call of renderLevel is the one for the hand. */
    @Redirect(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;getFov(Lnet/minecraft/client/Camera;FZ)F", ordinal = 1),
            require = 0)
    private float resurgence$keepHandFov(GameRenderer renderer, Camera camera, float partialTick, boolean useFovSetting) {
        float fov = this.getFov(camera, partialTick, useFovSetting);
        Config cfg = Config.get();
        if (cfg.zoomEnabled && !cfg.zoomAffectHandFov) {
            return fov * Zoom.getZoomDivisor(partialTick);
        }
        return fov;
    }
}
