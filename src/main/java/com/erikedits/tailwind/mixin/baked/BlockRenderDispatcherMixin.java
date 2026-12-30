package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.BakeDecision;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Block breaking cracks: the block entity renderer draws them on chests etc.; a baked one is not drawn by its renderer,
 * so the cracks are drawn on the baked model instead (the normal way for blocks).
 */
@Mixin(BlockRenderDispatcher.class)
public abstract class BlockRenderDispatcherMixin {
    @WrapOperation(method = "renderBreakingTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockModelShaper;getBlockModel(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/block/model/BlockStateModel;"))
    private BlockStateModel tailwind$bakedCracks(BlockModelShaper shaper, BlockState state, Operation<BlockStateModel> original,
                                                @Local(argsOnly = true) BlockPos pos) {
        if (state.hasBlockEntity()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.isSameThread()) {
                BlockStateModel baked = BakeDecision.decide(state, mc.level.getBlockEntity(pos));
                if (baked != null) {
                    return baked;
                }
            }
        }
        return original.call(shaper, state);
    }
}
