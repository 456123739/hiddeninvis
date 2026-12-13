package dev.hiddeninvis.client;

import dev.hiddeninvis.RenderMode;

/**
 * Client copy of the server settings. Falls back to sane defaults so the mod also works on a
 * server that does not have it installed (or before the sync packet arrives).
 */
public final class ClientSettings {

    private static volatile RenderMode mode = RenderMode.OPTICAL;
    private static volatile float opticalStrength = 0.030F;
    private static volatile float opticalOpacity = 1.0F;
    private static volatile float opticalEdgeSoftness = 14.0F;
    private static volatile boolean hideParticles = true;
    private static volatile float particleHideRadius = 1.5F;

    private ClientSettings() {
    }

    public static void apply(RenderMode newMode, float newStrength, float newOpacity, float newEdgeSoftness,
                             boolean newHideParticles, float newRadius) {
        mode = newMode == null ? RenderMode.OPTICAL : newMode;
        opticalStrength = clamp(newStrength, 0.0F, 0.08F);
        opticalOpacity = clamp(newOpacity, 0.0F, 1.0F);
        opticalEdgeSoftness = clamp(newEdgeSoftness, 2.0F, 48.0F);
        hideParticles = newHideParticles;
        particleHideRadius = clamp(newRadius, 0.0F, 32.0F);
    }

    public static RenderMode mode() {
        return mode;
    }

    public static float opticalStrength() {
        return opticalStrength;
    }

    public static float opticalOpacity() {
        return opticalOpacity;
    }

    /** Blur radius of the silhouette edge, in screen pixels. */
    public static float opticalEdgeSoftness() {
        return opticalEdgeSoftness;
    }

    public static boolean hideParticles() {
        return hideParticles;
    }

    public static float particleHideRadius() {
        return particleHideRadius;
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }
}
