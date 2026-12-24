package com.resurgence.client.cosmetics;

import java.util.Arrays;

/**
 * The shape of one cape: a strip that hangs from the shoulders, in sixteenths of a block, as the body sees it.
 * side: to the left of the player, down: from the neck to the feet, out: away from the back.
 * Own code; the idea of a cape that waves is from Wavey Capes by tr7zw (https://github.com/tr7zw/WaveyCapes).
 */
public final class CapeCloth {
    public static final int ROWS = 16;
    private static final int STEPS = 4;
    private static final double DT = 1.0 / STEPS;
    private static final double GRAVITY = 1.28;
    /** How fast the cloth takes on the speed of the air; the angle at which it flies is this against the gravity. */
    private static final double DRAG = 0.28;
    /** From the middle of the player to the inner side of the cape. */
    static final double BACK = 2;
    /** The part of the head that sticks out behind the back. */
    private static final double HEAD = 2.3;

    /** How it behaves, all in percent. */
    public record Feel(int wind, int flight, int weight, int stiffness, boolean sideways) {}

    /**
     * What happened in this tick.
     * @param forward and up and left: blocks moved, as the body faces
     * @param turn degrees the body turned to the right
     * @param pitch radians the body leans forward: 0 stands, half pi swims
     */
    public record Move(double forward, double up, double left, double turn, double pitch, boolean water) {}

    private final double[] at = new double[3 * (ROWS + 1)];
    private final double[] speed = new double[at.length];
    private final double[] before = new double[at.length];
    private double phase;
    private double breeze;

    public CapeCloth() {
        reset();
    }

    public void reset() {
        for (int i = 0; i <= ROWS; i++) {
            at[i * 3] = 0;
            at[i * 3 + 1] = i;
            at[i * 3 + 2] = i * 0.1;
        }
        Arrays.fill(speed, 0);
        System.arraycopy(at, 0, before, 0, at.length);
    }

    public void tick(Move m, Feel f) {
        if (m.forward * m.forward + m.up * m.up + m.left * m.left > 64) { // a teleport is no wind
            reset();
            return;
        }
        System.arraycopy(at, 0, before, 0, at.length);
        turn(Math.toRadians(clamp(m.turn, 60)) * 0.7, f.sideways);

        double cos = Math.cos(m.pitch);
        double sin = Math.sin(m.pitch);
        double gravity = GRAVITY * f.weight / 100.0 * (m.water ? 0.25 : 1);
        double drag = DRAG * (m.water ? 1.6 : 1);
        double flight = 12.5 * f.flight / 100.0 * (m.water ? 0.5 : 1);
        double windDown = soft(m.forward * sin + m.up * cos) * flight;
        double windOut = soft(m.forward * cos - m.up * sin) * flight;
        double windSide = f.sideways ? soft(-m.left) * flight : 0;
        double fast = Math.sqrt(windDown * windDown + windOut * windOut + windSide * windSide);
        double calm = f.wind / 100.0;
        double slow = m.water ? 0.4 : 1;

        for (int s = 0; s < STEPS; s++) {
            phase += DT * slow * (0.16 + Math.min(1.1, fast * 0.13));
            breeze += DT * slow * 0.045;
            double gust = calm * (0.45 + 0.4 * Math.sin(breeze) + 0.25 * Math.sin(breeze * 2.7 + 1));
            step(gravity * cos, -gravity * sin, drag, windDown, windOut + gust, windSide,
                    calm * (0.55 + fast * 0.24), f.stiffness / 100.0, f.sideways);
        }
    }

