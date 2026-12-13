package dev.hiddeninvis.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Collects the geometry of every hidden player during the entity pass, so it can be turned into a
 * silhouette after the world has finished rendering.
 *
 * <p>Why not draw while the entities are being rendered? Shader packs (Iris/Oculus) render the world
 * into their own G-buffers and explicitly disable colour writes for foreign shaders during that
 * phase, so a mod cannot draw anything meaningful there. Postponing the draw to the very end of the
 * frame works with and without shader packs through one single code path.</p>
 *
 * <p>Only vertex <em>positions</em> are kept: the mask shader needs nothing else, and that keeps the
 * captured footprint at 12 bytes per vertex. Vertices arrive already transformed by the pose stack
 * into camera-relative world space, so the recorded projection/model-view matrices reproduce the
 * exact same screen position later on.</p>
 */
public final class CamoCapture {

    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f MODEL_VIEW = new Matrix4f();

    private static final Sink SINK = new Sink();

    private static boolean hasBounds;
    private static float minX;
    private static float minY;
    private static float maxX;
    private static float maxY;

    private CamoCapture() {
    }

    /**
     * The consumer the hidden player's model writes into. The matrices are recorded on the first
     * hidden player of the frame, i.e. exactly the ones the entity pass uses.
     */
    public static VertexConsumer sink() {
        if (!SINK.capturing) {
            PROJECTION.set(RenderSystem.getProjectionMatrix());
            MODEL_VIEW.set(RenderSystem.getModelViewMatrix());
            SINK.begin();
        }
        return SINK;
    }

    /** Expands the screen-space rectangle the composite pass has to cover. */
    public static void addBounds(Entity entity, float screenWidth, float screenHeight) {
        // The recorded matrices are rotation-only (entity vertices are already camera relative), so
        // the world-space box has to be shifted into camera space first.
        net.minecraft.world.phys.Vec3 camera = net.minecraft.client.Minecraft.getInstance()
                .gameRenderer.getMainCamera().getPosition();
        AABB box = entity.getBoundingBox().move(-camera.x, -camera.y, -camera.z);
        for (int i = 0; i < 8; i++) {
            float x = (float) ((i & 1) == 0 ? box.minX : box.maxX);
            float y = (float) ((i & 2) == 0 ? box.minY : box.maxY);
            float z = (float) ((i & 4) == 0 ? box.minZ : box.maxZ);

            Vector4f pos = new Vector4f(x, y, z, 1.0F);
            pos.mul(MODEL_VIEW);
            pos.mul(PROJECTION);
            if (pos.w <= 1.0E-4F) {
                // Behind the camera: be safe and cover the whole screen.
                minX = 0.0F;
                minY = 0.0F;
                maxX = screenWidth;
                maxY = screenHeight;
                hasBounds = true;
                return;
            }
            float sx = (pos.x / pos.w * 0.5F + 0.5F) * screenWidth;
            float sy = (pos.y / pos.w * 0.5F + 0.5F) * screenHeight;
            if (!hasBounds) {
                minX = maxX = sx;
                minY = maxY = sy;
                hasBounds = true;
            } else {
                minX = Math.min(minX, sx);
                maxX = Math.max(maxX, sx);
                minY = Math.min(minY, sy);
                maxY = Math.max(maxY, sy);
            }
        }
    }

    public static int capturedVertices() {
        return SINK.positions;
    }

    public static boolean hasGeometry() {
        return hasBounds && SINK.positions > 0;
    }

    public static float minX() {
        return minX;
    }

    public static float minY() {
        return minY;
    }

    public static float maxX() {
        return maxX;
    }

    public static float maxY() {
        return maxY;
    }

    /** Writes the collected geometry into the given builder (positions are in clip space). */
    public static void emit(BufferBuilder buffer) {
        float[] data = SINK.data;
        int vertices = SINK.positions;
        for (int i = 0; i < vertices; i++) {
            buffer.vertex(data[i * 3], data[i * 3 + 1], data[i * 3 + 2])
                    .color(1.0F, 1.0F, 1.0F, 1.0F)
                    .uv(0.0F, 0.0F)
                    .overlayCoords(0, 0)
                    .uv2(0, 0)
                    .normal(0.0F, 0.0F, 1.0F)
                    .endVertex();
        }
    }

    public static void reset() {
        SINK.capturing = false;
        SINK.positions = 0;
        hasBounds = false;
    }

    /**
     * Position-only sink. Everything else the models report is dropped: the mask shader reads nothing
     * but {@code Position}, and skipping the other attributes keeps both the capture and the upload
     * tiny (a player model is well under a thousand vertices).
     */
    private static final class Sink implements VertexConsumer {

        private float[] data = new float[3 * 1024];
        private int positions;
        private boolean capturing;

        private void begin() {
            capturing = true;
            positions = 0;
        }

        private void put(float x, float y, float z) {
            if (!capturing) {
                return;
            }
            // Straight to clip space: the mask is drawn with a pass-through shader, so the pass never
            // has to restore (or trust) global projection/model-view state.
            Vector4f pos = new Vector4f(x, y, z, 1.0F);
            pos.mul(MODEL_VIEW);
            pos.mul(PROJECTION);
            if (pos.w <= 1.0E-4F) {
                return;
            }
            float sx = pos.x / pos.w;
            float sy = pos.y / pos.w;
            float sz = pos.z / pos.w;
            int index = positions * 3;
            if (index + 3 > data.length) {
                float[] grown = new float[data.length * 2];
                System.arraycopy(data, 0, grown, 0, data.length);
                data = grown;
            }
            data[index] = sx;
            data[index + 1] = sy;
            data[index + 2] = sz;
            positions++;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            put((float) x, (float) y, (float) z);
            return this;
        }

        @Override
        public VertexConsumer vertex(Matrix4f matrix, float x, float y, float z) {
            // The model hands us local coordinates plus the pose matrix; the matrix has to be applied
            // before projection (this is the contract of VertexConsumer#vertex(Matrix4f, ...)).
            Vector4f pos = new Vector4f(x, y, z, 1.0F);
            pos.mul(matrix);
            put(pos.x, pos.y, pos.z);
            return this;
        }

        @Override
        public void endVertex() {
            // Positions are recorded in vertex() already.
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer color(float red, float green, float blue, float alpha) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        @Override
        public void unsetDefaultColor() {
        }
    }
}
