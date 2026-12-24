package com.resurgence.client.mixin;

import com.resurgence.client.glass.Glass;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Glass: the last moment when the picture on screen is still the game without its GUI. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Inject(method = "draw", at = @At("HEAD"))
    private void resurgence$glassBackdrop(CallbackInfo ci) {
        Glass.beforeGui();
    }
}
