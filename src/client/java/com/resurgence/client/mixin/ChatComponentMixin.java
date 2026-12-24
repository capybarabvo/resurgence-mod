package com.resurgence.client.mixin;

import com.resurgence.client.modules.ChatTimestamps;
import com.resurgence.client.modules.StreamerMode;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every line that reaches the chat window (player chat and system messages) goes through this
 * method, so one hook is enough for the Chat Timestamps module. require = 0: if a Minecraft update
 * changes the method, the game still starts and only the timestamps stop working.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @ModifyVariable(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"),
            argsOnly = true,
            require = 0)
    private Component resurgence$timestamp(Component message) {
        return ChatTimestamps.decorate(message);
    }

    /** Streamer Mode: the chat only shows while you have it open. */
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IIIZZ)V", at = @At("HEAD"), cancellable = true)
    private void resurgence$hide(GuiGraphics g, Font font, int tick, int mx, int my, boolean focused, boolean other, CallbackInfo ci) {
        if (!focused && StreamerMode.hideChat()) {
            ci.cancel();
        }
    }
}
