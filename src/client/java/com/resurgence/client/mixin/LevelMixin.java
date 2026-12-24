package com.resurgence.client.mixin;

import com.resurgence.client.world.LocalWorld;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Time and weather of your own screen. "Is it raining" and "is it thundering" decide things, so they stay real. */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Shadow protected float rainLevel;
    @Shadow protected float thunderLevel;

    @Shadow public abstract boolean canHaveWeather();

    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
    private void resurgence$time(CallbackInfoReturnable<Long> cir) {
        long real = cir.getReturnValueJ();
        long local = LocalWorld.dayTime((Level) (Object) this, real);
        if (local != real) {
            cir.setReturnValue(local);
        }
    }

    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    private void resurgence$rain(float partial, CallbackInfoReturnable<Float> cir) {
        if (LocalWorld.weather((Level) (Object) this)) {
            cir.setReturnValue(LocalWorld.rain());
        }
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
    private void resurgence$thunder(float partial, CallbackInfoReturnable<Float> cir) {
        if (LocalWorld.weather((Level) (Object) this)) {
            cir.setReturnValue(LocalWorld.thunder());
        }
    }

    @Inject(method = "isRaining", at = @At("HEAD"), cancellable = true)
    private void resurgence$realRain(CallbackInfoReturnable<Boolean> cir) {
        if (LocalWorld.weather((Level) (Object) this)) {
            cir.setReturnValue(canHaveWeather() && rainLevel > 0.2f);
        }
    }

    @Inject(method = "isThundering", at = @At("HEAD"), cancellable = true)
    private void resurgence$realThunder(CallbackInfoReturnable<Boolean> cir) {
        if (LocalWorld.weather((Level) (Object) this)) {
            cir.setReturnValue(canHaveWeather() && Mth.clamp(thunderLevel * rainLevel, 0f, 1f) > 0.9f);
        }
    }
}
