package com.resurgence.client.mixin;

import com.mojang.realmsclient.RealmsAvailability;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

/** Accounts: whether Realms can be used is asked again for another account. */
@Mixin(value = RealmsAvailability.class, remap = false)
public interface RealmsAvailabilityAccessor {
    @Accessor("future")
    static void resurgence$future(CompletableFuture<RealmsAvailability.Result> v) {
        throw new AssertionError();
    }
}
