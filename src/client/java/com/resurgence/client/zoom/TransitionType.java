package com.resurgence.client.zoom;

/*
 * Ported from Zoomify by isXander (https://github.com/isXander/Zoomify), LGPL-3.0, used with the
 * author's permission. The easing functions are https://easings.net.
 */

import java.util.function.DoubleUnaryOperator;

/** The 14 zoom transitions. apply() maps 0..1 to 0..1; inverse() is the reverse (not every curve has one). */
public enum TransitionType {
    INSTANT("Instant", t -> t, null),
    LINEAR("Linear", t -> t, null),
    EASE_IN_SINE("Ease in sine", t -> 1 - Math.cos(t * Math.PI / 2), x -> Math.acos(-(x - 1)) * 2 / Math.PI),
    EASE_OUT_SINE("Ease out sine", t -> Math.sin(t * Math.PI / 2), x -> Math.asin(x) * 2 / Math.PI),
    EASE_IN_OUT_SINE("Ease in/out sine", t -> -(Math.cos(Math.PI * t) - 1) / 2, null),
    EASE_IN_QUAD("Ease in quad", t -> t * t, Math::sqrt),
    EASE_OUT_QUAD("Ease out quad", t -> 1 - (1 - t) * (1 - t), x -> -(Math.sqrt(-(x - 1)) - 1)),
    EASE_IN_OUT_QUAD("Ease in/out quad", t -> t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2, null),
    EASE_IN_CUBIC("Ease in cubic", t -> t * t * t, x -> Math.pow(x, 1 / 3.0)),
    EASE_OUT_CUBIC("Ease out cubic", t -> 1 - Math.pow(1 - t, 3), x -> -Math.pow(-x + 1, 1.0 / 3.0) + 1),
    EASE_IN_OUT_CUBIC("Ease in/out cubic", t -> t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2, null),
    // Zoomify writes the offset as "1/1023" in Kotlin, which is integer division (= 0) and does not match
    // its own inverse. Here it is the real 1/1023, so apply() and inverse() agree.
    EASE_IN_EXP("Ease in exp",
            t -> t == 0.0 ? 0.0 : t == 1.0 ? 1.0 : Math.pow(2.0, 10.0 * t - K.LOG2_1023) - K.OFFSET,
            x -> x == 0.0 ? 0.0 : x == 1.0 ? 1.0 : Math.log(1023 * x + 1) / K.TEN_LN2),
    EASE_OUT_EXP("Ease out exp",
            t -> t == 0.0 ? 0.0 : t == 1.0 ? 1.0 : 1.0 - Math.pow(2.0, 10.0 - K.LOG2_1023 - 10.0 * t) + K.OFFSET,
            x -> x == 0.0 ? 0.0 : x == 1.0 ? 1.0
                    : -((Math.log(-((1023 * x - 1024) / 1023)) - K.TEN_LN2 + K.LN_1023) / K.TEN_LN2)),
    EASE_IN_OUT_EXP("Ease in/out exp",
            t -> t == 0.0 ? 0.0 : t == 1.0 ? 1.0
                    : t < 0.5 ? (Math.pow(2.0, 20.0 * t - K.LOG2_1023) - K.OFFSET) / 2
                    : 1.0 - (Math.pow(2.0, 20.0 * (1.0 - t) - K.LOG2_1023) - K.OFFSET) / 2,
            null);

    /** Constants shared by the exponential curves (a separate class so the enum constants can use them). */
    private static final class K {
        static final double LOG2_1023 = Math.log(1023.0) / Math.log(2.0);
        static final double TEN_LN2 = 10.0 * Math.log(2.0);
        static final double LN_1023 = Math.log(1023.0);
        static final double OFFSET = 1.0 / 1023.0;
    }

    public final String label;
    private final DoubleUnaryOperator apply;
    private final DoubleUnaryOperator inverse;

    TransitionType(String label, DoubleUnaryOperator apply, DoubleUnaryOperator inverse) {
        this.label = label;
        this.apply = apply;
        this.inverse = inverse;
    }

    public double apply(double t) {
        return apply.applyAsDouble(t);
    }

    public boolean hasInverse() {
        return inverse != null;
    }

    public double inverse(double x) {
        if (inverse == null) {
            throw new UnsupportedOperationException(name() + " has no inverse");
        }
        return inverse.applyAsDouble(x);
    }

    /** The curve used to zoom out when this one is picked for zooming in. */
    public TransitionType opposite() {
        return switch (this) {
            case INSTANT -> INSTANT;
            case LINEAR -> LINEAR;
            case EASE_IN_SINE -> EASE_OUT_SINE;
            case EASE_OUT_SINE -> EASE_IN_SINE;
            case EASE_IN_OUT_SINE -> EASE_IN_OUT_SINE;
            case EASE_IN_QUAD -> EASE_OUT_QUAD;
            case EASE_OUT_QUAD -> EASE_IN_QUAD;
            case EASE_IN_OUT_QUAD -> EASE_IN_OUT_QUAD;
            case EASE_IN_CUBIC -> EASE_OUT_CUBIC;
            case EASE_OUT_CUBIC -> EASE_IN_CUBIC;
            case EASE_IN_OUT_CUBIC -> EASE_IN_OUT_CUBIC;
            case EASE_IN_EXP -> EASE_OUT_EXP;
            case EASE_OUT_EXP -> EASE_IN_EXP;
            case EASE_IN_OUT_EXP -> EASE_IN_OUT_EXP;
        };
    }
}
