package com.resurgence.client.mixin;

import com.resurgence.client.darkmode.DarkMode;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.IntSupplier;

/**
 * Dark Mode: the loading screen colours of the resource pack (its optifine/color.properties):
 * background and bar 202020, outline and progress 4e4e4e.
 */
@Mixin(LoadingOverlay.class)
public abstract class DarkLoadingMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I", remap = false))
    private int resurgence$darkBackground(IntSupplier color) {
        return DarkMode.enabled() ? 0xFF202020 : color.getAsInt();
    }

    @Redirect(method = "drawProgressBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;color(IIII)I"))
    private int resurgence$darkBar(int alpha, int red, int green, int blue) {
        return DarkMode.enabled() ? ARGB.color(alpha, 0x4E, 0x4E, 0x4E) : ARGB.color(alpha, red, green, blue);
    }
}
