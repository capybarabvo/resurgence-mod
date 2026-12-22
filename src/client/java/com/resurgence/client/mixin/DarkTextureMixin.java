package com.resurgence.client.mixin;

import com.resurgence.client.darkmode.DarkMode;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Dark Mode: every draw, vanilla or modded, gets its texture here by name. */
@Mixin(TextureManager.class)
public abstract class DarkTextureMixin {
    @ModifyVariable(method = "getTexture", at = @At("HEAD"), argsOnly = true)
    private Identifier resurgence$darkTexture(Identifier id) {
        return DarkMode.texture(id);
    }
}
