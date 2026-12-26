package com.resurgence.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.resurgence.client.Config;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Styles: no shine on enchanted things. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @ModifyReturnValue(method = "hasFoil", at = @At("RETURN"))
    private boolean resurgence$noGlint(boolean foil) {
        return foil && !Config.get().textureNoGlint;
    }
}
