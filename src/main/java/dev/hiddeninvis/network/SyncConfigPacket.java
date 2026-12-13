package dev.hiddeninvis.network;

import dev.hiddeninvis.RenderMode;
import dev.hiddeninvis.config.HiddenInvisConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server to client: the current visual settings. Purely informational, the client keeps working with
 * its built-in defaults when a server never sends this packet.
 */
public final class SyncConfigPacket {

    private final RenderMode mode;
    private final float opticalStrength;
    private final float opticalOpacity;
    private final float opticalEdgeSoftness;
    private final boolean hideParticles;
    private final float particleHideRadius;

    public SyncConfigPacket(RenderMode mode, float opticalStrength, float opticalOpacity,
                            float opticalEdgeSoftness, boolean hideParticles, float particleHideRadius) {
        this.mode = mode;
        this.opticalStrength = opticalStrength;
        this.opticalOpacity = opticalOpacity;
        this.opticalEdgeSoftness = opticalEdgeSoftness;
        this.hideParticles = hideParticles;
        this.particleHideRadius = particleHideRadius;
    }

    public static SyncConfigPacket current() {
        HiddenInvisConfig.Snapshot snapshot = HiddenInvisConfig.snapshot();
        return new SyncConfigPacket(
                snapshot.mode(),
                snapshot.opticalStrength(),
                snapshot.opticalOpacity(),
                snapshot.opticalEdgeSoftness(),
                snapshot.hideParticles(),
                snapshot.particleHideRadius());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(this.mode);
        buf.writeFloat(this.opticalStrength);
        buf.writeFloat(this.opticalOpacity);
        buf.writeFloat(this.opticalEdgeSoftness);
        buf.writeBoolean(this.hideParticles);
        buf.writeFloat(this.particleHideRadius);
    }

    public static SyncConfigPacket read(FriendlyByteBuf buf) {
        return new SyncConfigPacket(
                buf.readEnum(RenderMode.class),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readFloat());
    }

    public static void handle(SyncConfigPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> dev.hiddeninvis.client.ClientSettings.apply(
                packet.mode, packet.opticalStrength, packet.opticalOpacity, packet.opticalEdgeSoftness,
                packet.hideParticles, packet.particleHideRadius));
    }
}
