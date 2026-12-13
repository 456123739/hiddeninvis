package dev.hiddeninvis.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.hiddeninvis.RenderMode;
import dev.hiddeninvis.mixin.RenderStateShardAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * The "optical camouflage" body renderer.
 *
 * <p>Two flavours, picked automatically:</p>
 * <ul>
 *     <li><b>Refraction</b> (default, no shader pack): every fragment of the invisible body samples a
 *     GPU copy of the frame taken just before the entity pass, at a noise-warped screen position. The
 *     body itself is never drawn, so what you see is the background shimmering where the player is.</li>
 *     <li><b>Shimmer</b> (shader pack active, or the custom shader failed to load): a translucent
 *     animated noise drawn on the body silhouette. It uses vanilla's own entity shader, so it stays
 *     compatible with Iris/Oculus pipelines where a custom core shader would sample the wrong
 *     buffer.</li>
 * </ul>
 *
 * <p>Cost: one framebuffer copy per frame while a camo player is on screen (a single GPU blit, no
 * read-back), plus a few sines per covered pixel.</p>
 */
public final class OpticalCamoRenderer {

    private static final long START_NANOS = System.nanoTime();

    private static ShaderInstance shader;
    private static RenderType refraction;

    private OpticalCamoRenderer() {
    }

    public static void acceptShader(ShaderInstance instance) {
        shader = instance;
        refraction = null;
    }

    public static boolean refractionReady() {
        return shader != null;
    }

    public static boolean useFallback() {
        if (ClientSettings.opticalForceFallback() || shader == null) {
            return true;
        }
        return IrisCompat.shadersActive(currentTick());
    }

    /**
     * Render type for the current frame, used by the renderer mixin while a camo player is drawn.
     */
    public static RenderType currentRenderType() {
        if (useFallback()) {
            return CamoNoiseTextures.typeForFrame();
        }
        RenderType type = refractionType();
        if (type == null) {
            return CamoNoiseTextures.typeForFrame();
        }
        // Capture right here: at this point the world (and every entity drawn before this one) is
        // already in the framebuffer, while this player's own geometry has not been drawn yet - which
        // is exactly the image the camouflage has to refract.
        prepare();
        return type;
    }

    private static RenderType refractionType() {
        RenderType cached = refraction;
        if (cached != null) {
            return cached;
        }
        if (shader == null) {
            return null;
        }
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                .setTextureState(RenderStateShardAccessor.hiddeninvis$noTexture())
                .setTransparencyState(RenderStateShardAccessor.hiddeninvis$translucentTransparency())
                .setDepthTestState(RenderStateShardAccessor.hiddeninvis$lequalDepthTest())
                .setCullState(RenderStateShardAccessor.hiddeninvis$noCull())
                .setLightmapState(RenderStateShardAccessor.hiddeninvis$lightmap())
                .setOverlayState(RenderStateShardAccessor.hiddeninvis$overlay())
                .setTexturingState(RenderStateShardAccessor.hiddeninvis$defaultTexturing())
                .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, false))
                .setOutputState(RenderStateShardAccessor.hiddeninvis$mainTarget())
                .createCompositeState(false);

        refraction = RenderType.create("hiddeninvis_optical_camo", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 1536, false, true, state);
        return refraction;
    }

    /** Copies the frame and refreshes the shader uniforms. */
    private static void prepare() {
        ShaderInstance instance = shader;
        if (instance == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget target = minecraft.getMainRenderTarget();
        int texture = ScreenCopyTexture.capture(target);
        if (texture <= 0) {
            return;
        }

        float seconds = (System.nanoTime() - START_NANOS) / 1.0E9F;
        instance.setSampler("ScreenSampler", texture);
        instance.safeGetUniform("ScreenSize").set((float) target.width, (float) target.height);
        instance.safeGetUniform("CamoTime").set(seconds);
        instance.safeGetUniform("CamoStrength").set(ClientSettings.opticalStrength());
        instance.safeGetUniform("CamoOpacity").set(ClientSettings.opticalOpacity());
        instance.safeGetUniform("CamoTint").set(0.78F, 0.88F, 1.0F);
    }

    public static void onLevelUnload() {
        ScreenCopyTexture.release();
    }

    private static int currentTick() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? 0 : (int) minecraft.level.getGameTime();
    }
}
