package com.resurgence.client.mixin;

import com.resurgence.client.world.DeathEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Death animations: 3 is what the server says when something dies. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void resurgence$death(byte event, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (event == 3 && self.level().isClientSide()) {
            DeathEffects.died(self);
        }
    }
}
