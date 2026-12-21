package com.resurgence.client.mixin;

/*
 * Hooks taken from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with
 * the author's permission (the Minecraft 1.21.11 version).
 */

import com.resurgence.client.Config;
import com.resurgence.client.zoom.Zoom;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiMixin {
    /** Secondary zoom can hide the whole HUD while it is on. */
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void resurgence$hideHudWhileSecondaryZoom(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (Zoom.isSecondaryZooming() && Config.get().zoomSecondaryHideHud) {
            ci.cancel();
        }
    }

    /** The black spyglass overlay: shown according to the "overlay visibility" option. */
    @Redirect(method = "renderCameraOverlays",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isScoping()Z"),
            require = 0)
    private boolean resurgence$spyglassOverlay(LocalPlayer player) {
        return Zoom.shouldRenderOverlay(player, player.isScoping());
    }
}
