package com.erikedits.tailwind.mixin.detail;

import com.erikedits.tailwind.detail.DetailState;
import com.erikedits.tailwind.detail.LayerCategory;
import com.erikedits.tailwind.detail.Layers;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Far mobs: their extra model layers (equipment, overlays, small details) are not submitted, see {@link Layers}.
 * When every layer of a mob is skipped, the model pose vanilla sets up only for the layers is skipped too.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>> {
    @Shadow
    @Final
    protected List<RenderLayer<S, M>> layers;

    /** Squared distance from which every layer of this renderer is skipped (NEVER if one is always drawn). */
    @Unique
    private double tailwind$allLayersFarSq;
    @Unique
    private int tailwind$generation = -1;
    @Unique
    private int tailwind$layerCount = -1;

    @WrapWithCondition(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Ljava/lang/Object;)V"))
    private boolean tailwind$poseForLayers(EntityModel<?> model, Object state) {
        double d = Layers.effectiveDistSq((LivingEntityRenderState) state);
        if (d < 0) {
            return true;
        }
        if (tailwind$generation != DetailState.generation || tailwind$layerCount != layers.size()) {
            double far = 0;
            for (RenderLayer<S, M> layer : layers) {
                far = Math.max(far, Layers.limitSq(((LayerCategory) layer).tailwind$category()));
            }
            tailwind$allLayersFarSq = far;
            tailwind$generation = DetailState.generation;
            tailwind$layerCount = layers.size();
        }
        return d < tailwind$allLayersFarSq;
    }

    @WrapWithCondition(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"))
    private boolean tailwind$layer(RenderLayer<?, ?> layer, PoseStack poseStack, SubmitNodeCollector collector, int light,
                                  EntityRenderState state, float yRot, float xRot) {
        double d = Layers.effectiveDistSq((LivingEntityRenderState) state);
        if (d < 0) {
            return true;
        }
        if (d >= Layers.limitSq(((LayerCategory) layer).tailwind$category())) {
            Layers.SKIPPED.inc();
            return false;
        }
        return true;
    }
}
