package com.resurgence.client.mixin;

import com.resurgence.client.hosting.Hosting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hosting: what those who may use commands are allowed to do. */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Inject(method = "getProfilePermissions", at = @At("HEAD"), cancellable = true)
    private void resurgence$permissions(NameAndId who, CallbackInfoReturnable<LevelBasedPermissionSet> cir) {
        Boolean yes = Hosting.operator(this, who);
        if (yes != null) {
            cir.setReturnValue(yes ? LevelBasedPermissionSet.OWNER : LevelBasedPermissionSet.ALL);
        }
    }
}
