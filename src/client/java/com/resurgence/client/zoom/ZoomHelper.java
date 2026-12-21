package com.resurgence.client.zoom;

/*
 * Ported from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with the
 * author's permission.
 */

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

/**
 * Keeps the state of one zoom: the "initial" zoom (key down / up) and the scroll steps on top of it,
 * both animated, and turns them into one FOV divisor. Does not use Minecraft, so it can be tested alone.
 */
public final class ZoomHelper {
    private final Interpolator initialInterpolator;
    private final Interpolator scrollInterpolator;
    private final IntSupplier initialZoom;
    private final IntSupplier zoomPerStep;
    private final IntSupplier maxScrollTiers;

    private double prevInitial = 0.0;
    private double initial = 0.0;
    private boolean zoomingLastTick = false;
    private double prevScroll = 0.0;
    private double scroll = 0.0;
    private int lastScrollTier = 0;
    private boolean resetting = false;
    private double resetMultiplier = 0.0;

    ZoomHelper(Interpolator initialInterpolator, Interpolator scrollInterpolator,
               IntSupplier initialZoom, IntSupplier zoomPerStep, IntSupplier maxScrollTiers) {
        this.initialInterpolator = initialInterpolator;
        this.scrollInterpolator = scrollInterpolator;
        this.initialZoom = initialZoom;
        this.zoomPerStep = zoomPerStep;
        this.maxScrollTiers = maxScrollTiers;
    }

    /** The normal zoom: eased in and out, with scroll steps. */
    public static ZoomHelper regular(java.util.function.Supplier<TransitionType> in,
                                     java.util.function.Supplier<TransitionType> out,
                                     DoubleSupplier timeIn, DoubleSupplier timeOut,
                                     IntSupplier initialZoom, IntSupplier zoomPerStep, IntSupplier maxSteps,
                                     IntSupplier scrollSmoothnessPercent) {
        return new ZoomHelper(
                new TransitionInterpolator(in, out, timeIn, timeOut),
                new SmoothInterpolator(() -> lerp(scrollSmoothnessPercent.getAsInt() / 100.0, 1.0, 0.1)),
                initialZoom, zoomPerStep, maxSteps);
    }

    /** The secondary zoom: only in and out, over a long time, no scrolling. */
    public static ZoomHelper secondary(DoubleSupplier timeIn, DoubleSupplier timeOut, IntSupplier amount) {
        return new ZoomHelper(new TimedInterpolator(timeIn, timeOut), InstantInterpolator.INSTANCE,
                amount, () -> 100, () -> 0);
    }

    static double lerp(double alpha, double a, double b) {
        return a + alpha * (b - a);
    }

    /** One game tick (20 per second). */
    public void tick(boolean zooming, int scrollTiers) {
        tickInitial(zooming, 0.05);
        tickScroll(scrollTiers, 0.05);
    }

    private void tickInitial(boolean zooming, double lastFrameDuration) {
        if (zooming && !zoomingLastTick) {
            resetting = false;
        }
        double target = zooming ? 1.0 : 0.0;
        prevInitial = initial;
        initial = initialInterpolator.tickInterpolation(target, initial, lastFrameDuration);
        prevInitial = initialInterpolator.modifyPrevInterpolation(prevInitial);
        if (!initialInterpolator.isSmooth()) {
            prevInitial = initial;
        }
        zoomingLastTick = zooming;
    }

    private void tickScroll(int scrollTiers, double lastFrameDuration) {
        if (scrollTiers > lastScrollTier) {
            resetting = false;
        }
        int max = maxScrollTiers.getAsInt();
        double target = max > 0 ? (double) scrollTiers / max : 0.0;

        prevScroll = scroll;
        scroll = scrollInterpolator.tickInterpolation(target, scroll, lastFrameDuration);
        prevScroll = scrollInterpolator.modifyPrevInterpolation(prevScroll);
        if (!initialInterpolator.isSmooth()) { // kept exactly like the original
            prevInitial = initial;
        }
        lastScrollTier = scrollTiers;
    }

    /** How many times the FOV is divided right now. 1.0 = no zoom. partialTick is 0..1 inside a tick. */
    public double getZoomDivisor(float partialTick) {
        double baseDivisor = 1 / initialMultiplier(partialTick);

        double scrollT;
        if (resetting) {
            scrollT = 0.0;
        } else if (scrollInterpolator.isSmooth()) {
            scrollT = scrollInterpolator.modifyInterpolation(lerp(partialTick, prevScroll, scroll));
        } else {
            scrollT = scroll;
        }

        // zoomPerStep is a percentage: 150 = every scroll step multiplies the zoom by 1.5
        double stepMultiplier = zoomPerStep.getAsInt() / 100.0;
        double currentStep = scrollT * maxScrollTiers.getAsInt();
        double raw = baseDivisor * Math.pow(stepMultiplier, currentStep);
        double result = Math.max(0.5, Math.min(500.0, raw));

        if (initial == 0.0 && scroll == 0.0) {
            resetting = false;
        }
        if (!resetting) {
            resetMultiplier = 1 / result;
        }
        return result;
    }

    private double initialMultiplier(float partialTick) {
        double t = initialInterpolator.isSmooth()
                ? initialInterpolator.modifyInterpolation(lerp(partialTick, prevInitial, initial))
                : initial;
        return lerp(t, 1.0, !resetting ? 1 / (double) initialZoom.getAsInt() : resetMultiplier);
    }

    /** Called while not zooming: the scroll steps fall back to zero smoothly from the current zoom. */
    public void reset() {
        if (!resetting && scroll > 0.0) {
            resetting = true;
            scroll = 0.0;
            prevScroll = 0.0;
        }
    }

    public void setToZero() {
        initial = 0.0;
        prevInitial = 0.0;
        zoomingLastTick = false;
        scroll = 0.0;
        prevScroll = 0.0;
        lastScrollTier = 0;
        resetting = false;
    }
}
