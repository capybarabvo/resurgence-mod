package com.resurgence.client.mixin;

import com.resurgence.client.darkmode.DarkMode;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Dark Mode: what the resource pack does with a text shader, for text drawn in screens. */
@Mixin(GuiGraphics.class)
public abstract class DarkTextMixin {
    @ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 2) // the ints are x, y, colour
    private int resurgence$darkLabel(int color) {
        return DarkMode.textColor(color);
    }
}
