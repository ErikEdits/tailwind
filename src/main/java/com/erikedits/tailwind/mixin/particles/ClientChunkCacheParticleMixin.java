package com.erikedits.tailwind.mixin.particles;

import com.erikedits.tailwind.particles.ParticleCollisions;
import net.minecraft.client.multiplayer.ClientChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A chunk arrived from the server: the particle collision cache forgets everything. */
@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheParticleMixin {
    @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
    private void tailwind$chunkArrived(CallbackInfoReturnable<?> cir) {
        ParticleCollisions.clearAll();
    }
}
