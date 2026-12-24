package com.resurgence.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.ui.TitleMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    /** Streamer Mode: no coordinates in F3, the same way a server asks for it. */
    @ModifyReturnValue(method = "showOnlyReducedInfo", at = @At("RETURN"))
    private boolean resurgence$reducedInfo(boolean reduced) {
        return reduced || StreamerMode.hideCoords();
    }

    /** The main screen of this client in the place of the one of the game. */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen resurgence$title(Screen screen) {
        return TitleMenu.instead(screen);
    }

    @ModifyExpressionValue(method = "setScreen", at = @At(value = "NEW", target = "()Lnet/minecraft/client/gui/screens/TitleScreen;"))
    private TitleScreen resurgence$titleAfterWorld(TitleScreen screen) {
        return (TitleScreen) TitleMenu.instead(screen);
    }
}
