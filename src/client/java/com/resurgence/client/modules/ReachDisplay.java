package com.resurgence.client.modules;

import com.resurgence.client.Config;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Remembers how far away the last entity you attacked was: from your eyes to the point you hit. */
public final class ReachDisplay {
    private ReachDisplay() {}

    private static double last = 0.0;
    private static long lastAt = Long.MIN_VALUE;

    public static void register() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            // The event also fires on the integrated server, for another player object.
            if (player == Minecraft.getInstance().player) {
                last = distance(player, entity);
                lastAt = System.currentTimeMillis();
            }
            return InteractionResult.PASS;
        });
    }

    private static double distance(Player player, Entity target) {
        Vec3 eyes = player.getEyePosition();
        if (Minecraft.getInstance().hitResult instanceof EntityHitResult hit && hit.getEntity() == target) {
            return eyes.distanceTo(hit.getLocation());
        }
        return Math.sqrt(target.getBoundingBox().distanceToSqr(eyes));
    }

    /** False when "hide after" has passed since the last attack (or there was none yet). */
    public static boolean visible() {
        int seconds = Config.get().reachHideAfter;
        return seconds <= 0 || (lastAt != Long.MIN_VALUE && System.currentTimeMillis() - lastAt <= seconds * 1000L);
    }

    public static String text() {
        return format(last, Config.get().reachDecimals);
    }

    /** Widest usual value, so the box does not change size with every hit. */
    public static String sample() {
        return format(0.0, Config.get().reachDecimals);
    }

    static String format(double blocks, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", blocks);
    }

    public static void clear() {
        last = 0.0;
        lastAt = Long.MIN_VALUE;
    }
}
