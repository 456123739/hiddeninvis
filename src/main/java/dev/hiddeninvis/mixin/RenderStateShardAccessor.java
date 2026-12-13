package dev.hiddeninvis.mixin;

import net.minecraft.client.renderer.RenderStateShard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Read-only access to the private render state shards vanilla keeps in {@link RenderStateShard}.
 *
 * <p>Static field accessors only add methods to the target class; no existing method is patched, so
 * this can never conflict with another mod's mixins on {@code RenderStateShard}.</p>
 */
@Mixin(RenderStateShard.class)
public interface RenderStateShardAccessor {

    @Accessor("NO_TEXTURE")
    static RenderStateShard.EmptyTextureStateShard hiddeninvis$noTexture() {
        throw new AssertionError();
    }

    @Accessor("TRANSLUCENT_TRANSPARENCY")
    static RenderStateShard.TransparencyStateShard hiddeninvis$translucentTransparency() {
        throw new AssertionError();
    }

    @Accessor("NO_CULL")
    static RenderStateShard.CullStateShard hiddeninvis$noCull() {
        throw new AssertionError();
    }

    @Accessor("LEQUAL_DEPTH_TEST")
    static RenderStateShard.DepthTestStateShard hiddeninvis$lequalDepthTest() {
        throw new AssertionError();
    }

    @Accessor("MAIN_TARGET")
    static RenderStateShard.OutputStateShard hiddeninvis$mainTarget() {
        throw new AssertionError();
    }

    @Accessor("LIGHTMAP")
    static RenderStateShard.LightmapStateShard hiddeninvis$lightmap() {
        throw new AssertionError();
    }

    @Accessor("OVERLAY")
    static RenderStateShard.OverlayStateShard hiddeninvis$overlay() {
        throw new AssertionError();
    }

    @Accessor("DEFAULT_TEXTURING")
    static RenderStateShard.TexturingStateShard hiddeninvis$defaultTexturing() {
        throw new AssertionError();
    }

    @Accessor("RENDERTYPE_ENTITY_TRANSLUCENT_SHADER")
    static RenderStateShard.ShaderStateShard hiddeninvis$entityTranslucentShader() {
        throw new AssertionError();
    }
}
