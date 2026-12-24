package com.resurgence.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.client.world.DeathEffects;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Death animations: how the body goes. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void resurgence$dying(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
        DeathEffects.extract(entity, state, partial);
    }

    @Inject(method = "setupRotations", at = @At("HEAD"))
    private void resurgence$body(LivingEntityRenderState state, PoseStack pose, float yaw, float scale, CallbackInfo ci) {
        DeathEffects.move(state, pose);
    }
}
