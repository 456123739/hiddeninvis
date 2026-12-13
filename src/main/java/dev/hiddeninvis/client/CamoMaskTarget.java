package dev.hiddeninvis.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/**
 * Two small render targets used by the camouflage composite.
 *
 * <p>The first contains the player's exact silhouette and <em>borrows</em> the main target's depth
 * attachment, so the world occludes the silhouette without a depth copy. The second contains the
 * horizontally blurred mask; the composite performs the vertical blur while sampling it. Both are
 * full-frame RGBA8 textures (no depth of their own for the blur target), allocated once and resized
 * only when the window changes.</p>
 */
public final class CamoMaskTarget {

    private static int maskFramebuffer = -1;
    private static int blurFramebuffer = -1;
    private static int maskTexture = -1;
    private static int blurTexture = -1;
    private static int borrowedDepth = -1;
    private static int width;
    private static int height;

    private CamoMaskTarget() {
    }

    public static boolean ensure(RenderTarget main) {
        int w = main.width;
        int h = main.height;
        int depth = main.getDepthTextureId();
        if (w <= 0 || h <= 0 || depth <= 0) {
            return false;
        }
        if (maskFramebuffer == -1) {
            maskFramebuffer = GlStateManager.glGenFramebuffers();
            blurFramebuffer = GlStateManager.glGenFramebuffers();
            maskTexture = createTexture();
            blurTexture = createTexture();
        }
        if (w != width || h != height) {
            width = w;
            height = h;
            allocate(maskTexture, w, h);
            allocate(blurTexture, w, h);
        }

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, maskFramebuffer);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, maskTexture, 0);
        if (depth != borrowedDepth) {
            borrowedDepth = depth;
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                    GL11.GL_TEXTURE_2D, depth, 0);
        }
        if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            return false;
        }

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, blurFramebuffer);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, blurTexture, 0);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, 0, 0);
        return GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE;
    }

    public static void bindMask(RenderTarget main) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, maskFramebuffer);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        RenderSystemViewport.set(main.width, main.height);
    }

    public static void bindBlur(RenderTarget main) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, blurFramebuffer);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        RenderSystemViewport.set(main.width, main.height);
    }

    public static int maskTexture() {
        return maskTexture;
    }

    public static int blurTexture() {
        return blurTexture;
    }

    private static int createTexture() {
        int id = GlStateManager._genTexture();
        int previous = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(id);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._bindTexture(previous);
        return id;
    }

    private static void allocate(int texture, int w, int h) {
        int previous = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GlStateManager._bindTexture(previous);
    }

    public static void release() {
        if (maskFramebuffer != -1) GlStateManager._glDeleteFramebuffers(maskFramebuffer);
        if (blurFramebuffer != -1) GlStateManager._glDeleteFramebuffers(blurFramebuffer);
        if (maskTexture != -1) GlStateManager._deleteTexture(maskTexture);
        if (blurTexture != -1) GlStateManager._deleteTexture(blurTexture);
        maskFramebuffer = blurFramebuffer = -1;
        maskTexture = blurTexture = -1;
        borrowedDepth = -1;
        width = height = 0;
    }

    /** Keeps raw FBO binds and Minecraft's cached viewport in sync. */
    private static final class RenderSystemViewport {
        private static void set(int width, int height) {
            com.mojang.blaze3d.systems.RenderSystem.viewport(0, 0, width, height);
        }
    }
}
