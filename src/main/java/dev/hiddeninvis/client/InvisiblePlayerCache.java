package dev.hiddeninvis.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Cached list of the players that are invisible for the local player, refreshed once per client tick.
 *
 * <p>The list is empty in the overwhelming majority of frames, so the per particle check in
 * {@link #shouldHideParticleAt(double, double, double)} is a single volatile read plus an
 * {@code isEmpty()} test.</p>
 */
public final class InvisiblePlayerCache {

    private static volatile List<Player> invisiblePlayers = List.of();

    private InvisiblePlayerCache() {
    }

    public static void refresh() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer self = minecraft.player;
        if (level == null || self == null) {
            invisiblePlayers = List.of();
            return;
        }

        List<Player> found = null;
        for (Player player : level.players()) {
            if (player == null || player.isRemoved() || !player.isAlive()) {
                continue;
            }
            if (!player.isInvisibleTo(self)) {
                continue;
            }
            if (found == null) {
                found = new ArrayList<>(2);
            }
            found.add(player);
        }
        invisiblePlayers = found == null ? List.of() : found;
    }

    /** @return true when at least one player is currently invisible for the local player. */
    public static boolean hasAny() {
        return !invisiblePlayers.isEmpty();
    }

    public static void clear() {
        invisiblePlayers = List.of();
    }

    /**
     * @return true when a particle spawned at the given position belongs to an invisible player and
     *         therefore has to be suppressed.
     */
    public static boolean shouldHideParticleAt(double x, double y, double z) {
        List<Player> players = invisiblePlayers;
        if (players.isEmpty() || !ClientSettings.hideParticles()) {
            return false;
        }
        float radius = ClientSettings.particleHideRadius();
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            if (player == null) {
                continue;
            }
            // Manual box test: no allocation, no AABB creation per particle.
            double minX = player.getX() - 0.5D * player.getBbWidth() - radius;
            double maxX = player.getX() + 0.5D * player.getBbWidth() + radius;
            if (x < minX || x > maxX) {
                continue;
            }
            double minZ = player.getZ() - 0.5D * player.getBbWidth() - radius;
            double maxZ = player.getZ() + 0.5D * player.getBbWidth() + radius;
            if (z < minZ || z > maxZ) {
                continue;
            }
            double minY = player.getY() - radius;
            double maxY = player.getY() + player.getBbHeight() + radius;
            if (y < minY || y > maxY) {
                continue;
            }
            return true;
        }
        return false;
    }
}
