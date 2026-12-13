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
            // Safety net: a capture that was never consumed must not survive into the next tick.
            CamoContext.clear();
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            OpticalCamoRenderer.onLevelUnload();
        }
    }

    /**
     * FULL mode: cancel as early as possible so that even mods that render attachments inside
     * {@link RenderPlayerEvent} cannot leak the player's presence.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        CamoContext.clear();
        if (!isHiddenFromLocalPlayer(event.getEntity())) {
            return;
        }
        // Only FULL hides this early. OPTICAL has to reach LivingEntityRenderer, because that is
        // where the geometry of the camouflage silhouette is collected.
        if (ClientSettings.mode() == RenderMode.FULL) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        // Reset first: a stale camo flag can then never bleed into an unrelated entity.
        CamoContext.clear();
        if (!(event.getEntity() instanceof Player player) || !isHiddenFromLocalPlayer(player)) {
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
            if (!(event.getRenderer() instanceof PlayerRenderer)
                    && !KineticCompat.canCapture(event.getRenderer())) {
                // An unknown replacement renderer does not expose a capture entry point. Kinetic has a
                // dedicated adapter and takes the same optical path as vanilla; anything else falls
                // back to a complete hide instead of leaking an opaque model.
                event.setCanceled(true);
                return;
            }
            if (!OpticalCamoRenderer.ready()) {
                event.setCanceled(true);
                return;
            }
            CamoContext.beginCapture();
            CamoCapture.addBounds(player, orthoWidth(), orthoHeight());
        }
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        CamoContext.clear();
    }

    private static float orthoWidth() {
        return Minecraft.getInstance().getMainRenderTarget().width;
    }

    private static float orthoHeight() {
        return Minecraft.getInstance().getMainRenderTarget().height;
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
