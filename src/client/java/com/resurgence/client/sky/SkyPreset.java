package com.resurgence.client.sky;

/** The ready-made skies. The order is the PRESET number in sky.fsh. */
public enum SkyPreset {
    AURORA("Aurora", 0.020f, 0.070f, 0.110f),
    NEBULA("Nebula", 0.090f, 0.055f, 0.170f),
    GALAXY("Milky Way", 0.030f, 0.036f, 0.070f),
    SPACE("Deep Space", 0.010f, 0.015f, 0.036f),
    BLACK_HOLE("Black Hole", 0.006f, 0.006f, 0.014f),
    SUNSET("Golden Hour", 0.960f, 0.510f, 0.300f),
    SYNTHWAVE("Synthwave", 0.420f, 0.060f, 0.360f),
    SEA("Deep Sea", 0.015f, 0.160f, 0.260f),
    CANDY("Cotton Candy", 1.000f, 0.740f, 0.800f),
    STORM("Thunderstorm", 0.150f, 0.165f, 0.200f),
    RAIN("Digital Rain", 0.000f, 0.060f, 0.036f),
    PLANET("Ringed Planet", 0.060f, 0.120f, 0.250f);

    public final String label;
    /** Color at the horizon, for the fog in front of it. */
    final float[] horizon;

    SkyPreset(String label, float r, float g, float b) {
        this.label = label;
        this.horizon = new float[] {r, g, b};
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Null for anything else that can be chosen: nothing, or a resource pack. */
    public static SkyPreset byId(String id) {
        for (SkyPreset p : values()) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        return null;
    }
}
