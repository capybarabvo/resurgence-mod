package com.resurgence.client.mixin;

/* Hooks taken from BactroMod by Bactrosaurus (https://github.com/Bactrosaurus/bactromod), LGPL-3.0, used with the author's permission. */

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.resurgence.client.modules.Tweaks;
import com.resurgence.client.sky.Sky;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Fog module: runs when every distance is known, just before they are sent to the GPU. */
@Mixin(value = FogRenderer.class, priority = 1500)
public abstract class FogRendererMixin {
    @Shadow @Final private static List<FogEnvironment> FOG_ENVIRONMENTS;

    /** Visuals: the fog ends in the color of the custom sky. */
    @ModifyReturnValue(method = "computeFogColor", at = @At("RETURN"))
    private Vector4f resurgence$skyFog(Vector4f color, Camera camera) {
        return Sky.fog(color, camera);
    }

    @Inject(method = "setupFog", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;", ordinal = 0))
    private void resurgence$fog(Camera camera, int renderDistance, DeltaTracker delta, float darken, ClientLevel level,
                                CallbackInfoReturnable<Vector4f> cir, @Local FogType type, @Local FogData fog) {
        Entity entity = camera.entity();
        for (FogEnvironment env : FOG_ENVIRONMENTS) {
            if (env.isApplicable(type, entity)) { // the game uses the first match too
                Tweaks.applyFog(env, fog, renderDistance);
                return;
            }
        }
    }
}
