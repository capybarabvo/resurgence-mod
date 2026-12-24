package com.resurgence.client.mixin;

/* Port of Natural Motion Blur (https://modrinth.com/mod/natural-motion-blur), LGPL-3.0, used with the author's permission. */

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.client.modules.MotionBlur;
import com.resurgence.client.sky.Sky;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void resurgence$blurStart(GraphicsResourceAllocator allocator, DeltaTracker delta, boolean outline, Camera camera,
                                      Matrix4f modelView, Matrix4f projection, Matrix4f frustum, GpuBufferSlice fog,
                                      Vector4f fogColor, boolean sky, CallbackInfo ci) {
        Sky.inLevel = true;
        MotionBlur.beginLevel(allocator, camera.position(), modelView, projection);
    }

    @Inject(method = "submitEntities", at = @At("HEAD"))
    private void resurgence$blurTerrain(PoseStack pose, LevelRenderState state, SubmitNodeCollector out, CallbackInfo ci) {
        MotionBlur.beforeEntities();
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void resurgence$blurLevel(CallbackInfo ci) {
        Sky.inLevel = false;
        MotionBlur.afterLevel();
    }
}
