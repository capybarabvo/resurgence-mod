package com.resurgence.client.modules;

import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

/** Where Side Shield, Shield Status and Shield Image meet the game: every shield passes here while it is prepared for drawing. */
public final class Shields {
    private Shields() {}

    private static ShieldStatus.Renderer renderer;

    public static void prepare(ItemStackRenderState state, ItemStackRenderState.LayerRenderState layer, ItemStack stack,
                               ItemDisplayContext context, ItemOwner owner, ShieldSpecialRenderer vanilla) {
        Config c = Config.get();
        if (!c.sideShieldEnabled && !c.shieldStatusEnabled && !c.shieldImageEnabled || !(stack.getItem() instanceof ShieldItem)) {
            return;
        }
        LivingEntity holder = owner == null ? null : owner.asLivingEntity();
        if (holder == null && (context.firstPerson() || context == ItemDisplayContext.GUI)) {
            holder = Minecraft.getInstance().player;
        }
        if (c.sideShieldEnabled) {
            ItemTransform t = SideShield.transform(context, holder != null && holder.isUsingItem() && holder.getUseItem() == stack);
            if (t != null) {
                layer.setTransform(t);
            }
        }
        if (c.shieldStatusEnabled || c.shieldImageEnabled) {
            if (renderer == null || renderer.vanilla() != vanilla) { // a resource reload makes a new one
                renderer = new ShieldStatus.Renderer(vanilla);
            }
            Player player = holder instanceof Player p ? p : null;
            int color = ShieldStatus.color(player, stack);
            boolean knockedOut = c.shieldImageEnabled && player != null && ShieldStatus.cooldown(player, stack) > 0f;
            layer.setupSpecialModel(renderer, new ShieldStatus.Look(vanilla.extractArgument(stack), color, c.shieldStatusGray && color != -1,
                    ShieldImage.picture(player, knockedOut)));
            // Inventory icons are drawn once and kept: these have to follow the state.
            state.appendModelIdentityElement(renderer);
            state.setAnimated();
        }
    }
}
