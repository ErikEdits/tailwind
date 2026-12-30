package com.erikedits.tailwind.mixin.baked.compat_sodium;

import com.erikedits.tailwind.baked.BakeDecision;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sodium's chunk mesher: a baked block entity gets the baked block model; right after, Sodium asks the render
 * predicate (SodiumBaked) whether it goes into the section's block entity list, which answers from the same
 * decision.
 */
@Mixin(value = ChunkBuilderMeshingTask.class, remap = false)
public abstract class ChunkBuilderMeshingTaskMixin {
    @WrapOperation(
            method = "execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;",
            at = @At(value = "INVOKE", remap = true,
                    target = "Lnet/minecraft/client/renderer/block/BlockModelShaper;getBlockModel(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/block/model/BlockStateModel;"))
    private BlockStateModel tailwind$bakedModel(BlockModelShaper shaper, BlockState state, Operation<BlockStateModel> original,
                                               @Local LevelSlice slice, @Local(ordinal = 0) BlockPos.MutableBlockPos pos) {
        if (state.hasBlockEntity()) {
            BlockStateModel baked = BakeDecision.sodiumModel(state, slice, pos);
            if (baked != null) {
                return baked;
            }
        }
        return original.call(shaper, state);
    }
}
