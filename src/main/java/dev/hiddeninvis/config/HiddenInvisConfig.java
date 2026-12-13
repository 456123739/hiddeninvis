package dev.hiddeninvis.config;

import dev.hiddeninvis.RenderMode;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Server side configuration. Values are sent to every connected client by {@code NetworkHandler},
 * so the server owns the visual behaviour of the mod.
 */
public final class HiddenInvisConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.EnumValue<RenderMode> RENDER_MODE;
    public static final ForgeConfigSpec.DoubleValue OPTICAL_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue OPTICAL_OPACITY;
    public static final ForgeConfigSpec.BooleanValue OPTICAL_FORCE_FALLBACK;
    public static final ForgeConfigSpec.BooleanValue HIDE_PARTICLES;
    public static final ForgeConfigSpec.DoubleValue PARTICLE_HIDE_RADIUS;
    public static final ForgeConfigSpec.BooleanValue BREAK_ON_DAMAGE;
    public static final ForgeConfigSpec.IntValue BLOCK_REAPPLY_SECONDS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment(
                "How an invisible player is rendered on every client.",
                "VANILLA - no change (vanilla still shows armour, held items and capes)",
                "FULL    - fully invisible: body, armour, cape, held items, TACZ guns, curios, everything",
                "OPTICAL - optical camouflage: body invisible, the background behind it shimmers like hot air")
                .push("render");
        RENDER_MODE = builder.defineEnum("renderMode", RenderMode.OPTICAL);
        builder.pop();

        builder.comment("Optical camouflage (renderMode = OPTICAL).").push("optical");
        OPTICAL_STRENGTH = builder
                .comment("How strongly the background is displaced, in screen UV units.",
                        "0.0035 is roughly 4 pixels at 1080p and reads as a clear heat shimmer;",
                        "0.0015 is subtle, 0.008 is very obvious.")
                .defineInRange("opticalStrength", 0.005D, 0.0D, 0.02D);
        OPTICAL_OPACITY = builder
                .comment("How much of the displaced background replaces the body (1.0 = only the shimmer).")
                .defineInRange("opticalOpacity", 0.92D, 0.1D, 1.0D);
        OPTICAL_FORCE_FALLBACK = builder
                .comment("Use the shader-pack safe shimmer instead of screen-space refraction.",
                        "Turn this on if a shader pack or a driver misbehaves; it is picked automatically",
                        "whenever an Iris/Oculus shader pack is active.")
                .define("opticalForceFallback", false);
        builder.pop();

        builder.comment("Particle suppression while a player is invisible.").push("particles");
        HIDE_PARTICLES = builder
                .comment("Hide every particle spawned around an invisible player (potion swirls,",
                        "running/footstep dust, splash, ...). Applies to the invisible player's own",
                        "client as well as to everybody else's.")
                .define("hideParticles", true);
        PARTICLE_HIDE_RADIUS = builder
                .comment("Radius in blocks around an invisible player's hitbox in which particles are hidden.")
                .defineInRange("particleHideRadius", 1.5D, 0.0D, 8.0D);
        builder.pop();

        builder.comment("Taking damage breaks the invisibility effect.").push("damage");
        BREAK_ON_DAMAGE = builder
                .comment("Remove the vanilla invisibility effect as soon as the player takes damage.")
                .define("breakOnDamage", true);
        BLOCK_REAPPLY_SECONDS = builder
                .comment("How long the player is prevented from gaining invisibility again after it broke.",
                        "0 disables the lockout.")
                .defineInRange("blockReapplySeconds", 0, 0, 3600);
        builder.pop();

        SPEC = builder.build();
    }

    private HiddenInvisConfig() {
    }

    public static boolean isLoaded() {
        return SPEC.isLoaded();
    }

    /**
     * Snapshot of the current values, or defaults when the config is not loaded yet.
     */
    public static Snapshot snapshot() {
        if (!SPEC.isLoaded()) {
            return Snapshot.DEFAULT;
        }
        try {
            return new Snapshot(
                    RENDER_MODE.get(),
                    OPTICAL_STRENGTH.get().floatValue(),
                    OPTICAL_OPACITY.get().floatValue(),
                    OPTICAL_FORCE_FALLBACK.get(),
                    HIDE_PARTICLES.get(),
                    PARTICLE_HIDE_RADIUS.get().floatValue(),
                    BREAK_ON_DAMAGE.get(),
                    BLOCK_REAPPLY_SECONDS.get());
        } catch (IllegalStateException e) {
            return Snapshot.DEFAULT;
        }
    }

    public record Snapshot(RenderMode mode,
                           float opticalStrength,
                           float opticalOpacity,
                           boolean opticalForceFallback,
                           boolean hideParticles,
                           float particleHideRadius,
                           boolean breakOnDamage,
                           int blockReapplySeconds) {

        public static final Snapshot DEFAULT = new Snapshot(
                RenderMode.OPTICAL, 0.005F, 0.92F, false, true, 1.5F, true, 0);
    }
}
