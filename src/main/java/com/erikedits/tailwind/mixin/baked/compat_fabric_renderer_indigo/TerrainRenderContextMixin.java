package com.erikedits.tailwind.mixin.baked.compat_fabric_renderer_indigo;

import com.erikedits.tailwind.baked.BakeDecision;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Fabric API's Indigo renderer (vanilla chunk building without Sodium) takes each block model itself instead of
 * the vanilla getBlockModel call in SectionCompiler.compile: hand it the baked model there too.
 */
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainRenderContext", remap = false)
// Named by string: Fabric API is not a compile dependency.
public abstract class TerrainRenderContextMixin {
    @ModifyVariable(method = "bufferModel", at = @At("HEAD"), argsOnly = true)
    private BlockStateModel tailwind$bakedModel(BlockStateModel model, BlockStateModel same, BlockState state, BlockPos pos) {
        if (state.hasBlockEntity()) {
            BlockStateModel baked = BakeDecision.vanillaModel(state);
            if (baked != null) {
                return baked;
            }
        }
        return model;
    }
}
