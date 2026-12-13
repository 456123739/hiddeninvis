package dev.hiddeninvis.client;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

/** Kinetic integration without a compile-time or runtime dependency on Kinetic. */
public final class KineticCompat {

    private static final String RENDERER_BASE = "com.kinetic.geckolib3.geo.GeoReplacedEntityRenderer";
    private static final MultiBufferSource CAPTURE_BUFFER = type -> CamoCapture.sink();

    private KineticCompat() {
    }

    public static boolean present() {
        return KineticCompat.class.getClassLoader().getResource(
                "com/kinetic/geckolib3/geo/GeoReplacedEntityRenderer.class") != null;
    }

    /** True only for Kinetic's replaced-entity renderer hierarchy, never for an arbitrary mod. */
    public static boolean canCapture(LivingEntityRenderer<?, ?> renderer) {
        for (Class<?> type = renderer.getClass(); type != null; type = type.getSuperclass()) {
            if (RENDERER_BASE.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Used only for Kinetic's body submission. Its NativeRenderer falls back to ordinary
     * VertexConsumer writes for this sink, which preserves the animated model and pose.
     */
    public static MultiBufferSource captureBuffer() {
        return CAPTURE_BUFFER;
    }
}
