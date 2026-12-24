package com.resurgence.client.mixin;

import com.resurgence.client.hosting.Hosting;
import net.minecraft.client.server.IntegratedPlayerList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.NameAndId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.net.SocketAddress;

/** Hosting: who may come in. */
@Mixin(IntegratedPlayerList.class)
public abstract class IntegratedPlayerListMixin {
    @Inject(method = "canPlayerLogin", at = @At("HEAD"), cancellable = true)
    private void resurgence$refuse(SocketAddress from, NameAndId who, CallbackInfoReturnable<Component> cir) {
        Component no = Hosting.refuse(((IntegratedPlayerList) (Object) this).getServer(), from, who);
        if (no != null) {
            cir.setReturnValue(no);
        }
    }
}
