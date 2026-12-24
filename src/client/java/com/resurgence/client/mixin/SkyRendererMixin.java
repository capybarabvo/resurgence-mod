package com.resurgence.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.client.sky.Sky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Visuals: the custom sky between the parts of the game's own one. */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    /** At every exit: for the End and the Nether the game leaves early. */
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void resurgence$extract(ClientLevel level, float partial, Camera camera, SkyRenderState state, CallbackInfo ci) {
        Sky.extract(level, partial, camera, state);
    }

    @Inject(method = {"renderSkyDisc", "renderSunriseAndSunset", "renderDarkDisc"}, at = @At("HEAD"), cancellable = true)
    private void resurgence$covered(CallbackInfo ci) {
        if (Sky.covers()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"))
    private void resurgence$sky(CallbackInfo ci) {
        Sky.render();
    }

    @Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
    private void resurgence$end(CallbackInfo ci) {
        if (Sky.covers()) {
            Sky.render();
            ci.cancel();
        }
    }

    @Inject(method = "renderEndSky", at = @At("TAIL"))
    private void resurgence$overEnd(CallbackInfo ci) {
        Sky.render();
    }

    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void resurgence$sun(float alpha, PoseStack pose, CallbackInfo ci) {
        if (Sky.hidesSun()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void resurgence$moon(CallbackInfo ci) {
        if (Sky.hidesMoon()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void resurgence$stars(CallbackInfo ci) {
        if (Sky.hidesStars()) {
            ci.cancel();
        }
    }
}