    private void step(double pullDown, double pullOut, double drag, double windDown, double windOut, double windSide,
                      double ripple, double stiff, boolean sideways) {
        double[] old = at.clone();
        for (int i = 1; i <= ROWS; i++) {
            int k = i * 3;
            double wave = ripple * Math.sin(phase * 2 - i * 0.62) * Math.min(1, i / 5.0);
            double across = sideways ? ripple * 0.3 * Math.sin(phase * 1.3 - i * 0.4 + 2) : 0;
            speed[k] += ((windSide + across - speed[k]) * drag - (sideways ? 0 : at[k])) * DT;
            speed[k + 1] += (pullDown + (windDown - speed[k + 1]) * drag) * DT;
            speed[k + 2] += (pullOut + (windOut + wave - speed[k + 2]) * drag) * DT;
            for (int a = 0; a < 3; a++) {
                at[k + a] += speed[k + a] * DT;
            }
        }
        for (int n = 0; n < 5; n++) {
            for (int i = 2; i <= ROWS; i++) { // cloth does not fold: each part would like to go on like the one above it
                int k = i * 3;
                for (int a = 0; a < 3; a++) {
                    at[k + a] += (2 * at[k - 3 + a] - at[k - 6 + a] - at[k + a]) * (0.02 + 0.25 * stiff);
                }
            }
            outside();
            for (int i = 1; i <= ROWS; i++) {
                length(i, i == 1 ? 1 : 0.5);
            }
        }
        for (int i = 1; i <= ROWS; i++) {
            length(i, 1);
        }
        for (int k = 3; k < at.length; k++) {
            speed[k] = (at[k] - old[k]) / DT;
        }
    }

    /** Never into the back, the legs or the head. */
    private void outside() {
        for (int i = 1; i <= ROWS; i++) {
            int k = i * 3;
            double down = at[k + 1];
            double least = down < 0 ? Math.min(HEAD, -down) : Math.min(i, down) * 0.07;
            if (at[k + 2] < least) {
                at[k + 2] = least;
            }
            at[k] = clamp(at[k], i * 0.6);
        }
    }

    /** Puts part i one sixteenth from the one above it. @param share how much of it the lower one moves */
    private void length(int i, double share) {
        int k = i * 3;
        double x = at[k] - at[k - 3];
        double y = at[k + 1] - at[k - 2];
        double z = at[k + 2] - at[k - 1];
        double l = Math.sqrt(x * x + y * y + z * z);
        if (l < 1e-6) {
            at[k + 1] = at[k - 2] + 1;
            return;
        }
        double off = (1 - l) / l;
        for (int a = 0; a < 3; a++) {
            double d = (a == 0 ? x : a == 1 ? y : z) * off;
            at[k + a] += d * share;
            at[k - 3 + a] -= d * (1 - share);
        }
    }

    /** The body turned, the cloth stayed where it was. */
    private void turn(double angle, boolean sideways) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        for (int i = 1; sideways && i <= ROWS; i++) {
            int k = i * 3;
            double x = at[k];
            double z = at[k + 2] + BACK;
            at[k] = x * cos - z * sin * i / ROWS;
            at[k + 2] = Math.max(0, z * cos + x * sin - BACK);
        }
    }

    /** Fast is fast: twice the speed does not blow twice as hard. */
    private static double soft(double v) {
        return v / (1 + Math.abs(v) * 0.7);
    }

    private static double clamp(double v, double most) {
        return Math.max(-most, Math.min(most, v));
    }

    /** side, down, out of the seventeen rows. */
    public float[] shape(float partial) {
        float[] p = new float[at.length];
        for (int i = 0; i < p.length; i++) {
            p[i] = (float) (before[i] + (at[i] - before[i]) * partial);
        }
        return p;
    }

    /**
     * The shape without a simulation, from the angles of the game.
     * @param bend 0: a board like in the game, 1: hangs at the top and flies at the bottom
     */
    public static float[] still(float flap, float lean, float leanSide, float bend, float ripple, float time) {
        float[] p = new float[3 * (ROWS + 1)];
        double all = Math.toRadians(6 + lean / 2 + flap);
        double side = Math.toRadians(-leanSide / 2);
        for (int i = 1; i <= ROWS; i++) {
            double part = (i - 0.5) / ROWS;
            double a = all * (1 - bend + bend * (0.35 + 1.2 * part)) + ripple * 0.09 * part * Math.sin(time * 0.12 - i * 0.5);
            a = Math.max(0.03, Math.min(2.8, a));
            int k = i * 3;
            p[k] = (float) (p[k - 3] + Math.sin(side));
            p[k + 1] = (float) (p[k - 2] + Math.cos(a) * Math.cos(side));
            p[k + 2] = (float) (p[k - 1] + Math.sin(a) * Math.cos(side));
        }
        return p;
    }
}
