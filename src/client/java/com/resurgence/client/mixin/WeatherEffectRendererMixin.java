package com.resurgence.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.resurgence.client.world.LocalWorld;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Weather of your own screen: rain in a desert, snow in a jungle. */
@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherEffectRendererMixin {
    @ModifyReturnValue(method = "getPrecipitationAt", at = @At("RETURN"))
    private Biome.Precipitation resurgence$precipitation(Biome.Precipitation real, Level level, BlockPos pos) {
        return LocalWorld.precipitation(level, real);
    }
}
