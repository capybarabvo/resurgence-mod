package com.resurgence.client.cosmetics;

import com.resurgence.client.Config;

/** The swinging of a weapon on a back, like a cape: a spring for forward and back, and one for the sides. */
public final class Sway {
    private final double[] angle = new double[2];
    private final double[] speed = new double[2];
    private final double[] before = new double[2];

    /** @param forward and side: blocks moved in this tick, as the body faces; left is positive */
    void tick(double forward, double side, Config c) {
        double[][] limits = {{-c.cosmeticMaxOut, c.cosmeticMaxIn}, {-c.cosmeticMaxSide, c.cosmeticMaxSide}};
        double[] target = {-forward * c.cosmeticForce, side * c.cosmeticForce};
        for (int i = 0; i < 2; i++) {
            before[i] = angle[i];
            double lo = limits[i][0];
            double hi = limits[i][1];
            double to = Math.max(lo, Math.min(hi, target[i]));
            speed[i] = (speed[i] + (to - angle[i]) * c.cosmeticSpring / 100.0) * c.cosmeticFriction / 100.0;
            angle[i] += speed[i];
            if (angle[i] > hi || angle[i] < lo) { // a hard stop, or it would go through the body
                angle[i] = Math.max(lo, Math.min(hi, angle[i]));
                speed[i] = 0;
            }
        }
    }

    /** 0: forward and back (negative is away from the body), 1: to the sides; in degrees. */
    float at(int axis, float partial) {
        return (float) (before[axis] + (angle[axis] - before[axis]) * partial);
    }
}
