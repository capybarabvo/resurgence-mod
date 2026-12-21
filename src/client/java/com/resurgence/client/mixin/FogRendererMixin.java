package com.resurgence.client.mixin;

import com.resurgence.client.modules.Fullbright;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fullbright's "fog brightness": the colour of the fog is scaled up so the distance does not fade to black. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    // static: works whether the target method is static or not
    @Inject(method = "computeFogColor", at = @At("RETURN"), require = 0)
    private static void resurgence$brightenFog(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                               float darkenWorldAmount, CallbackInfoReturnable<Vector4f> cir) {
        float strength = Fullbright.fogStrength();
        Vector4f color = cir.getReturnValue();
        if (strength <= 0f || color == null) {
            return;
        }
        float brightest = Math.max(color.x(), Math.max(color.y(), color.z()));
        if (brightest <= 0f) {
            return;
        }
        float scale = 1f + strength * (1f / brightest - 1f); // lerp(strength, 1, 1 / brightest)
        color.mul(scale, scale, scale, 1f);
    }
}
