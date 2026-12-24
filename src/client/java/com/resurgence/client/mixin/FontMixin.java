package com.resurgence.client.mixin;

import com.resurgence.client.modules.StreamerMode;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Streamer Mode: all text of the game goes through here, and is measured here. */
@Mixin(Font.class)
public abstract class FontMixin {
    @ModifyVariable(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"), argsOnly = true)
    private String resurgence$text(String s) {
        return StreamerMode.replace(s);
    }

    @ModifyVariable(method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence resurgence$text(FormattedCharSequence s) {
        return StreamerMode.replace(s);
    }

    @ModifyVariable(method = "drawInBatch8xOutline", at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence resurgence$outlined(FormattedCharSequence s) {
        return StreamerMode.replace(s);
    }

    @ModifyVariable(method = "width(Ljava/lang/String;)I", at = @At("HEAD"), argsOnly = true)
    private String resurgence$width(String s) {
        return StreamerMode.replace(s);
    }

    @ModifyVariable(method = "width(Lnet/minecraft/util/FormattedCharSequence;)I", at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence resurgence$width(FormattedCharSequence s) {
        return StreamerMode.replace(s);
    }
}
