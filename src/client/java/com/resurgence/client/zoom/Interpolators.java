package com.resurgence.client.zoom;

/*
 * Ported from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with the
 * author's permission.
 */

import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/** Moves a value from its current position towards a target, one tick at a time. */
interface Interpolator {
    double tickInterpolation(double target, double current, double tickDelta);

    default double modifyInterpolation(double interpolation) {
        return interpolation;
    }

    default double modifyPrevInterpolation(double interpolation) {
        return interpolation;
    }

    boolean isSmooth();
}

/** Jumps straight to the target. */
final class InstantInterpolator implements Interpolator {
    static final InstantInterpolator INSTANCE = new InstantInterpolator();

    @Override
    public double tickInterpolation(double target, double current, double tickDelta) {
        return target;
    }

    @Override
    public boolean isSmooth() {
        return false;
    }
}

abstract class LinearInterpolator implements Interpolator {
    protected boolean goingIn = true;

    @Override
    public double tickInterpolation(double target, double current, double tickDelta) {
        if (target > current) {
            goingIn = true;
            return Math.min(current + timeIncrement(false, tickDelta, target, current), target);
        } else if (target < current) {
            goingIn = false;
            return Math.max(current - timeIncrement(true, tickDelta, target, current), target);
        }
        goingIn = true;
        return target;
    }

    @Override
    public boolean isSmooth() {
        return true;
    }

    abstract double timeIncrement(boolean zoomingOut, double tickDelta, double target, double current);
}

/** Takes a fixed number of seconds to go all the way. */
class TimedInterpolator extends LinearInterpolator {
    private final DoubleSupplier timeIn;
    private final DoubleSupplier timeOut;

    TimedInterpolator(DoubleSupplier timeIn, DoubleSupplier timeOut) {
        this.timeIn = timeIn;
        this.timeOut = timeOut;
    }

    @Override
    double timeIncrement(boolean zoomingOut, double tickDelta, double target, double current) {
        return tickDelta / (zoomingOut ? timeOut.getAsDouble() : timeIn.getAsDouble());
    }

    @Override
    public boolean isSmooth() {
        return (goingIn && timeIn.getAsDouble() > 0.0) || (!goingIn && timeOut.getAsDouble() > 0.0);
    }
}

/** Timed, with an easing curve for zooming in and another one for zooming out. */
final class TransitionInterpolator extends TimedInterpolator {
    private final Supplier<TransitionType> transitionIn;
    private final Supplier<TransitionType> transitionOut;
    private TransitionType active;
    private TransitionType inactive;
    private double prevTarget = 0.0;
    private boolean justSwapped = false;

    TransitionInterpolator(Supplier<TransitionType> transitionIn, Supplier<TransitionType> transitionOut,
                           DoubleSupplier timeIn, DoubleSupplier timeOut) {
        super(timeIn, timeOut);
        this.transitionIn = transitionIn;
        this.transitionOut = () -> transitionOut.get().opposite();
        this.active = transitionIn.get();
        this.inactive = transitionOut.get();
    }

    @Override
    public double tickInterpolation(double target, double current, double tickDelta) {
        double currentMod = current;

        if (target > current) {
            active = transitionIn.get();
            inactive = transitionOut.get();
            if (prevTarget < target && active.hasInverse()) {
                justSwapped = true;
                currentMod = active.inverse(inactive.apply(currentMod));
            }
        } else if (target < current) {
            active = transitionOut.get();
            inactive = transitionIn.get();
            if (prevTarget > target && active.hasInverse()) {
                justSwapped = true;
                currentMod = active.inverse(inactive.apply(currentMod));
            }
        }

        prevTarget = target;

        if (active == TransitionType.INSTANT) {
            return target;
        }
        return super.tickInterpolation(target, currentMod, tickDelta);
    }

    @Override
    public double modifyInterpolation(double interpolation) {
        return active.apply(interpolation);
    }

    @Override
    public double modifyPrevInterpolation(double interpolation) {
        if (justSwapped) {
            justSwapped = false;
            return active.inverse(inactive.apply(interpolation));
        }
        return interpolation;
    }

    @Override
    public boolean isSmooth() {
        return !justSwapped && super.isSmooth() && active != TransitionType.INSTANT;
    }
}

/** Eases towards the target: the further away it is, the faster it moves (used for the scroll wheel). */
final class SmoothInterpolator extends LinearInterpolator {
    private final DoubleSupplier smoothness;

    SmoothInterpolator(DoubleSupplier smoothness) {
        this.smoothness = smoothness;
    }

    @Override
    double timeIncrement(boolean zoomingOut, double tickDelta, double target, double current) {
        double diff = !zoomingOut ? target - current : current - target;
        return diff * smoothness.getAsDouble() / 0.05 * tickDelta;
    }

    @Override
    public double tickInterpolation(double target, double current, double tickDelta) {
        if (!isSmooth()) {
            return target;
        }
        return super.tickInterpolation(target, current, tickDelta);
    }

    @Override
    public boolean isSmooth() {
        return smoothness.getAsDouble() != 1.0;
    }
}
