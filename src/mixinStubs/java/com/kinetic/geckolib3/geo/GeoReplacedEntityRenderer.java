package com.kinetic.geckolib3.geo;

import com.kinetic.client.entity.CustomHumanoidEntity;
import com.kinetic.geckolib3.core.util.Color;
import com.kinetic.geckolib3.model.AnimatableEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Compile-time signature stub for the optional Kinetic mixin; never packaged. */
public abstract class GeoReplacedEntityRenderer {
    public void renderAnimatableEntity(CustomHumanoidEntity entity, ResourceLocation texture,
                                       float yaw, float partialTick, PoseStack poseStack,
                                       MultiBufferSource bufferSource, int packedLight) {
    }

    public RenderType getRenderType(ResourceLocation texture, boolean visible, boolean glowing,
                                    boolean translucent) {
        return null;
    }

    public void render(GeoRenderData data, AnimatableEntity animatable, RenderType type,
                       PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay, Color color) {
    }

    protected void renderLayer(PoseStack poseStack, MultiBufferSource buffer,
                               CustomHumanoidEntity animatable, GeoRenderData data,
                               int packedLight, int overlay) {
    }
}
