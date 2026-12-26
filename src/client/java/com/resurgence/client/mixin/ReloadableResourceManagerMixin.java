package com.resurgence.client.mixin;

import com.resurgence.client.glass.GlassTextures;
import com.resurgence.client.sky.PackSkies;
import com.resurgence.client.styles.Styles;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** Styles: the chosen textures go on top of all resource packs, at the start of the game and after every change. */
@Mixin(ReloadableResourceManager.class)
public abstract class ReloadableResourceManagerMixin {
    @Shadow @Final private PackType type;

    @ModifyVariable(method = "createReload", at = @At("HEAD"), argsOnly = true)
    private List<PackResources> resurgence$styles(List<PackResources> packs) {
        PackResources styles = type == PackType.CLIENT_RESOURCES ? Styles.pack(packs) : null;
        if (styles == null) {
            return packs;
        }
        List<PackResources> all = new ArrayList<>(packs);
        all.add(styles);
        return all;
    }

    /** From here on the new resources are the ones in use. */
    @Inject(method = "createReload", at = @At("RETURN"))
    private void resurgence$reloaded(CallbackInfoReturnable<?> cir) {
        if (type == PackType.CLIENT_RESOURCES) {
            GlassTextures.invalidate();
            PackSkies.invalidate();
        }
    }
}
