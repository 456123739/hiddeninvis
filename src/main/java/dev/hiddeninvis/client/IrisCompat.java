package dev.hiddeninvis.client;

import java.lang.reflect.Method;

/**
 * Soft detection of an active shader pack (Iris / Oculus).
 *
 * <p>With a shader pack the frame is built through the pack's own render targets, so the colour
 * buffer an entity writes into is not the final image: sampling it would show garbage. In that case
 * {@link OpticalCamoRenderer} falls back to a shader-pack friendly shimmer instead of refraction.</p>
 *
 * <p>Everything is reflective, so Iris is not a dependency (and a missing Iris is not an error).</p>
 */
public final class IrisCompat {

    private static final String[] API_CLASSES = {
            "net.irisshaders.iris.api.v0.IrisApi",
            "net.coderbot.iris.api.v0.IrisApi"
    };

    private static final String[] PACK_CLASSES = {
            "net.irisshaders.iris.Iris",
            "net.coderbot.iris.Iris"
    };

    private static boolean cached;
    private static int cachedAtTick = -1;

    private IrisCompat() {
    }

    public static boolean shadersActive(int tickCount) {
        if (cachedAtTick >= 0 && tickCount - cachedAtTick < 20) {
            return cached;
        }
        cachedAtTick = tickCount;
        cached = probe();
        return cached;
    }

    /** Test hook / config override. */
    public static void force(boolean active) {
        cached = active;
        cachedAtTick = Integer.MAX_VALUE / 2;
    }

    private static boolean probe() {
        for (String name : API_CLASSES) {
            try {
                Class<?> apiClass = Class.forName(name);
                Object api = apiClass.getMethod("getInstance").invoke(null);
                Object config = apiClass.getMethod("getConfig").invoke(api);
                if (config == null) {
                    continue;
                }
                Method enabled = config.getClass().getMethod("areShadersEnabled");
                enabled.setAccessible(true);
                Object value = enabled.invoke(config);
                if (value instanceof Boolean active) {
                    return active;
                }
            } catch (Throwable ignored) {
                // Not installed, or a different API generation: try the next probe.
            }
        }
        for (String name : PACK_CLASSES) {
            try {
                Class<?> iris = Class.forName(name);
                Object packName = iris.getMethod("getCurrentPackName").invoke(null);
                if (packName instanceof String s) {
                    return !s.isBlank();
                }
            } catch (Throwable ignored) {
                // Not installed.
            }
        }
        return false;
    }
}
