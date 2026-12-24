package com.resurgence.client.mixin;

import com.resurgence.client.hosting.Hosting;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hosting: how many may come in. */
@Mixin(IntegratedServer.class)
public abstract class IntegratedServerMixin {
    @Inject(method = "getMaxPlayers", at = @At("RETURN"), cancellable = true)
    private void resurgence$most(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Hosting.most(this, cir.getReturnValueI()));
    }
}
