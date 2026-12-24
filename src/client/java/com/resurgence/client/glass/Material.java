package com.resurgence.client.glass;

/**
 * How a piece of glass looks. Everything but the color goes from 0 to 1.
 *
 * @param tint       color of the glass itself, 0xAARRGGBB
 * @param frost      0 = clear, 1 = milky
 * @param refraction how much the edge bends what is behind
 * @param rim        light on the edge
 * @param dark       how bright the darkest thing behind the glass still looks
 * @param bright     how bright the brightest thing behind the glass may look
 * @param shadow     soft shadow around it
 */
public record Material(int tint, float frost, float refraction, float rim, float dark, float bright, float shadow) {
    public Material withTint(int argb) {
        return new Material(argb, frost, refraction, rim, dark, bright, shadow);
    }

    public Material withRim(float v) {
        return new Material(tint, frost, refraction, v, dark, bright, shadow);
    }

    public Material withoutShadow() {
        return new Material(tint, frost, refraction, rim, dark, bright, 0f);
    }

    /** The three values that travel in one short of the vertex. */
    int packedTone() {
        return five(dark) | five(bright) << 5 | five(shadow) << 10;
    }

    private static int five(float v) {
        return Math.round(Math.max(0f, Math.min(1f, v)) * 31f);
    }
}
