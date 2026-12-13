package dev.hiddeninvis;

import dev.hiddeninvis.config.HiddenInvisConfig;
import dev.hiddeninvis.network.NetworkHandler;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * Pushes the server configuration to every connected client whenever the file is (re)loaded.
 */
public final class ModConfigEventHandler {

    private ModConfigEventHandler() {
    }

    public static void onLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == HiddenInvisConfig.SPEC) {
            NetworkHandler.broadcastConfig();
        }
    }

    public static void onReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == HiddenInvisConfig.SPEC) {
            NetworkHandler.broadcastConfig();
        }
    }
}
