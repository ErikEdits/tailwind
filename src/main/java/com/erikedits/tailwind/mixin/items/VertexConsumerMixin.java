package com.erikedits.tailwind.mixin.items;

import com.erikedits.tailwind.items.QuadScratch;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.util.ARGB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * The two default {@code putBulkData} methods, rewritten without per-quad garbage on the render thread (see
 * {@link QuadScratch}). The math is vanilla's, step by step. Consumers that override these methods (Sodium's and
 * Iris's BufferBuilder) are not affected unless they call back into the defaults, which then also get the same
 * values as before.
 */
@Mixin(VertexConsumer.class)
public interface VertexConsumerMixin {
    /**
     * @author ErikEdits
     * @reason reuse the brightness and light arrays on the render thread instead of two new arrays per quad
     */
    @Overwrite
    default void putBulkData(PoseStack.Pose pose, BakedQuad quad, float red, float green, float blue, float alpha,
                             int light, int overlay) {
        VertexConsumer self = (VertexConsumer) (Object) this;
        if (QuadScratch.claimArrays()) {
            try {
                self.putBulkData(pose, quad, QuadScratch.brightness(), red, green, blue, alpha,
                        QuadScratch.light(light), overlay);
            } finally {
                QuadScratch.releaseArrays();
            }
        } else {
            self.putBulkData(pose, quad, new float[]{1.0F, 1.0F, 1.0F, 1.0F}, red, green, blue, alpha,
                    new int[]{light, light, light, light}, overlay);
        }
    }

    /**
     * @author ErikEdits
     * @reason reuse the normal and position vectors on the render thread instead of five new vectors per quad
     */
    @Overwrite
    default void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green,
                             float blue, float alpha, int[] lightmap, int overlay) {
        VertexConsumer self = (VertexConsumer) (Object) this;
        boolean scratch = QuadScratch.claimVectors();
        try {
            Vector3fc direction = quad.direction().getUnitVec3f();
            Matrix4f matrix = pose.pose();
            Vector3f normal = pose.transformNormal(direction, scratch ? QuadScratch.normal() : new Vector3f());
            int emission = quad.lightEmission();

            for (int v = 0; v < 4; v++) {
                Vector3fc position = quad.position(v);
                long uv = quad.packedUV(v);
                float shade = brightness[v];
                int color = ARGB.colorFromFloat(alpha, shade * red, shade * green, shade * blue);
                int packedLight = LightTexture.lightCoordsWithEmission(lightmap[v], emission);
                Vector3f p = matrix.transformPosition(position, scratch ? QuadScratch.position() : new Vector3f());
                float u = UVPair.unpackU(uv);
                float w = UVPair.unpackV(uv);
                self.addVertex(p.x(), p.y(), p.z(), color, u, w, overlay, packedLight, normal.x(), normal.y(), normal.z());
            }
        } finally {
            if (scratch) {
                QuadScratch.releaseVectors();
            }
        }
    }
}
