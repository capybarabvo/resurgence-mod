package com.resurgence.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.client.cosmetics.Capes;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Capes: your own one, and all of them when they wave. */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin extends RenderLayer<AvatarRenderState, PlayerModel> {
    private CapeLayerMixin(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Shadow
    private boolean hasLayer(ItemStack stack, EquipmentClientInfo.LayerType type) {
        throw new AssertionError();
    }

    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void resurgence$cape(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yaw, float pitch, CallbackInfo ci) {
        if (!hasLayer(state.chestEquipment, EquipmentClientInfo.LayerType.WINGS)
                && Capes.submit(pose, out, light, state, getParentModel(), hasLayer(state.chestEquipment, EquipmentClientInfo.LayerType.HUMANOID))) {
            ci.cancel();
        }
    }
}
