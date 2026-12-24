package com.resurgence.client.mixin;

import com.resurgence.client.hosting.Hosting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hosting: who may use commands. Nothing is written into a file, so it ends with the hosting. */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
    @Shadow @Final private MinecraftServer server;

    @Inject(method = "isOp", at = @At("HEAD"), cancellable = true)
    private void resurgence$operator(NameAndId who, CallbackInfoReturnable<Boolean> cir) {
        Boolean yes = Hosting.operator(server, who);
        if (yes != null) {
            cir.setReturnValue(yes);
        }
    }
}
