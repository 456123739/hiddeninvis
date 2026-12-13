package dev.hiddeninvis.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.hiddeninvis.HiddenInvis;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.IOException;

/**
 * Client side bootstrap: registers the two core shaders used by the optical camouflage
 * (refraction composite).
 */
@Mod.EventBusSubscriber(modid = HiddenInvis.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientModSetup {

    private ClientModSetup() {
    }

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new net.minecraft.client.renderer.ShaderInstance(event.getResourceProvider(),
                        "hiddeninvis:camo_mask", DefaultVertexFormat.NEW_ENTITY),
                OpticalCamoRenderer::acceptMaskShader);
        event.registerShader(
                new net.minecraft.client.renderer.ShaderInstance(event.getResourceProvider(),
                        "hiddeninvis:camo_blur", DefaultVertexFormat.NEW_ENTITY),
                OpticalCamoRenderer::acceptBlurShader);
        event.registerShader(
                new net.minecraft.client.renderer.ShaderInstance(event.getResourceProvider(),
                        "hiddeninvis:optical_camo", DefaultVertexFormat.NEW_ENTITY),
                OpticalCamoRenderer::acceptCamoShader);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        HiddenInvis.LOGGER.info("Optical camouflage ready (refraction composite)");
        // Touch the client instance once so a broken GL context is reported at start-up, not mid-fight.
        net.minecraft.client.Minecraft.getInstance();
    }
}
