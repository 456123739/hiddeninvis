package dev.hiddeninvis.mixin;

import dev.hiddeninvis.client.OpticalCamoRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs the optical camouflage right after the level has been rendered - and therefore after any
 * shader pack's final composite - while the GUI has not been drawn yet.
 *
 * <p>This spot matters: shader packs (Iris/Oculus) render the world into their own G-buffers and
 * disable colour writes for foreign shaders during that phase, but once their final pass has written
 * the finished image the pipeline is "done" and an ordinary mod shader can draw on top of it again.
 * That is what makes the exact same code path work with and without shader packs.</p>
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(
            require = 0,
            method = MixinTargets.GAME_RENDER,
            at = @At(value = "INVOKE", target = MixinTargets.LEVEL_RENDER_LEVEL, shift = At.Shift.AFTER))
    private void hiddeninvis$afterLevel(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        OpticalCamoRenderer.renderPost();
    }
}
