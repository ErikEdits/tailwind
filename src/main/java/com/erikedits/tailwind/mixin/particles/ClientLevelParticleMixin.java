package com.erikedits.tailwind.mixin.particles;

import com.erikedits.tailwind.particles.Particles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the particle limiter which particles vanilla shows at any distance ("forced": override limiter or
 * /particle force), and never refuses the particles of the block you are mining or of blocks broken right next
 * to you.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelParticleMixin {
    @Inject(method = "doAddParticle", at = @At("HEAD"))
    private void tailwind$forcedStart(ParticleOptions options, boolean force, boolean alwaysVisible, double x, double y, double z,
                                     double dx, double dy, double dz, CallbackInfo ci) {
        Particles.setForced(force);
    }

    @Inject(method = "doAddParticle", at = @At("RETURN"))
    private void tailwind$forcedEnd(ParticleOptions options, boolean force, boolean alwaysVisible, double x, double y, double z,
                                   double dx, double dy, double dz, CallbackInfo ci) {
        Particles.setForced(false);
    }

    @Inject(method = "addBreakingBlockEffect", at = @At("HEAD"))
    private void tailwind$miningStart(BlockPos pos, Direction side, CallbackInfo ci) {
        Particles.beginImportant();
    }

    @Inject(method = "addBreakingBlockEffect", at = @At("RETURN"))
    private void tailwind$miningEnd(BlockPos pos, Direction side, CallbackInfo ci) {
        Particles.endImportant();
    }

    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"))
    private void tailwind$destroyStart(BlockPos pos, BlockState state, CallbackInfo ci) {
        Particles.beginDestroy(pos);
    }

    @Inject(method = "addDestroyBlockEffect", at = @At("RETURN"))
    private void tailwind$destroyEnd(BlockPos pos, BlockState state, CallbackInfo ci) {
        Particles.endDestroy();
    }
}
