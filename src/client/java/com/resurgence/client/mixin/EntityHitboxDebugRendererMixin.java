package com.resurgence.client.mixin;

import com.resurgence.client.Config;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityHitboxDebugRenderer.class)
public abstract class EntityHitboxDebugRendererMixin {
    /** Custom Hitboxes replaces the vanilla ones, they are never drawn twice. */
    @Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true, require = 0)
    private void resurgence$replaced(CallbackInfo ci) {
        if (Config.get().hitboxEnabled) {
            ci.cancel();
        }
    }
}
