package com.resurgence.client.mixin;

import com.resurgence.client.glass.GameGlass;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The glass themes: where the pane of glass of a container goes. */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int imageHeight;

    @Inject(method = "renderBackground", at = @At("HEAD"))
    private void resurgence$glassPane(GuiGraphics g, int mx, int my, float delta, CallbackInfo ci) {
        GameGlass.openContainer(leftPos, topPos, imageWidth, imageHeight);
    }
}
