package com.resurgence.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Whether a click would hit something right now. There is no distance in here: the game looks for the entity under
 * the crosshair in every frame, as far as the reach of the player and the range of the weapon go, and this asks for the
 * result with the same rules as Minecraft.startAttack. It shows nothing that a click would not.
 */
public final class AttackReach {
    private AttackReach() {}

    public static final String[] WHO = {"Everything", "Living", "Players"};

    /** The entity that a click would hit, or null. */
    public static Entity target(Minecraft mc, int who) {
        LocalPlayer player = mc.player;
        if (player == null || !(mc.hitResult instanceof EntityHitResult hit)) {
            return null;
        }
        Entity e = hit.getEntity();
        if (e.isRemoved() || !e.isAttackable() || e instanceof LivingEntity l && !l.isAlive()
                || who == 1 && !(e instanceof LivingEntity) || who == 2 && !(e instanceof Player)) {
            return null;
        }
        // Spears cannot hit what is too close, though the crosshair is on it.
        AttackRange range = player.getMainHandItem().get(DataComponents.ATTACK_RANGE);
        return range == null || range.isInRange(player, hit.getLocation()) ? e : null;
    }

    /** The weapon is back at its full strength. */
    public static boolean charged(LocalPlayer player) {
        return player.getAttackStrengthScale(0f) >= 1f && !player.cannotAttackWithItem(player.getMainHandItem(), 0);
    }
}
