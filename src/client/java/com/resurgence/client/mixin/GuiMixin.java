package com.resurgence.client.mixin;

/*
 * Hooks taken from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with
 * the author's permission (the Minecraft 1.21.11 version).
 */

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.resurgence.client.Config;
import com.resurgence.client.zoom.Zoom;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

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
        Config cfg = Config.get();
        if (cfg.overlaysEnabled && !cfg.overlaysSpyglass) {
            return false;
        }
        return Zoom.shouldRenderOverlay(player, player.isScoping());
    }

    /** Overlays: no carved pumpkin in front of the camera. Other items with an overlay keep theirs. */
    @WrapOperation(method = "renderCameraOverlays",
            at = @At(value = "INVOKE", target = "Ljava/util/Optional;isPresent()Z"))
    private boolean resurgence$pumpkinOverlay(Optional<Identifier> overlay, Operation<Boolean> original) {
        Config cfg = Config.get();
        return original.call(overlay)
                && !(cfg.overlaysEnabled && !cfg.overlaysPumpkin && overlay.get().getPath().contains("pumpkin"));
    }
}
