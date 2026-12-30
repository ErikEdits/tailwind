package com.erikedits.tailwind.mixin.detail.no_sodium;

import com.erikedits.tailwind.detail.FastSort;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.ByteBuffer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Lets FastSort store its index buffer, and gives the vanilla order for the test's verify mode. */
@Mixin(MeshData.class)
public abstract class MeshDataMixin implements FastSort.SortableMesh {
    @Shadow
    private ByteBufferBuilder.@Nullable Result indexBuffer;

    @Shadow
    private static CompactVectorArray unpackQuadCentroids(ByteBuffer byteBuffer, int vertexCount, VertexFormat format) {
        throw new AssertionError();
    }

    @Override
    public void tailwind$setIndexBuffer(ByteBufferBuilder.Result result) {
        this.indexBuffer = result;
    }

    @Override
    public int[] tailwind$vanillaOrder(VertexSorting sorting) {
        MeshData self = (MeshData) (Object) this;
        MeshData.DrawState ds = self.drawState();
        return sorting.sort(unpackQuadCentroids(self.vertexBuffer(), ds.vertexCount(), ds.format()));
    }
}
