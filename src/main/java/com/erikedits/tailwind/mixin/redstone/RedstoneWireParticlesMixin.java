package com.erikedits.tailwind.mixin.redstone;

import com.erikedits.tailwind.redstone.RedstoneParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Redstone particles of RedStoneWireBlock: skipped at the spawn site (see RedstoneParticles). */
@Mixin(RedStoneWireBlock.class)
public abstract class RedstoneWireParticlesMixin {
    @Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
    private void tailwind$particles(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        // only when vanilla would spawn something, so the counter counts real particles
        if (state.getValue(BlockStateProperties.POWER) != 0 && RedstoneParticles.skip(pos)) {
            ci.cancel();
        }
    }
}
