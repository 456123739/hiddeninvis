package dev.hiddeninvis.client;

import dev.hiddeninvis.HiddenInvis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;

import java.io.IOException;

/**
 * Client side bootstrap: registers the optical camouflage core shader and bakes the shimmer frames
 * used when a shader pack is active.
 */
@Mod.EventBusSubscriber(modid = HiddenInvis.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientModSetup {

    private ClientModSetup() {
    }

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new ShaderInstance(event.getResourceProvider(), "hiddeninvis:optical_camo", DefaultVertexFormat.NEW_ENTITY),
                OpticalCamoRenderer::acceptShader);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(CamoNoiseTextures::create);
        HiddenInvis.LOGGER.info("Optical camouflage renderer ready (refraction + shimmer fallback)");
        // Touch the client instance once so a broken GL context is reported at start-up, not mid-fight.
        Minecraft.getInstance();
    }
}
