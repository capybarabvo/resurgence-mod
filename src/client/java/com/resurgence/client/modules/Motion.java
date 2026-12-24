package com.resurgence.client.modules;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Speed of the player from the positions of the last ticks, so it also works in boats, on horses and with elytra. */
public final class Motion {
    private Motion() {}

    private static final int TICKS = 5; // averaged, otherwise the number jumps with every step
    private static final double TELEPORT = 20.0; // blocks in one tick

    private static final double[] FLAT = new double[TICKS];
    private static final double[] FULL = new double[TICKS];
    private static int next;
    private static Vec3 last;

    static void tick(LocalPlayer player) {
        if (player == null) {
            clear();
        } else {
            moved(player.position());
        }
    }

    static void moved(Vec3 now) {
        Vec3 d = last == null ? Vec3.ZERO : now.subtract(last);
        last = now;
        if (d.length() > TELEPORT) {
            d = Vec3.ZERO;
        }
        FLAT[next] = d.horizontalDistance();
        FULL[next] = d.length();
        next = (next + 1) % TICKS;
    }

    /** Blocks (metres) per second. */
    public static double speed(boolean vertical) {
        double sum = 0;
        for (double d : vertical ? FULL : FLAT) {
            sum += d;
        }
        return sum / TICKS * 20.0;
    }

    static void clear() {
        last = null;
        java.util.Arrays.fill(FLAT, 0);
        java.util.Arrays.fill(FULL, 0);
    }
}
