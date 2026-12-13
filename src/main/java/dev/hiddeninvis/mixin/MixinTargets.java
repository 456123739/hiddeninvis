package dev.hiddeninvis.mixin;

/**
 * Injection targets, shared with {@code MixinTargetTest} so a Minecraft update that changes any of
 * them fails the build instead of failing at runtime.
 *
 * <p>All names are Mojang official names; the mixin annotation processor remaps them through
 * {@code hiddeninvis.refmap.json} for production.</p>
 */
public final class MixinTargets {

    private MixinTargets() {
    }

    /** {@code LivingEntityRenderer#render} - the single method that draws a living entity. */
    public static final String LIVING_ENTITY_RENDER =
            "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    /** Call site that picks the render type (opaque, translucent ghost, outline). */
    public static final String GET_RENDER_TYPE =
            "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getRenderType("
                    + "Lnet/minecraft/world/entity/LivingEntity;ZZZ)Lnet/minecraft/client/renderer/RenderType;";

    /** Call site that submits the model with its alpha value. */
    public static final String MODEL_RENDER_TO_BUFFER =
            "Lnet/minecraft/client/model/EntityModel;renderToBuffer("
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V";

    /** Call site inside the render layer loop (armour, cape, held item, modded attachments). */
    public static final String RENDER_LAYER_RENDER =
            "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render("
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
                    + "ILnet/minecraft/world/entity/Entity;FFFFFF)V";

    /** {@code GameRenderer#render(float, long, boolean)} - the whole frame, level + GUI. */
    public static final String GAME_RENDER = "render(FJZ)V";

    /** Call site that draws the world; the camouflage pass hooks in right behind it (Forge signature). */
    public static final String LEVEL_RENDER_LEVEL =
            "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V";

    /** The one funnel every client particle goes through. */
    public static final String PARTICLE_ENGINE_CREATE_PARTICLE =
            "createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)"
                    + "Lnet/minecraft/client/particle/Particle;";
}
