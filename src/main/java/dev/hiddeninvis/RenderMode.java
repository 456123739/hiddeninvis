package dev.hiddeninvis;

/**
 * How an invisible player is rendered on the client.
 */
public enum RenderMode {
    /** Keep vanilla behaviour (armour, held items and capes stay visible). Use as a kill switch. */
    VANILLA,
    /** Completely invisible: body, armour, cape, held items and every modded attachment are skipped. */
    FULL,
    /**
     * Optical camouflage: the body is not drawn, the background behind it refracts like hot air
     * (screen-space shimmer). Falls back to a translucent shimmer when a shader pack is active.
     */
    OPTICAL
}
