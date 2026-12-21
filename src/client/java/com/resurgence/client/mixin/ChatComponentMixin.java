package com.resurgence.client.mixin;

import com.resurgence.client.modules.ChatTimestamps;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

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
}
