package com.resurgence.client.mixin;

import com.resurgence.client.modules.StreamerMode;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Streamer Mode: dots instead of the address of a server. */
@Mixin(DirectJoinServerScreen.class)
public abstract class DirectJoinServerScreenMixin {
    @Shadow private EditBox ipEdit;

    @Inject(method = "init", at = @At("TAIL"))
    private void resurgence$dots(CallbackInfo ci) {
        ipEdit.addFormatter((text, offset) -> StreamerMode.hideAddress()
                ? FormattedCharSequence.forward("\u2022".repeat(text.length()), Style.EMPTY) : null);
    }
}
