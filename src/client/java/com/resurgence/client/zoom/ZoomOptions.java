package com.resurgence.client.zoom;

/** The choices of the Zoom module (the enums of Zoomify's settings). */
public final class ZoomOptions {
    private ZoomOptions() {}

    /** Hold the key to zoom, or press it once to switch zoom on and off. */
    public enum KeyBehaviour {
        HOLD("Hold"), TOGGLE("Toggle");

        public final String label;

        KeyBehaviour(String label) {
            this.label = label;
        }
    }

    /** How the zoom works together with the vanilla spyglass. */
    public enum SpyglassBehaviour {
        COMBINE("Combine"),
        OVERRIDE("Override"),
        ONLY_ZOOM_WHILE_HOLDING("Only while holding"),
        ONLY_ZOOM_WHILE_CARRYING("Only while carrying");

        public final String label;

        SpyglassBehaviour(String label) {
            this.label = label;
        }
    }

    /** When the black spyglass overlay is drawn. */
    public enum OverlayVisibility {
        NEVER("Never"), HOLDING("Holding"), CARRYING("Carrying"), ALWAYS("Always");

        public final String label;

        OverlayVisibility(String label) {
            this.label = label;
        }
    }

    /** When the spyglass sounds are played. */
    public enum SoundBehaviour {
        NEVER("Never"), ALWAYS("Always"), ONLY_SPYGLASS("Only spyglass"), WITH_OVERLAY("With overlay");

        public final String label;

        SoundBehaviour(String label) {
            this.label = label;
        }
    }
}
