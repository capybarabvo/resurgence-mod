package com.resurgence.client.mixin;

import com.resurgence.client.Config;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Styles: no cloud in front of you when a crystal or an anchor explodes. */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void resurgence$noExplosions(ParticleOptions kind, double x, double y, double z, double vx, double vy, double vz,
                                         CallbackInfoReturnable<Particle> cir) {
        if (Config.get().textureNoExplosions && (kind.getType() == ParticleTypes.EXPLOSION || kind.getType() == ParticleTypes.EXPLOSION_EMITTER)) {
            cir.setReturnValue(null);
        }
    }
}
