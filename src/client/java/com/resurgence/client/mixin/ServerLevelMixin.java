package com.resurgence.client.mixin;

import com.resurgence.client.hosting.Hosting;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hosting: whether players can hurt each other. The rule of the world itself stays as it is. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "isPvpAllowed", at = @At("RETURN"), cancellable = true)
    private void resurgence$pvp(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(Hosting.pvp(((ServerLevel) (Object) this).getServer(), cir.getReturnValueZ()));
    }
}
