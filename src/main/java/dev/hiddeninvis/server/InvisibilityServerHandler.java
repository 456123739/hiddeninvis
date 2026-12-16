package dev.hiddeninvis.server;

import dev.hiddeninvis.config.HiddenInvisConfig;
import dev.hiddeninvis.network.NetworkHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Server side rules: damage breaks invisibility, and the settings are pushed to joining clients.
 */
public final class InvisibilityServerHandler {

    private final Map<UUID, Long> reapplyLockedUntil = new HashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        breakInvisibility(event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        breakInvisibility(event.getEntity());
    }

    private void breakInvisibility(net.minecraft.world.entity.LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }
        if (!player.hasEffect(MobEffects.INVISIBILITY)) {
            return;
        }
        HiddenInvisConfig.Snapshot config = HiddenInvisConfig.snapshot();
        if (!config.breakOnDamage()) {
            return;
        }
        player.removeEffect(MobEffects.INVISIBILITY);
        if (config.blockReapplySeconds() > 0) {
            pruneLockouts(player.level().getGameTime());
            reapplyLockedUntil.put(player.getUUID(),
                    player.level().getGameTime() + config.blockReapplySeconds() * 20L);
        }
    }

    @SubscribeEvent
    public void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (reapplyLockedUntil.isEmpty() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MobEffect effect = event.getEffectInstance().getEffect();
        Long until = reapplyLockedUntil.get(player.getUUID());
        if (blocksReapply(effect, player.level().getGameTime(), until)) {
            event.setResult(Event.Result.DENY);
        } else if (effect == MobEffects.INVISIBILITY && until != null) {
            // Lockout expired for invisibility: forget it.
            reapplyLockedUntil.remove(player.getUUID());
        }
    }

    /**
     * The single decision used by {@link #onEffectApplicable}: only the invisibility effect is ever
     * blocked, and only while that player's own post-damage lockout is still running. Every other
     * effect - night vision, strength, anything - is never touched.
     *
     * <p>Kept as a pure function so it can be tested headlessly against the real effect registry.</p>
     */
    static boolean blocksReapply(MobEffect effect, long gameTime, Long lockedUntil) {
        return effect == MobEffects.INVISIBILITY && lockedUntil != null && gameTime < lockedUntil;
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            NetworkHandler.sendConfigTo(player);
        }
    }

    private void pruneLockouts(long gameTime) {
        if (reapplyLockedUntil.size() < 64) {
            return;
        }
        Iterator<Map.Entry<UUID, Long>> iterator = reapplyLockedUntil.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue() <= gameTime) {
                iterator.remove();
            }
        }
    }
}
