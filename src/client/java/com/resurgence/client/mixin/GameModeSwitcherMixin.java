package com.resurgence.client.mixin;

/* Hooks taken from BactroMod by Bactrosaurus (https://github.com/Bactrosaurus/bactromod), LGPL-3.0, used with the author's permission. */

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.resurgence.client.Config;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gamemode Switcher: F3+F4 and F3+N work when the client thinks you are not an operator. The server still decides. */
@Mixin(GameModeSwitcherScreen.class)
public abstract class GameModeSwitcherMixin {
    @WrapOperation(method = "switchToHoveredGameMode(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/debug/GameModeSwitcherScreen$GameModeIcon;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/permissions/PermissionCheck;check(Lnet/minecraft/server/permissions/PermissionSet;)Z"))
    private static boolean resurgence$noOpCheck(PermissionCheck check, PermissionSet permissions, Operation<Boolean> original) {
        return Config.get().gamemodeSwitcherEnabled || original.call(check, permissions);
    }
}
