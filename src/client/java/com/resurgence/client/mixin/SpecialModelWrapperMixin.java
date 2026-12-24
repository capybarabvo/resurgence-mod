package com.resurgence.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.resurgence.client.modules.Shields;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Side Shield and Shield Status: the last word on how a shield is placed and drawn. */
@Mixin(SpecialModelWrapper.class)
public abstract class SpecialModelWrapperMixin {
    @Shadow @Final private SpecialModelRenderer<?> specialRenderer;

    @Inject(method = "update", at = @At("TAIL"))
    private void resurgence$shield(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext context,
                                   ClientLevel level, ItemOwner owner, int seed, CallbackInfo ci,
                                   @Local ItemStackRenderState.LayerRenderState layer) {
        if (this.specialRenderer instanceof ShieldSpecialRenderer shield) {
            Shields.prepare(state, layer, stack, context, owner, shield);
        }
    }
}
