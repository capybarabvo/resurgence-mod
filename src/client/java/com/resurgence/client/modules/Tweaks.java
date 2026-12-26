package com.resurgence.client.modules;

/*
 * Behaviour of BactroMod by Bactrosaurus (https://github.com/Bactrosaurus/bactromod), LGPL-3.0, used with
 * the author's permission. The hooks are in the mixin package; see THIRD_PARTY_NOTICES.txt.
 */

import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.fog.environment.BlindnessFogEnvironment;
import net.minecraft.client.renderer.fog.environment.DarknessFogEnvironment;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.client.renderer.fog.environment.PowderedSnowFogEnvironment;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;

/** What the small visual modules do: Fullbright, Fog, Low Shield, Item Scaling, and the sizes of the Styles tab. */
public final class Tweaks {
    private Tweaks() {}

    /** Fullbright: ambient light of the light map, from the vanilla value (level 1) to fully lit (level 15). */
    public static float ambientLight(float vanilla) {
        Config c = Config.get();
        return c.fullbrightEnabled ? brighten(vanilla, c.fullbrightLevel) : vanilla;
    }

    static float brighten(float vanilla, int level) {
        float s = (level - 1) / 14f;
        return vanilla + (1f - vanilla) * s * s * s;
    }

    /** Fog: pushes the fog of a hidden kind infinitely far away. */
    public static void applyFog(FogEnvironment env, FogData fog, int renderDistanceChunks) {
        Config c = Config.get();
        if (!c.fogEnabled || fogShown(c, env)) {
            return;
        }
        fog.environmentalStart = Float.MAX_VALUE;
        fog.environmentalEnd = Float.MAX_VALUE;
        fog.renderDistanceStart = Float.MAX_VALUE;
        fog.renderDistanceEnd = Float.MAX_VALUE;
        if (env instanceof AtmosphericFogEnvironment || env instanceof BlindnessFogEnvironment
                || env instanceof DarknessFogEnvironment) {
            fog.skyEnd = Math.clamp(renderDistanceChunks * 16f, 32f, 512f);
            fog.cloudEnd = Minecraft.getInstance().options.cloudRange().get() * 16;
        }
    }

    private static boolean fogShown(Config c, FogEnvironment env) {
        if (env instanceof AtmosphericFogEnvironment) return c.fogAtmospheric;
        if (env instanceof WaterFogEnvironment) return c.fogWater;
        if (env instanceof LavaFogEnvironment) return c.fogLava;
        if (env instanceof PowderedSnowFogEnvironment) return c.fogPowderSnow;
        if (env instanceof BlindnessFogEnvironment) return c.fogBlindness;
        if (env instanceof DarknessFogEnvironment) return c.fogDarkness;
        return true;
    }

    public static final String[] TOTEM_SIZES = {"Normal", "Small", "Very small"};
    public static final String[] TOTEM_POPS = {"Normal", "Fast", "Off"};
    /** The sizes of Awerial's Pack Editor (MIT License): 0.4 and 0.25 instead of the 0.68 of the game. */
    private static final float SMALL = 0.4f / 0.68f;
    private static final float VERY_SMALL = 0.25f / 0.68f;

    private static float styleSize(Config c, ItemStack stack) {
        if (stack.is(Items.TOTEM_OF_UNDYING)) {
            return c.textureTotemSize == 0 ? 1f : c.textureTotemSize == 1 ? SMALL : VERY_SMALL;
        }
        return c.textureSmallGapples && (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE))
                || c.textureSmallPearls && stack.is(Items.ENDER_PEARL) ? SMALL : 1f;
    }

    /** Low Shield, Item Scaling and the sizes of the Styles tab: moves / shrinks an item held in first person. */
    public static void transformHeldItem(ItemStack stack, PoseStack pose) {
        Config c = Config.get();
        if (c.lowShieldEnabled && stack.getItem() instanceof ShieldItem) {
            pose.translate(0f, c.lowShieldOffset / 100f, 0f);
        }
        if (c.textureSmallShield && stack.getItem() instanceof ShieldItem) { // where Awerial's small shield is
            pose.translate(-2.5f / 16f, -3.6f / 16f, -2f / 16f);
            pose.scale(0.8f, 0.8f, 0.8f);
        }
        float size = styleSize(c, stack);
        if (size != 1f) {
            pose.scale(size, size, size);
        }
        if (c.itemScaleEnabled) {
            int percent = c.itemScale(stack.getItem().getDescriptionId());
            if (percent != 100) {
                float s = percent / 100f;
                pose.scale(s, s, s);
            }
        }
    }
}
