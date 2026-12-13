package dev.hiddeninvis.mixin.compat;

import dev.hiddeninvis.client.CamoContext;
import dev.hiddeninvis.client.KineticCompat;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional Kinetic adapter, applied by {@code HiddenInvisMixinPlugin} only when Kinetic is installed.
 *
 * <p>All three hooks affect Kinetic's own methods, so there is no Mojang remapping and no dependency
 * on Kinetic classes in this mixin itself. The body is sent through the same position capture as the
 * vanilla player model; capes, held items, head attachments and other Geo layers are skipped.</p>
 */
@Mixin(targets = "com.kinetic.geckolib3.geo.GeoReplacedEntityRenderer", remap = false)
public abstract class KineticRendererMixin {

    private static final String RENDER_ANIMATABLE =
            "renderAnimatableEntity(Lcom/kinetic/client/entity/CustomHumanoidEntity;"
                    + "Lnet/minecraft/resources/ResourceLocation;FFLcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    /** Kinetic returns a null render type for invisible players; ask for the body so we can capture it. */
    @ModifyArg(
            require = 0,
            method = RENDER_ANIMATABLE,
            at = @At(value = "INVOKE", target =
                    "Lcom/kinetic/geckolib3/geo/GeoReplacedEntityRenderer;getRenderType("
                            + "Lnet/minecraft/resources/ResourceLocation;ZZZ)"
                            + "Lnet/minecraft/client/renderer/RenderType;"),
            index = 1)
    private boolean hiddeninvis$forceBodyVisible(boolean visible) {
        return visible || CamoContext.isCapturing();
    }

    /** Redirect only Kinetic's body submission into the capture sink; its pose and animation stay intact. */
    @ModifyArg(
            require = 0,
            method = RENDER_ANIMATABLE,
            at = @At(value = "INVOKE", target =
                    "Lcom/kinetic/geckolib3/geo/GeoReplacedEntityRenderer;render("
                            + "Lcom/kinetic/geckolib3/geo/GeoRenderData;"
                            + "Lcom/kinetic/geckolib3/model/AnimatableEntity;"
                            + "Lnet/minecraft/client/renderer/RenderType;"
                            + "Lcom/mojang/blaze3d/vertex/PoseStack;"
                            + "Lnet/minecraft/client/renderer/MultiBufferSource;II"
                            + "Lcom/kinetic/geckolib3/core/util/Color;)V"),
            index = 4)
    private MultiBufferSource hiddeninvis$captureBody(MultiBufferSource original) {
        return CamoContext.isCapturing() ? KineticCompat.captureBuffer() : original;
    }

    /** Armour, capes, held items and other attachments must not remain visible around the refraction. */
    @Inject(require = 0, method = "renderLayer", at = @At("HEAD"), cancellable = true)
    private void hiddeninvis$skipGeoLayers(CallbackInfo ci) {
        if (CamoContext.isCapturing()) {
            ci.cancel();
        }
    }
}
