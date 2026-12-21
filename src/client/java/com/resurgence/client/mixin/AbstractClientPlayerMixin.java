package com.resurgence.client.mixin;

/*
 * Hook taken from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with
 * the author's permission (the Minecraft 1.21.11 version).
 */

import com.resurgence.client.Config;
import com.resurgence.client.zoom.ZoomOptions;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    /** The vanilla spyglass zoom (FOV x 0.1) is switched off unless the behaviour is "Combine". */
    @ModifyConstant(method = "getFieldOfViewModifier", constant = @Constant(floatValue = 0.1f), require = 0)
    private float resurgence$spyglassFov(float multiplier) {
        Config cfg = Config.get();
        if (cfg.zoomEnabled && cfg.zoomSpyglassBehaviour != ZoomOptions.SpyglassBehaviour.COMBINE) {
            return 1f;
        }
        return multiplier;
    }
}
