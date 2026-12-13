package dev.hiddeninvis.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hiddeninvis.HiddenInvis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Pre-baked "hot air" noise frames used by the shader-pack fallback path.
 *
 * <p>They are generated procedurally at client start (a few 64x64 images), so no binary assets are
 * shipped, and they are drawn with vanilla's own {@code rendertype_entity_translucent} shader: a
 * shader pack knows that shader, which keeps the fallback compatible instead of sampling a pipeline
 * buffer that means nothing.</p>
 */
public final class CamoNoiseTextures {

    private static final int FRAMES = 6;
    private static final int SIZE = 64;
    /** Animation speed: one frame every 4 ticks (5 fps of shimmer). */
    private static final int TICKS_PER_FRAME = 4;

    private static RenderType[] types = new RenderType[0];

    private CamoNoiseTextures() {
    }

    public static void create() {
        RenderType[] built = new RenderType[FRAMES];
        for (int frame = 0; frame < FRAMES; frame++) {
            NativeImage image = new NativeImage(NativeImage.Format.RGBA, SIZE, SIZE, false);
            fill(image, frame);
            DynamicTexture texture = new DynamicTexture(image);
            ResourceLocation id = new ResourceLocation(HiddenInvis.MODID, "camo_noise_" + frame);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            built[frame] = RenderType.entityTranslucent(id);
        }
        types = built;
    }

    /**
     * Vertical bands of pale blue "air", phase-shifted per frame so the pattern rises over time.
     * Alpha is deliberately low: this is a whisper of distortion, not a ghost.
     */
    private static void fill(NativeImage image, int frame) {
        float phase = frame / (float) FRAMES;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float u = x / (float) SIZE;
                float v = y / (float) SIZE;
                float wave = (float) Math.sin((v * 3.0F + phase) * Math.PI * 2.0F)
                        * 0.5F + 0.5F;
                float ripple = (float) Math.sin((u * 5.0F - phase * 2.0F) * Math.PI * 2.0F) * 0.5F + 0.5F;
                float grain = hash(x, y, frame);
                float strength = 0.35F * wave + 0.25F * ripple + 0.4F * grain;
                int alpha = (int) (16 + 62 * clamp01(strength));
                int red = (int) (168 + 40 * ripple);
                int green = (int) (190 + 34 * wave);
                int blue = 250;
                image.setPixelRGBA(x, y, (alpha << 24) | (blue << 16) | (green << 8) | red);
            }
        }
    }

    private static float hash(int x, int y, int frame) {
        int h = x * 374761393 + y * 668265263 + frame * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFF) / 255.0F;
    }

    private static float clamp01(float value) {
        return value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
    }

    public static RenderType typeForFrame() {
        RenderType[] current = types;
        if (current.length == 0) {
            return null;
        }
        Minecraft minecraft = Minecraft.getInstance();
        long tick = minecraft.level == null ? 0L : minecraft.level.getGameTime();
        int index = (int) ((tick / TICKS_PER_FRAME) % current.length);
        return current[index];
    }
}
