package com.resurgence.client.mixin;

/* Hooks taken from BactroMod by Bactrosaurus (https://github.com/Bactrosaurus/bactromod), LGPL-3.0, used with the author's permission. */

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.client.Config;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
    @Shadow private ItemStack itemActivationItem;
    @Shadow private int itemActivationTicks;

    /** Styles: no animation when a totem is used. */
    @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
    private void resurgence$noTotemPop(ItemStack stack, RandomSource random, CallbackInfo ci) {
        if (Config.get().textureTotemPop == 2 && stack.has(DataComponents.DEATH_PROTECTION)) {
            ci.cancel();
        }
    }

    /** Styles: the animation in half the time. Not below 1: the game itself ends it. */
    @Inject(method = "tick", at = @At("TAIL"))
    private void resurgence$fastTotemPop(CallbackInfo ci) {
        if (Config.get().textureTotemPop == 1 && this.itemActivationTicks > 1 && this.itemActivationItem != null
                && this.itemActivationItem.has(DataComponents.DEATH_PROTECTION)) {
            this.itemActivationTicks--;
        }
    }

    /** Low Fire. */
    @Inject(method = "renderFire", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
    private static void resurgence$lowFire(PoseStack pose, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
        Config c = Config.get();
        if (c.lowFireEnabled) {
            pose.translate(0f, c.lowFireOffset / 100f, 0f);
        }
    }

    /** Overlays: size of the totem animation. */
    @WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
    private void resurgence$totemSize(PoseStack pose, float x, float y, float z, Operation<Void> original) {
        Config c = Config.get();
        float s = c.overlaysEnabled && this.itemActivationItem != null
                && this.itemActivationItem.has(DataComponents.DEATH_PROTECTION) ? c.overlaysTotemSize / 100f : 1f;
        original.call(pose, x * s, y * s, z * s);
    }
}
