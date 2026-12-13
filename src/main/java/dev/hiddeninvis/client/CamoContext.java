package dev.hiddeninvis.client;

/**
 * What the renderer mixin has to do with the living entity currently being drawn.
 *
 * <p>Set by {@link ClientEventHandler} right before a hidden player is rendered and cleared right
 * after, so a leaked value can never affect an unrelated entity for longer than a single render
 * call. The client renders on one thread, so plain statics are enough.</p>
 */
public final class CamoContext {

    private static boolean capturing;

    private CamoContext() {
    }

    /** The body of the current entity is captured into the mask instead of being drawn. */
    public static void beginCapture() {
        capturing = true;
    }

    public static void clear() {
        capturing = false;
    }

    public static boolean isCapturing() {
        return capturing;
    }
}
