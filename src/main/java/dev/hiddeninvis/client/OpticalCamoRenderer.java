package dev.hiddeninvis.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL11;

/**
 * Optical camouflage built from the player's actual silhouette, not from his rectangular hitbox.
 *
 * <p>The entity pass only records geometry. After the world (and a shader pack's final composite)
 * has finished, three small draws produce the effect:</p>
 * <ol>
 *     <li>the recorded geometry becomes a silhouette, depth-tested against the borrowed world depth;</li>
 *     <li>a nine-tap horizontal Gaussian softens that silhouette;</li>
 *     <li>the composite applies the vertical Gaussian, samples the finished frame with a flowing
 *     noise displacement and blends it in through the resulting soft mask.</li>
 * </ol>
 *
 * <p>Because the mask is blurred in screen space, the transition follows arms, head and legs instead
 * of fading at the edges of a rectangle. The composite also covers a small area <em>outside</em> the
 * silhouette, which removes the hard outline completely.</p>
 */
public final class OpticalCamoRenderer {

    private static final long START_NANOS = System.nanoTime();

    private static ShaderInstance camoShader;
    private static ShaderInstance maskShader;
    private static ShaderInstance blurShader;

    private OpticalCamoRenderer() {
    }

    public static void acceptCamoShader(ShaderInstance shader) {
        camoShader = shader;
    }

    public static void acceptMaskShader(ShaderInstance shader) {
        maskShader = shader;
    }

    public static void acceptBlurShader(ShaderInstance shader) {
        blurShader = shader;
    }

    public static boolean ready() {
        return camoShader != null && maskShader != null && blurShader != null;
    }

    /** Called once per frame, after the level (and any shader pack's composite) has been rendered. */
    public static void renderPost() {
        if (!ready() || !CamoCapture.hasGeometry()) {
            CamoCapture.reset();
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget main = minecraft.getMainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) {
            CamoCapture.reset();
            return;
        }

        try {
            // Copy before touching the mask: the copy is the finished background, with no player in it.
            main.bindWrite(true);
            int sceneTexture = ScreenCopyTexture.capture(main);
            if (sceneTexture <= 0 || !CamoMaskTarget.ensure(main)) {
                return;
            }

            drawSilhouette(main);
            blurHorizontal(main);
            composite(main, sceneTexture, CamoMaskTarget.blurTexture());
        } finally {
            // Leave the same state vanilla leaves after the level: opaque, depth-tested, culled.
            // Anything else can leak into the hand/GUI pass that follows this hook and into other
            // mods' rendering (and a shader pack's cached state).
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableCull();
            RenderSystem.colorMask(true, true, true, true);
            main.bindWrite(true);
            CamoCapture.reset();
        }
    }

    private static void drawSilhouette(RenderTarget main) {
        CamoMaskTarget.bindMask(main);
        RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);

        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.colorMask(true, true, true, true);

        RenderSystem.setShader(() -> maskShader);
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buffer = tesselator.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        CamoCapture.emit(buffer);
        tesselator.end();
    }

    private static void blurHorizontal(RenderTarget main) {
        CamoMaskTarget.bindBlur(main);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();

        RenderSystem.setShader(() -> blurShader);
        blurShader.setSampler("MaskSampler", CamoMaskTarget.maskTexture());
        set(blurShader, "ScreenSize", (float) main.width, (float) main.height);
        set(blurShader, "CamoSoftness", Math.max(2.0F, ClientSettings.opticalEdgeSoftness()));

        float pad = Math.max(2.0F, ClientSettings.opticalEdgeSoftness()) * 2.0F
                + ClientSettings.opticalStrength() * main.height * 1.5F + 4.0F;
        drawRect(main,
                Math.max(0.0F, CamoCapture.minX() - pad),
                Math.max(0.0F, CamoCapture.minY() - pad),
                Math.min(main.width, CamoCapture.maxX() + pad),
                Math.min(main.height, CamoCapture.maxY() + pad));
    }

    private static void composite(RenderTarget main, int sceneTexture, int maskTexture) {
        main.bindWrite(true);
        RenderSystem.disableDepthTest(); // occlusion was already resolved by the silhouette pass
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        RenderSystem.setShader(() -> camoShader);
        camoShader.setSampler("ScreenSampler", sceneTexture);
        camoShader.setSampler("MaskSampler", maskTexture);
        set(camoShader, "ScreenSize", (float) main.width, (float) main.height);
        set(camoShader, "CamoTime", (float) ((System.nanoTime() - START_NANOS) / 1.0E9));
        set(camoShader, "CamoStrength", ClientSettings.opticalStrength());
        set(camoShader, "CamoOpacity", ClientSettings.opticalOpacity());
        float softness = Math.max(2.0F, ClientSettings.opticalEdgeSoftness());
        set(camoShader, "CamoSoftness", softness);

        // The blurred silhouette reaches beyond the original outline. Include the blur radius and the
        // largest possible displacement, but never spend fragments on the rest of the screen.
        float pad = softness * 2.0F + ClientSettings.opticalStrength() * main.height * 1.5F + 4.0F;
        float x0 = Math.max(0.0F, CamoCapture.minX() - pad);
        float y0 = Math.max(0.0F, CamoCapture.minY() - pad);
        float x1 = Math.min(main.width, CamoCapture.maxX() + pad);
        float y1 = Math.min(main.height, CamoCapture.maxY() + pad);
        drawRect(main, x0, y0, x1, y1);
    }

    /** Draws a rectangle in framebuffer pixels (y up) with matching texture coordinates. */
    private static void drawRect(RenderTarget main, float x0, float y0, float x1, float y1) {
        if (x1 - x0 < 1.0F || y1 - y0 < 1.0F) {
            return;
        }
        float width = main.width;
        float height = main.height;
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder quad = tesselator.getBuilder();
        quad.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        vertex(quad, x0, y0, width, height);
        vertex(quad, x1, y0, width, height);
        vertex(quad, x1, y1, width, height);
        vertex(quad, x0, y1, width, height);
        tesselator.end();
    }

    private static void vertex(BufferBuilder quad, float x, float y, float width, float height) {
        quad.vertex(x / width * 2.0F - 1.0F, y / height * 2.0F - 1.0F, 0.0F)
                .color(1.0F, 1.0F, 1.0F, 1.0F)
                .uv(x / width, y / height)
                .overlayCoords(0, 0).uv2(0, 0).normal(0.0F, 0.0F, 1.0F).endVertex();
    }

    private static void set(ShaderInstance shader, String name, float value) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(value);
        }
    }

    private static void set(ShaderInstance shader, String name, float x, float y) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(x, y);
        }
    }

    public static void onLevelUnload() {
        ScreenCopyTexture.release();
        CamoMaskTarget.release();
        CamoCapture.reset();
    }
}
