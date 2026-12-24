package com.resurgence.client.mixin;

import com.resurgence.client.sky.Sky;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BossHealthOverlay.class)
public abstract class BossHealthOverlayMixin {
    /** Visuals: Iris asks again while the level is drawn, and leaves the whole sky out behind the fog of a boss. */
    @Inject(method = "shouldCreateWorldFog", at = @At("RETURN"), cancellable = true)
    private void resurgence$skyBehindBoss(CallbackInfoReturnable<Boolean> cir) {
        if (Sky.inLevel && cir.getReturnValueZ() && Sky.active()) {
            cir.setReturnValue(false);
        }
    }
}
