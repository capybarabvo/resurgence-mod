package com.resurgence.client.mixin;

import com.mojang.authlib.GameProfile;
import com.resurgence.client.cosmetics.Looks;
import com.resurgence.client.modules.StreamerMode;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Streamer Mode: everybody looks like a new player. */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoMixin {
    @Shadow @Final private GameProfile profile;

    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void resurgence$skin(CallbackInfoReturnable<PlayerSkin> cir) {
        if (StreamerMode.hideSkins()) {
            cir.setReturnValue(DefaultPlayerSkin.get(profile.id()));
        }
    }

    /** Your own look, for yourself. */
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void resurgence$ownSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin now = cir.getReturnValue();
        PlayerSkin other = Looks.skin(profile.id(), now);
        if (other != now) {
            cir.setReturnValue(other);
        }
    }
}
