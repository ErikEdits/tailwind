package com.erikedits.tailwind.mixin.detail.no_sodium;

import com.erikedits.tailwind.detail.DetailState;
import com.erikedits.tailwind.detail.FastSort;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Radix sort for see-through quads drawn through the buffer source (items). Not applied with Sodium, which has its own. */
@Mixin(MultiBufferSource.BufferSource.class)
public abstract class BufferSourceSortMixin {
    @WrapOperation(
            method = "endBatch(Lnet/minecraft/client/renderer/rendertype/RenderType;Lcom/mojang/blaze3d/vertex/BufferBuilder;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/MeshData;sortQuads(Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;Lcom/mojang/blaze3d/vertex/VertexSorting;)Lcom/mojang/blaze3d/vertex/MeshData$SortState;"))
    private MeshData.SortState tailwind$fastSort(MeshData mesh, ByteBufferBuilder target, VertexSorting sorting, Operation<MeshData.SortState> original) {
        // vanilla ignores the returned state here
        if (DetailState.fastSort && FastSort.sortQuads(mesh, target, sorting)) {
            return null;
        }
        return original.call(mesh, target, sorting);
    }
}
