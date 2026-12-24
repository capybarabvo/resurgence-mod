package com.resurgence.client.mixin;

/* The Fullbright hook is taken from BactroMod by Bactrosaurus (https://github.com/Bactrosaurus/bactromod), LGPL-3.0, used with the author's permission. */

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.resurgence.client.modules.Tweaks;
import com.resurgence.client.world.LocalWorld;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Fullbright raises the ambient light, so it does not depend on the brightness slider; the rest is the light of LocalWorld. */
@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/dimension/DimensionType;ambientLight()F"))
    private float resurgence$fullbright(DimensionType type, Operation<Float> original) {
        return LocalWorld.ambient(Tweaks.ambientLight(original.call(type)));
    }

    @ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;"))
    private float resurgence$skyLight(float v) {
        return LocalWorld.skyLight(v);
    }

    @ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", ordinal = 2,
            target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;"))
    private float resurgence$blockLight(float v) {
        return LocalWorld.blockLight(v);
    }

    /** The color of the light from the sky, then the one of the light that is everywhere. */
    @ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;"))
    private Vector3fc resurgence$warmth(Vector3fc v) {
        return new Vector3f(v.x() * LocalWorld.warmth(0), v.y() * LocalWorld.warmth(1), v.z() * LocalWorld.warmth(2));
    }
}
