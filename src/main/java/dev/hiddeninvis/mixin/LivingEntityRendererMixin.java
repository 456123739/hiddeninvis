package dev.hiddeninvis.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.hiddeninvis.client.CamoCapture;
import dev.hiddeninvis.client.CamoContext;
import dev.hiddeninvis.client.OpticalCamoRenderer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Rendering for hidden players.
 *
 * <p>Instead of re-implementing the render pipeline this mixin only rewrites existing calls:</p>
 * <ol>
 *     <li>ask for the translucent "ghost" render type, so vanilla produces a render type at all for
 *     an invisible body (otherwise the model call is skipped entirely),</li>
 *     <li>redirect the model submission: the camera-relative geometry is collected for the optical
 *     camouflage instead of being drawn,</li>
 *     <li>and skip the render layer loop, which is where armour, capes, held items, TACZ guns and
 *     curios are drawn.</li>
 * </ol>
 *
 * <p>Every hook is a no-op when no hidden player is being drawn, and all of them modify call
 * arguments or delegate the original call, so other mods' injections at the same call sites keep
 * working.</p>
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    private static long lastLog;

    @ModifyArg(
            require = 0,
            method = MixinTargets.LIVING_ENTITY_RENDER,
            at = @At(value = "INVOKE", target = MixinTargets.GET_RENDER_TYPE),
            index = 2)
    private boolean hiddeninvis$forceGhostRenderType(boolean translucent) {
        return translucent || CamoContext.isCapturing();
    }

    @Redirect(
            require = 0,
            method = MixinTargets.LIVING_ENTITY_RENDER,
            at = @At(value = "INVOKE", target = MixinTargets.MODEL_RENDER_TO_BUFFER))
    @SuppressWarnings("rawtypes")
    private void hiddeninvis$captureBody(EntityModel model, PoseStack poseStack, VertexConsumer buffer,
                                         int packedLight, int packedOverlay,
                                         float red, float green, float blue, float alpha) {
        if (CamoContext.isCapturing() && OpticalCamoRenderer.ready()) {
            // Same pose, same vertices - only the destination changes.
            model.renderToBuffer(poseStack, CamoCapture.sink(), packedLight, packedOverlay,
                    red, green, blue, alpha);
            return;
        }
        model.renderToBuffer(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Redirect(
            require = 0,
            method = MixinTargets.LIVING_ENTITY_RENDER,
            at = @At(value = "INVOKE", target = MixinTargets.RENDER_LAYER_RENDER))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void hiddeninvis$skipRenderLayers(RenderLayer layer, PoseStack poseStack, MultiBufferSource buffer,
                                              int packedLight, Entity entity,
                                              float limbSwing, float limbSwingAmount, float partialTick,
                                              float ageInTicks, float netHeadYaw, float headPitch) {
        if (CamoContext.isCapturing()) {
            return;
        }
        layer.render(poseStack, buffer, packedLight, entity,
                limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
    }
}
