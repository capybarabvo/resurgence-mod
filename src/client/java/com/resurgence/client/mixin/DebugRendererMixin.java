package com.resurgence.client.mixin;

import com.resurgence.client.modules.Hitboxes;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {
    @Inject(method = "emitGizmos", at = @At("TAIL"), require = 0)
    private void resurgence$hitboxes(Frustum frustum, double x, double y, double z, float partial, CallbackInfo ci) {
        Hitboxes.render(frustum, x, y, z, partial);
    }
}
