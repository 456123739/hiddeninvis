package dev.hiddeninvis.mixin;

import dev.hiddeninvis.client.InvisiblePlayerCache;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every particle that reaches this client - potion swirls, running dust, splash, block dust,
 * modded effects - is created here, so this is the only place needed to silence all of them
 * around an invisible player.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

    @Inject(require = 0, method = MixinTargets.PARTICLE_ENGINE_CREATE_PARTICLE, at = @At("HEAD"), cancellable = true)
    private void hiddeninvis$suppressParticlesOfInvisiblePlayers(ParticleOptions options,
                                                                 double x, double y, double z,
                                                                 double xSpeed, double ySpeed, double zSpeed,
                                                                 CallbackInfoReturnable<Particle> cir) {
        if (InvisiblePlayerCache.shouldHideParticleAt(x, y, z)) {
            // createParticle is @Nullable, so null is a valid "nothing was spawned" answer.
            cir.setReturnValue(null);
        }
    }
}
