package com.resurgence.client.mixin;

import com.resurgence.client.modules.StreamerMode;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Streamer and Tournament Mode: nothing slides over the picture. */
@Mixin(ToastManager.class)
public abstract class ToastManagerMixin {
    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void resurgence$quiet(Toast toast, CallbackInfo ci) {
        if (StreamerMode.hideToasts()) {
            ci.cancel();
        }
    }
}
