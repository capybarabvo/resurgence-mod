package com.resurgence.client.mixin;

import com.resurgence.client.modules.Combo;
import com.resurgence.client.modules.ShieldStatus;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    /** Combo Counter. TAIL: the first call, on the network thread, never gets this far. */
    @Inject(method = "handleDamageEvent", at = @At("TAIL"), require = 0)
    private void resurgence$combo(ClientboundDamageEventPacket packet, CallbackInfo ci) {
        Combo.onDamage(packet);
    }

    /** Shield Status: when the shield of another player is knocked out. */
    @Inject(method = "handleSoundEvent", at = @At("TAIL"))
    private void resurgence$shieldSound(ClientboundSoundPacket packet, CallbackInfo ci) {
        ShieldStatus.onSound(packet);
    }
}
