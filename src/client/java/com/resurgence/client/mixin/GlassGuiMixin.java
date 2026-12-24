package com.resurgence.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.resurgence.client.glass.GameGlass;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The glass themes in the rest of the game: pieces of its GUI, by name. */
@Mixin(GuiGraphics.class)
public abstract class GlassGuiMixin {
    @Inject(method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
            at = @At("HEAD"), cancellable = true)
    private void resurgence$glassSprite(RenderPipeline pipeline, Identifier id, int x, int y, int w, int h, int color, CallbackInfo ci) {
        if (GameGlass.sprite((GuiGraphics) (Object) this, id, x, y, w, h, color)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "innerBlit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V",
            at = @At("HEAD"), argsOnly = true)
    private Identifier resurgence$glassContainer(Identifier id, RenderPipeline pipeline, Identifier same, int x0, int x1, int y0, int y1) {
        return GameGlass.texture((GuiGraphics) (Object) this, id, x0, x1, y0, y1);
    }
}
