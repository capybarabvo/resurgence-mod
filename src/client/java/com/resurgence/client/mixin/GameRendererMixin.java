package com.resurgence.client.mixin;

/*
 * Hooks taken from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with
 * the author's permission (the Minecraft 1.21.11 version).
 */

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.resurgence.client.Config;
import com.resurgence.client.glass.Glass;
import com.resurgence.client.modules.MotionBlur;
import com.resurgence.client.sky.Sky;
import com.resurgence.client.zoom.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.entity.ClientAvatarState;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    protected abstract float getFov(Camera camera, float partialTick, boolean useFovSetting);

    /** Motion Blur: the blurs that mix whole frames, before the HUD is drawn. */
    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void resurgence$motionBlur(DeltaTracker delta, CallbackInfo ci) {
        MotionBlur.afterHand();
    }

    /** Glass on a screen that draws its own background: see {@link Glass#lookAtGui}. */
    @Inject(method = "processBlurEffect", at = @At("HEAD"), cancellable = true)
    private void resurgence$glassInsteadOfBlur(CallbackInfo ci) {
        if (Glass.insteadOfBlur()) {
            ci.cancel();
        }
    }

    /** Visuals: a boss hides the sky behind its fog, but not a custom one. The fog over the land stays. */
    @ModifyExpressionValue(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/BossHealthOverlay;shouldCreateWorldFog()Z"))
    private boolean resurgence$skyBehindBoss(boolean fog) {
        return fog && !Sky.active();
    }

    /** No Night Vision (from BactroMod, LGPL-3.0): the effect does not brighten the world or its fog. */
    @Inject(method = "getNightVisionScale", at = @At("HEAD"), cancellable = true)
    private static void resurgence$noNightVision(LivingEntity entity, float partialTick, CallbackInfoReturnable<Float> cir) {
        if (Config.get().nightVisionEnabled) {
            cir.setReturnValue(0f);
        }
    }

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
