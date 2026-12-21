package com.resurgence.client.mixin;

/*
 * Hook taken from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with
 * the author's permission (the Minecraft 1.21.11 version).
 */

import com.resurgence.client.zoom.Zoom;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpyglassItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(SpyglassItem.class)
public abstract class SpyglassItemMixin {
    /** "Spyglass sound": the vanilla use / stop sounds can be muted. */
    @Redirect(method = {"use", "stopUsing"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"),
            require = 0)
    private void resurgence$spyglassSound(Player player, SoundEvent sound, float volume, float pitch) {
        if (Zoom.shouldPlaySpyglassSound()) {
            player.playSound(sound, volume, pitch);
        }
    }
}
