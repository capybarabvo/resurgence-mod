package com.resurgence.client.mixin;

import com.resurgence.client.darkmode.DarkMode;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dark Mode: GUI sprites (buttons, slots, progress arrows...) live in an atlas with their dark copies. */
@Mixin(TextureAtlas.class)
public abstract class DarkSpriteMixin {
    @Inject(method = "getSprite", at = @At("HEAD"), cancellable = true)
    private void resurgence$darkSprite(Identifier id, CallbackInfoReturnable<TextureAtlasSprite> cir) {
        Identifier dark = DarkMode.sprite(id);
        if (dark == null) {
            return;
        }
        // The dark name is not in the map, so this call goes straight to the atlas.
        TextureAtlasSprite sprite = ((TextureAtlas) (Object) this).getSprite(dark);
        if (sprite.contents().name().equals(dark)) { // another atlas answers with its "missing" sprite
            cir.setReturnValue(sprite);
        }
    }
}
