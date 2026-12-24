package com.resurgence.client.mixin;

import com.resurgence.client.glass.GameGlass;
import com.resurgence.client.ui.TitleMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The glass themes: no dark veil before a container made of glass. And the chosen background outside of a world. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Shadow
    public int width;
    @Shadow
    public int height;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void resurgence$background(GuiGraphics g, float partial, CallbackInfo ci) {
        if (TitleMenu.background(g, width, height)) {
            TitleMenu.dim(g, width, height);
            ci.cancel();
        }
    }

    @Inject(method = "renderPanorama", at = @At("TAIL"))
    private void resurgence$dim(GuiGraphics g, float partial, CallbackInfo ci) {
        TitleMenu.dim(g, width, height);
    }

    @Inject(method = "renderTransparentBackground", at = @At("HEAD"), cancellable = true)
    private void resurgence$bright(GuiGraphics g, CallbackInfo ci) {
        if (GameGlass.keepWorldBright()) {
            ci.cancel();
        }
    }
}
