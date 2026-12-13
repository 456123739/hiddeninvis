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
 * Optical camouflage: the hidden player is not drawn while the world is rendered. Right after the
 * world (and after any shader pack's final composite), his geometry - collected by
 * {@link CamoCapture} and already baked into clip space - is drawn again, this time with a shader
 * that samples a copy of the finished frame at a slightly warped position. The result is the player
 * replaced by a shimmering piece of air.
 *
 * <p>Why after the world instead of during it: Iris/Oculus render the world into their own G-buffers
 * and disable colour writes for foreign shaders during that phase. Once their final pass has written
 * the image, an ordinary mod shader can draw on top of it again - so this single code path works
 * with and without shader packs.</p>
 *
 * <p>Cost: one full frame copy (a single GPU blit, no read-back) plus one draw call for the collected
 * geometry, only while a hidden player is actually visible.</p>
 */
public final class OpticalCamoRenderer {

    private static final long START_NANOS = System.nanoTime();

    private static ShaderInstance camoShader;

    private OpticalCamoRenderer() {
    }

    public static void acceptCamoShader(ShaderInstance shader) {
        camoShader = shader;
    }

    public static boolean ready() {
        return camoShader != null;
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

        int sceneTexture = -1;
        try {
            // 1. Grab the finished frame. Everything the effect samples lives in this texture, so the
            //    player's own pixels never feed back into the picture.
            main.bindWrite(true);
            sceneTexture = ScreenCopyTexture.capture(main);
            if (sceneTexture <= 0) {
                return;
            }

            // 2. Draw the collected geometry with the refraction shader. It is drawn into the main
            //    framebuffer with the world's depth buffer still attached, so walls and leaves hide
            //    the effect exactly like they would hide the player.
            drawCamo(main, sceneTexture);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            RenderSystem.colorMask(true, true, true, true);
            main.bindWrite(true);
            CamoCapture.reset();
        }
    }

    private static void drawCamo(RenderTarget main, int sceneTexture) {
        float width = main.width;
        float height = main.height;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        RenderSystem.setShader(() -> camoShader);
        ShaderInstance shader = camoShader;
        // setSampler is the sanctioned path: it fills the shader's sampler map, so apply() uploads the
        // unit index and binds the texture itself.
        shader.setSampler("ScreenSampler", sceneTexture);

        set(shader, "ScreenSize", width, height);
        set(shader, "CamoTime", (float) ((System.nanoTime() - START_NANOS) / 1.0E9));
        set(shader, "CamoStrength", ClientSettings.opticalStrength());
        set(shader, "CamoOpacity", ClientSettings.opticalOpacity());
        set(shader, "CamoSoftness", Math.max(2.0F, ClientSettings.opticalEdgeSoftness()));
        set(shader, "CamoRect", CamoCapture.minX(), CamoCapture.minY(), CamoCapture.maxX(), CamoCapture.maxY());

        // Re-emit the collected vertices; positions are already in clip space, so no matrix state has
        // to be touched (and none can be broken for the rest of the frame).
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buffer = tesselator.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        CamoCapture.emit(buffer);
        tesselator.end();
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

    private static void set(ShaderInstance shader, String name, float x, float y, float z, float w) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(new org.joml.Vector4f(x, y, z, w));
        }
    }

    public static void onLevelUnload() {
        ScreenCopyTexture.release();
        CamoCapture.reset();
    }
}
