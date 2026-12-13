package dev.hiddeninvis.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hiddeninvis.client.GhostRenderState;
import dev.hiddeninvis.client.OpticalCamoRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
 * <p>Vanilla already knows how to pick a different render type (the spectator "ghost" variant), so
 * instead of re-implementing the render pipeline this mixin only rewrites arguments of existing
 * calls:</p>
 * <ol>
 *     <li>ask for the ghost render type so a render type is produced at all,</li>
 *     <li>swap in the optical camouflage render type when the mode asks for it,</li>
 *     <li>override the alpha,</li>
 *     <li>and skip the render layer loop, which is where armour, capes, held items, TACZ guns and
 *     curios are drawn.</li>
 * </ol>
 *
 * <p>Every hook is a no-op when no hidden player is being drawn, and all of them modify call
 * arguments instead of removing instructions, so other mods' injections at the same call sites keep
 * working.</p>
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    @ModifyArg(
            method = MixinTargets.LIVING_ENTITY_RENDER,
            at = @At(value = "INVOKE", target = MixinTargets.GET_RENDER_TYPE),
            index = 2)
    private boolean hiddeninvis$forceGhostRenderType(boolean ghostToLocalPlayer) {
        return ghostToLocalPlayer || GhostRenderState.isActive();
    }

    @ModifyArg(
            method = MixinTargets.LIVING_ENTITY_RENDER,
            at = @At(value = "INVOKE", target = MixinTargets.GET_BUFFER),
            index = 0)
    private RenderType hiddeninvis$overrideRenderType(RenderType renderType) {
        if (GhostRenderState.isOptical()) {
            RenderType camo = OpticalCamoRenderer.currentRenderType();
            if (camo != null) {
                return camo;
            }
        }
        return renderType;
    }

    @ModifyArg(
            method = MixinTargets.LIVING_ENTITY_RENDER,
            at = @At(value = "INVOKE", target = MixinTargets.MODEL_RENDER_TO_BUFFER),
            index = 7)
    private float hiddeninvis$overrideAlpha(float alpha) {
        if (!GhostRenderState.isActive()) {
            return alpha;
        }
        // Optical camouflage controls its opacity in the shader / texture alpha.
        return GhostRenderState.isOptical() ? 1.0F : GhostRenderState.alpha();
    }

    @Redirect(
            method = MixinTargets.LIVING_ENTITY_RENDER,
            at = @At(value = "INVOKE", target = MixinTargets.RENDER_LAYER_RENDER))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void hiddeninvis$skipRenderLayers(RenderLayer layer, PoseStack poseStack, MultiBufferSource buffer,
                                              int packedLight, Entity entity,
                                              float limbSwing, float limbSwingAmount, float partialTick,
                                              float ageInTicks, float netHeadYaw, float headPitch) {
        if (GhostRenderState.isActive()) {
            return;
        }
        layer.render(poseStack, buffer, packedLight, entity,
                limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
    }
}
