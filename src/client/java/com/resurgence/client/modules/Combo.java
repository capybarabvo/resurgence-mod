package com.resurgence.client.modules;

import com.resurgence.client.Config;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;

/**
 * Hits landed on the same entity without being hit back. The server reports every damage, so a click that did
 * nothing (target still invulnerable, blocked by a plugin) is not counted.
 */
public final class Combo {
    private Combo() {}

    /** Servers older than 1.19.4 (behind ViaVersion) do not say who did the damage: a recent click is used instead. */
    private static final long CLICK_MS = 1000L;
    private static final int NOBODY = -1;

    private static int target = NOBODY;
    private static long clickedAt;
    private static int hits;
    private static long lastHitAt;

    public static void register() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            // The event also fires on the integrated server, for another player object.
            if (player == Minecraft.getInstance().player) {
                attacked(entity.getId(), System.currentTimeMillis());
            }
            return InteractionResult.PASS;
        });
    }

    /** Called by ClientPacketListenerMixin. */
    public static void onDamage(ClientboundDamageEventPacket packet) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            damaged(player.getId(), packet.entityId(), packet.sourceCauseId(),
                    packet.sourceType().is(DamageTypes.GENERIC), System.currentTimeMillis());
        }
    }

    static void attacked(int entity, long now) {
        if (entity != target) {
            target = entity;
            hits = 0;
        }
        clickedAt = now;
    }

    static void damaged(int me, int victim, int cause, boolean unknown, long now) {
        if (victim == me) {
            if ((cause != NOBODY && cause != me) || (cause == NOBODY && unknown)) {
                hits = 0; // falling, burning and drowning do not end a combo
            }
        } else if (victim == target && (cause == me || (cause == NOBODY && unknown)) && now - clickedAt <= CLICK_MS) {
            hits = count(now, Config.get().comboReset) + 1;
            lastHitAt = now;
        }
    }

    public static int count() {
        return count(System.currentTimeMillis(), Config.get().comboReset);
    }

    static int count(long now, int resetSeconds) {
        return resetSeconds > 0 && now - lastHitAt > resetSeconds * 1000L ? 0 : hits;
    }

    public static void clear() {
        target = NOBODY;
        hits = 0;
    }
}
