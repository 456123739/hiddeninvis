package dev.hiddeninvis.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Collects the geometry of every hidden player during the entity pass and bakes it into clip space,
 * so the camouflage can be drawn after the world has finished rendering.
 *
 * <p>Why not draw while the entities are being rendered? Shader packs (Iris/Oculus) render the world
 * into their own G-buffers and disable colour writes for foreign shaders during that phase.</p>
 *
 * <p>The vertices that reach a {@code VertexConsumer} are already in view space: the pose stack they
 * are multiplied with carries the camera rotation. Baking therefore only needs the projection matrix.
 * Multiplying by the model-view matrix as well would rotate the silhouette a second time and collapse
 * it into a sliver whenever the body is turned - which is exactly the "only visible from some angles"
 * bug this class used to have.</p>
 *
 * <p>The screen rectangle used by the later passes is derived from the captured vertices themselves,
 * so it is always tight and cannot fall back to a stale or wrong projection.</p>
 */
public final class CamoCapture {

    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Sink SINK = new Sink();

    private static boolean hasBounds;
    private static float minX;
    private static float minY;
    private static float maxX;
    private static float maxY;
    private static float screenWidth;
    private static float screenHeight;

    private CamoCapture() {
    }

    /** The consumer the hidden player's model writes into; records the projection on first use. */
    public static VertexConsumer sink() {
        if (!SINK.capturing) {
            recordMatrices();
            SINK.begin();
        }
        return SINK;
    }

    private static void recordMatrices() {
        PROJECTION.set(RenderSystem.getProjectionMatrix());
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        screenWidth = main == null ? 1.0F : main.width;
        screenHeight = main == null ? 1.0F : main.height;
        hasBounds = false;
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

    /** Writes the collected geometry into the given builder (positions are already clip space). */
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

    /** Position-only sink; everything else a model reports is dropped. */
    private static final class Sink implements VertexConsumer {

        private float[] data = new float[3 * 1024];
        private int positions;
        private boolean capturing;

        private void begin() {
            capturing = true;
            positions = 0;
        }

        /** Projects one already view-space vertex and records it together with its screen extent. */
        private void put(float x, float y, float z) {
            if (!capturing) {
                return;
            }
            Vector4f pos = new Vector4f(x, y, z, 1.0F).mul(PROJECTION);
            if (pos.w <= 1.0E-4F) {
                return; // behind the camera
            }
            float ndcX = pos.x / pos.w;
            float ndcY = pos.y / pos.w;
            float ndcZ = pos.z / pos.w;

            int index = positions * 3;
            if (index + 3 > data.length) {
                float[] grown = new float[data.length * 2];
                System.arraycopy(data, 0, grown, 0, data.length);
                data = grown;
            }
            data[index] = ndcX;
            data[index + 1] = ndcY;
            data[index + 2] = ndcZ;
            positions++;

            float px = (ndcX * 0.5F + 0.5F) * screenWidth;
            float py = (ndcY * 0.5F + 0.5F) * screenHeight;
            if (!hasBounds) {
                minX = maxX = px;
                minY = maxY = py;
                hasBounds = true;
            } else {
                minX = Math.min(minX, px);
                maxX = Math.max(maxX, px);
                minY = Math.min(minY, py);
                maxY = Math.max(maxY, py);
            }
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            put((float) x, (float) y, (float) z);
            return this;
        }

        @Override
        public VertexConsumer vertex(Matrix4f matrix, float x, float y, float z) {
            // Apply the pose (which already contains the camera rotation) and nothing else.
            Vector4f pos = new Vector4f(x, y, z, 1.0F).mul(matrix);
            put(pos.x, pos.y, pos.z);
            return this;
        }

        @Override
        public void endVertex() {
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
