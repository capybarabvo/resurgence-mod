package com.resurgence.client.mixin;

import com.resurgence.client.modules.Fullbright;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** options.txt only accepts a brightness up to 100 %, so Fullbright steps aside while it is written. */
@Mixin(Options.class)
public abstract class OptionsMixin {
    @Inject(method = "save()V", at = @At("HEAD"), require = 0)
    private void resurgence$saveHead(CallbackInfo ci) {
        Fullbright.onOptionsSaveStart((Options) (Object) this);
    }

    @Inject(method = "save()V", at = @At("RETURN"), require = 0)
    private void resurgence$saveReturn(CallbackInfo ci) {
        Fullbright.onOptionsSaveEnd((Options) (Object) this);
    }
}
