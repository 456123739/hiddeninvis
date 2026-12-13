package dev.hiddeninvis.client;

import dev.hiddeninvis.HiddenInvis;
import dev.hiddeninvis.RenderMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client side rendering rules.
 *
 * <p>Everything is driven by the vanilla invisibility flag, which is already synchronised to every
 * client, so no per frame network traffic or extra state tracking is needed.</p>
 */
@Mod.EventBusSubscriber(modid = HiddenInvis.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientEventHandler {

    private ClientEventHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            InvisiblePlayerCache.refresh();
            // Never let a ghost state survive a tick, whatever another mod does to the render pass.
            GhostRenderState.clear();
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            OpticalCamoRenderer.onLevelUnload();
        }
    }

    /**
     * FULL/OPTICAL mode: cancel as early as possible so that even mods that render attachments
     * inside {@link RenderPlayerEvent} cannot leak the player's presence.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        GhostRenderState.clear();
        Player player = event.getEntity();
        if (!isHiddenFromLocalPlayer(player)) {
            return;
        }
        // Only FULL hides this early. OPTICAL has to reach LivingEntityRenderer so the camouflage
        // body is actually drawn (and so mods that take over the player render keep working).
        if (ClientSettings.mode() == RenderMode.FULL) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        // Reset first: a stale camo flag can then never bleed into an unrelated entity.
        GhostRenderState.clear();
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!isHiddenFromLocalPlayer(player)) {
            return;
        }
        RenderMode mode = ClientSettings.mode();
        if (mode == RenderMode.FULL) {
            // Skips the model, every render layer (armour, cape, held item, TACZ guns, curios, ...),
            // the name tag and the hand layers - all in one go, with no per layer cost.
            event.setCanceled(true);
            return;
        }
        if (mode == RenderMode.OPTICAL) {
            if (!(event.getRenderer() instanceof PlayerRenderer)) {
                // The player renderer was replaced by another mod (kinetic, YSM, ...). Its drawing
                // never goes through LivingEntityRenderer#render, so we cannot tint or refract it -
                // degrade to a complete hide instead of showing a fully opaque model.
                event.setCanceled(true);
                return;
            }
            GhostRenderState.beginOptical();
        }
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        GhostRenderState.clear();
    }

    private static boolean isHiddenFromLocalPlayer(Player player) {
        if (player == null || ClientSettings.mode() == RenderMode.VANILLA) {
            return false;
        }
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null) {
            return false;
        }
        // Vanilla semantics: false for spectators and for teammates that can see friendly invisibles,
        // so those cases keep their vanilla appearance instead of being hidden.
        return player.isInvisibleTo(self);
    }
}
