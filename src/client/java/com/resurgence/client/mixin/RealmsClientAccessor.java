package com.resurgence.client.mixin;

import com.mojang.realmsclient.client.RealmsClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accounts: Realms remembers who started the game. */
@Mixin(value = RealmsClient.class, remap = false)
public interface RealmsClientAccessor {
    @Accessor("realmsClientInstance")
    static void resurgence$instance(RealmsClient v) {
        throw new AssertionError();
    }
}
