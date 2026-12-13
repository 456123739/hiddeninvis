package dev.hiddeninvis.network;

import dev.hiddeninvis.HiddenInvis;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Single tiny channel used to hand the server side settings to clients.
 * The channel accepts vanilla peers, so servers and clients can never be refused because of it.
 */
public final class NetworkHandler {

    private static final String PROTOCOL_VERSION = "3";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(HiddenInvis.MODID, "main"),
            () -> PROTOCOL_VERSION,
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION),
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION));

    private NetworkHandler() {
    }

    public static void register() {
        CHANNEL.messageBuilder(SyncConfigPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncConfigPacket::write)
                .decoder(SyncConfigPacket::read)
                .consumerMainThread(SyncConfigPacket::handle)
                .add();
    }

    /** Sends the current settings, silently skipping clients that do not have the mod installed. */
    public static void sendConfigTo(ServerPlayer player) {
        if (player == null || player.connection == null || player.connection.connection == null) {
            return;
        }
        if (!CHANNEL.isRemotePresent(player.connection.connection)) {
            return;
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), SyncConfigPacket.current());
    }

    public static void broadcastConfig() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendConfigTo(player);
        }
    }
}
