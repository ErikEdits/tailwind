package com.erikedits.tailwind.mixin.baked.no_sodium;

import com.erikedits.tailwind.baked.BakeDecision;
import com.erikedits.tailwind.baked.BakedLight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla chunk mesher: a baked block entity is not added to the section's block entity list (no renderer call
 * every frame) and its block model is the baked one. Both answers come from one decision (BakeDecision).
 */
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    @Inject(method = "compile", at = @At("HEAD"))
    private void tailwind$compiling(SectionPos section, RenderSectionRegion region, VertexSorting sorting,
                                   SectionBufferBuilderPack buffers, CallbackInfoReturnable<SectionCompiler.Results> cir) {
        BakedLight.compiling(region);
    }

    @Inject(method = "compile", at = @At("RETURN"))
    private void tailwind$compiled(SectionPos section, RenderSectionRegion region, VertexSorting sorting,
                                  SectionBufferBuilderPack buffers, CallbackInfoReturnable<SectionCompiler.Results> cir) {
        BakedLight.compiling(null);
    }

    @WrapOperation(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionCompiler;handleBlockEntity(Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void tailwind$bakeBlockEntity(SectionCompiler self, SectionCompiler.Results results, BlockEntity be,
                                         Operation<Void> original, @Local BlockState state) {
        if (BakeDecision.vanillaKeepBlockEntity(be, state)) {
            original.call(self, results, be);
        }
    }

    @WrapOperation(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;getBlockModel(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/block/model/BlockStateModel;"))
    private BlockStateModel tailwind$bakedModel(BlockRenderDispatcher dispatcher, BlockState state, Operation<BlockStateModel> original) {
        if (state.hasBlockEntity()) {
            BlockStateModel baked = BakeDecision.vanillaModel(state);
            if (baked != null) {
                return baked;
            }
        }
        return original.call(dispatcher, state);
    }
}
