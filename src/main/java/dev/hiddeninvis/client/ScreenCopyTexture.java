package dev.hiddeninvis.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.ByteBuffer;

/**
 * A single reusable texture that holds a GPU-side copy of the main framebuffer.
 *
 * <p>The copy is done with {@code glCopyTexSubImage2D}, i.e. entirely on the GPU: nothing is ever
 * read back to the CPU (that is the expensive thing people warn about with "grab pass" style
 * effects). One full screen copy is roughly a single blit per frame and only happens while an
 * optical-camo player is actually on screen.</p>
 */
public final class ScreenCopyTexture {

    private static int textureId = -1;
    private static int width;
    private static int height;

    private ScreenCopyTexture() {
    }

    /**
     * @return the texture id holding the current frame, or {@code -1} when the copy is not possible.
     */
    public static int capture(RenderTarget target) {
        if (target == null) {
            return -1;
        }
        int w = target.width;
        int h = target.height;
        if (w <= 0 || h <= 0) {
            return -1;
        }

        if (textureId == -1) {
            textureId = GlStateManager._genTexture();
        }

        int previousBinding = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(textureId);
        try {
            if (w != width || h != height) {
                width = w;
                height = h;
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            }
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        } finally {
            GlStateManager._bindTexture(previousBinding);
        }
        return textureId;
    }

    public static void release() {
        if (textureId != -1) {
            GlStateManager._deleteTexture(textureId);
            textureId = -1;
            width = 0;
            height = 0;
        }
    }
}
