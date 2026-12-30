package com.erikedits.tailwind.mixin.particles;

import com.erikedits.tailwind.particles.ParticleCollisions;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.core.particles.ParticleLimit;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.Queue;

/**
 * Same particle tick as vanilla, without the cost of removing dead particles from the middle of the queue.
 *
 * Vanilla ticks the queue (an ArrayDeque inside an EvictingQueue) with an iterator and removes dead particles
 * with iterator.remove(), which shifts up to half of the queue each time: with thousands of bubbles that leave
 * their column every tick this is a lot of copying. Here every particle is taken from the front, ticked, and put
 * back at the end if it is still alive: the same particles are ticked in the same order, and the alive ones end up
 * in the same order as with vanilla, in one pass.
 */
@Mixin(ParticleGroup.class)
public abstract class ParticleGroupMixin<P extends Particle> {
    @Shadow
    @Final
    protected ParticleEngine engine;

    @Shadow
    @Final
    protected Queue<P> particles;

    @Shadow
    private void tickParticle(Particle particle) {
        throw new AssertionError();
    }

    @Inject(method = "tickParticles", at = @At("HEAD"), cancellable = true)
    private void tailwind$tickInOnePass(CallbackInfo ci) {
        if (!ParticleCollisions.on()) {
            return;
        }
        ci.cancel();
        Queue<P> queue = particles;
        int n = queue.size();
        for (int i = 0; i < n; i++) {
            P particle = queue.poll();
            tickParticle(particle);
            if (particle.isAlive()) {
                // never evicts: one was taken out just before
                queue.add(particle);
            } else {
                Optional<ParticleLimit> limit = particle.getParticleLimit();
                if (limit.isPresent()) {
                    ((ParticleEngineAccessor) engine).tailwind$updateCount(limit.get(), -1);
                }
            }
        }
    }
}
