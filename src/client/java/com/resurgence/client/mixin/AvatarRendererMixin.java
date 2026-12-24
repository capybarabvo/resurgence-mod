package com.resurgence.client.mixin;

import com.resurgence.client.cosmetics.Capes;
import com.resurgence.client.cosmetics.Cosmetics;
import com.resurgence.client.cosmetics.Looks;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cosmetics: remembers what this player wears for the layer that draws it. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void resurgence$cosmetics(Avatar avatar, AvatarRenderState state, float partial, CallbackInfo ci) {
        Looks.extract(avatar, state); // first: a cape looks at the armor
        Cosmetics.extract(avatar, state, partial);
        Capes.extract(avatar, state, partial);
    }
}
