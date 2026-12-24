package com.resurgence.client.mixin;

/* Hooks taken from BactroMod by Bactrosaurus (https://github.com/Bactrosaurus/bactromod), LGPL-3.0, used with the author's permission. */

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.client.Config;
import com.resurgence.client.modules.Tweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float offHandHeight;

    /** Low Shield and Item Scaling. The caller pops the pose right after this method. */
    @Inject(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void resurgence$heldItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                     SubmitNodeCollector out, int light, CallbackInfo ci) {
        if (context.firstPerson()) {
            Tweaks.transformHeldItem(stack, pose);
        }
    }

    /** Riptide Shield Fix: the spin of a riptide trident does not move the shield in the other hand. */
    @WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;isAutoSpinAttack()Z"))
    private boolean resurgence$riptideShield(AbstractClientPlayer player, Operation<Boolean> original,
                                             @Local(argsOnly = true) ItemStack stack) {
        return original.call(player) && !(Config.get().riptideShieldEnabled && stack.getItem() instanceof ShieldItem);
    }

    // Boat Map: the first two clamps of tick() lower both hands while you row.

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(FFF)F", ordinal = 0))
    private float resurgence$mainMapInBoat(float value, float min, float max, Operation<Float> original) {
        LocalPlayer player = this.minecraft.player;
        if (player == null || !resurgence$keepMap(this.mainHandItem)) {
            return original.call(value, min, max);
        }
        float s = player.getItemSwapScale(1f);
        return resurgence$step(this.mainHandHeight, this.mainHandItem == player.getMainHandItem() ? s * s * s : 0f);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(FFF)F", ordinal = 1))
    private float resurgence$offMapInBoat(float value, float min, float max, Operation<Float> original) {
        LocalPlayer player = this.minecraft.player;
        if (player == null || !resurgence$keepMap(this.offHandItem)) {
            return original.call(value, min, max);
        }
        return resurgence$step(this.offHandHeight, this.offHandItem == player.getOffhandItem() ? 1f : 0f);
    }

    @Unique
    private static boolean resurgence$keepMap(ItemStack stack) {
        return Config.get().boatMapEnabled && stack.has(DataComponents.MAP_ID);
    }

    @Unique
    private static float resurgence$step(float current, float target) {
        return current + Mth.clamp(target - current, -0.4f, 0.4f);
    }
}
