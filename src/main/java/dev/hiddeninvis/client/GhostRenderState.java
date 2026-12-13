package dev.hiddeninvis.client;

/**
 * Per-render state describing what the renderer mixin has to do with the entity currently drawn.
 *
 * <p>Reset at the beginning of every living entity render (and once per client tick), so a leaked
 * value can never affect an unrelated entity for longer than a single frame.</p>
 */
public final class GhostRenderState {

    private static boolean active;
    private static boolean optical;
    private static float alpha = 0.15F;

    private GhostRenderState() {
    }

    public static void beginOptical() {
        active = true;
        optical = true;
    }

    public static void clear() {
        active = false;
        optical = false;
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean isOptical() {
        return optical;
    }

    public static float alpha() {
        return alpha;
    }
}
