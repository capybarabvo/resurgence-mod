package com.resurgence.client.mixin;

/* Hooks taken from BactroMod by Bactrosaurus (https://github.com/Bactrosaurus/bactromod), LGPL-3.0, used with the author's permission. */

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.resurgence.client.Config;
import net.minecraft.client.particle.ElderGuardianParticleGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.stream.Stream;

/** Overlays: the elder guardian that jumps at the screen. */
@Mixin(ElderGuardianParticleGroup.class)
public abstract class ElderGuardianMixin {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;toList()Ljava/util/List;"))
    private <T> List<T> resurgence$elderGuardian(Stream<T> particles, Operation<List<T>> original) {
        Config c = Config.get();
        return c.overlaysEnabled && !c.overlaysElderGuardian ? List.of() : original.call(particles);
    }
}
