package com.erikedits.tailwind.mixin.redstone;

import com.erikedits.tailwind.redstone.MovingBlocks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.feature.BlockFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts and times the moving blocks (pistons) drawn per frame, for the stats and the tests. */
@Mixin(BlockFeatureRenderer.class)
public abstract class MovingBlockTimeMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void tailwind$start(SubmitNodeCollection collection, MultiBufferSource.BufferSource buffers,
                               BlockRenderDispatcher dispatcher, OutlineBufferSource outline, CallbackInfo ci) {
        MovingBlocks.begin(collection.getMovingBlockSubmits().size());
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void tailwind$end(SubmitNodeCollection collection, MultiBufferSource.BufferSource buffers,
                             BlockRenderDispatcher dispatcher, OutlineBufferSource outline, CallbackInfo ci) {
        MovingBlocks.end();
    }
}
