package com.erikedits.tailwind.mixin.redstone;

import com.erikedits.tailwind.redstone.MovingBlockCache;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.feature.BlockFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The moving blocks of the frame: cached ones are written by MovingBlockCache, the drawing loop (vanilla's, or the
 * one Fabric API puts in front of it) then gets an empty list.
 */
@Mixin(BlockFeatureRenderer.class)
public abstract class MovingBlockCacheMixin {
    @WrapOperation(method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;getMovingBlockSubmits()Ljava/util/List;"))
    private List<SubmitNodeStorage.MovingBlockSubmit> tailwind$cached(SubmitNodeCollection collection,
                                                                    Operation<List<SubmitNodeStorage.MovingBlockSubmit>> original,
                                                                    SubmitNodeCollection collectionArg,
                                                                    MultiBufferSource.BufferSource buffers,
                                                                    BlockRenderDispatcher dispatcher,
                                                                    OutlineBufferSource outline) {
        return MovingBlockCache.draw((BlockFeatureRenderer) (Object) this, original.call(collection), buffers, dispatcher, outline);
    }
}
