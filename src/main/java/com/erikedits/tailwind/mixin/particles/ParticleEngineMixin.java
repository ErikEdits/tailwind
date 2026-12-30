package com.erikedits.tailwind.mixin.particles;

import com.erikedits.tailwind.particles.Particles;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Particle limits at spawn time (see ParticleLimiter): createParticle is refused before the particle object is
 * made, add() (also used directly for block break particles) after. The live counts are recounted after each tick.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Shadow
    @Final
    private Map<ParticleRenderType, ParticleGroup<?>> particles;

    @Unique
    private int tailwind$savedKind = -1;

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void tailwind$refuseNew(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz,
                                   CallbackInfoReturnable<Particle> cir) {
        int saved = Particles.pendingKind();
        if (Particles.createParticle(options, x, y, z)) {
            cir.setReturnValue(null);
            return;
        }
        tailwind$savedKind = saved;
    }

    @Inject(method = "createParticle", at = @At("RETURN"))
    private void tailwind$afterNew(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz,
                                  CallbackInfoReturnable<Particle> cir) {
        Particles.setPendingKind(tailwind$savedKind);
        tailwind$savedKind = -1;
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void tailwind$refuseAdd(Particle particle, CallbackInfo ci) {
        if (Particles.add(particle)) {
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void tailwind$recount(CallbackInfo ci) {
        Particles.beginRecount();
        for (ParticleGroup<?> group : particles.values()) {
            for (Particle p : group.getAll()) {
                Particles.recount(p);
            }
        }
        Particles.endRecount();
    }

    @Inject(method = "clearParticles", at = @At("HEAD"))
    private void tailwind$clear(CallbackInfo ci) {
        Particles.clear();
    }
}
