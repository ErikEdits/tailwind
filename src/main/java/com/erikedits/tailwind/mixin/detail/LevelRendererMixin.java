package com.erikedits.tailwind.mixin.detail;

import com.erikedits.tailwind.detail.ItemStatePool;
import com.erikedits.tailwind.detail.Layers;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Frame context for the far-layer decisions: the zoom factor of this frame (from the projection matrix, so
 * the spyglass and zoom mods count), "now the world's entities are extracted" (item state pool) and "now the
 * world's entities are submitted" (not a GUI entity preview).
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    /** tan(70 degrees / 2): vanilla's default field of view gives zoom 1. */
    @org.spongepowered.asm.mixin.Unique
    private static final double TAILWIND$TAN_35 = 0.7002075382097097;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void tailwind$frameZoom(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker, boolean renderOutline, Camera camera,
                                   Matrix4f view, Matrix4f projection, Matrix4f cullingProjection, GpuBufferSlice fog, Vector4f fogColor,
                                   boolean worldFog, CallbackInfo ci) {
        double zoom = projection.m11() * TAILWIND$TAN_35;
        if (!(zoom > 1.0) || Double.isInfinite(zoom)) {
            zoom = 1.0; // wider than 70 degrees or an unusual matrix: never earlier than the set distances
        }
        Layers.zoomSq = zoom * zoom;
    }

    @Inject(method = "extractVisibleEntities", at = @At("HEAD"))
    private void tailwind$extractStart(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState state, CallbackInfo ci) {
        ItemStatePool.inLevelExtract = true;
    }

    @Inject(method = "extractVisibleEntities", at = @At("RETURN"))
    private void tailwind$extractEnd(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState state, CallbackInfo ci) {
        ItemStatePool.inLevelExtract = false;
    }

    @Inject(method = "submitEntities", at = @At("HEAD"))
    private void tailwind$submitStart(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector collector, CallbackInfo ci) {
        Layers.inLevel = true;
    }

    @Inject(method = "submitEntities", at = @At("RETURN"))
    private void tailwind$submitEnd(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector collector, CallbackInfo ci) {
        Layers.inLevel = false;
    }
}
