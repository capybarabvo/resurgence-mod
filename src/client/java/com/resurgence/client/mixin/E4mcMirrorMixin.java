package com.resurgence.client.mixin;

import com.resurgence.client.hosting.Hosting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hosting: e4mc keeps the address of the world nowhere, it only makes it a link in the chat. */
@Mixin(targets = "link.e4mc.Mirror", remap = false)
public abstract class E4mcMirrorMixin {
    @Inject(method = "copyToClipboard", at = @At("HEAD"))
    private static void resurgence$address(String address, CallbackInfoReturnable<?> cir) {
        Hosting.named(address);
    }
}
