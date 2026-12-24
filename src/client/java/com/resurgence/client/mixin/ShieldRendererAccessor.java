package com.resurgence.client.mixin;

import net.minecraft.client.model.object.equipment.ShieldModel;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.resources.model.MaterialSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ShieldSpecialRenderer.class)
public interface ShieldRendererAccessor {
    @Accessor("model")
    ShieldModel resurgence$model();

    @Accessor("materials")
    MaterialSet resurgence$materials();
}
