package com.resurgence.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.resurgence.client.ui.TitleMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The buttons of the main screen of this client, also those that other mods add: only their looks. */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {
    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/AbstractButton;renderContents(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void resurgence$row(AbstractButton button, GuiGraphics g, int mx, int my, float partial, Operation<Void> original) {
        if (!TitleMenu.row(button, g)) {
            original.call(button, g, mx, my, partial);
        }
    }

    @Inject(method = "renderDefaultSprite", at = @At("HEAD"), cancellable = true)
    private void resurgence$tile(GuiGraphics g, CallbackInfo ci) {
        if (TitleMenu.tile((AbstractButton) (Object) this, g)) {
            ci.cancel();
        }
    }
}
