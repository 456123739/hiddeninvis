package dev.hiddeninvis;

import com.mojang.logging.LogUtils;
import dev.hiddeninvis.config.HiddenInvisConfig;
import dev.hiddeninvis.network.NetworkHandler;
import dev.hiddeninvis.server.InvisibilityServerHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(HiddenInvis.MODID)
public final class HiddenInvis {

    public static final String MODID = "hiddeninvis";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HiddenInvis() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, HiddenInvisConfig.SPEC, "hiddeninvis-server.toml");

        NetworkHandler.register();

        modBus.addListener(ModConfigEventHandler::onLoading);
        modBus.addListener(ModConfigEventHandler::onReloading);

        MinecraftForge.EVENT_BUS.register(new InvisibilityServerHandler());
    }
}
