package com.erikedits.tailwind.mixin.detail.compat_entityculling;

import com.erikedits.tailwind.detail.NameTags;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * EntityCulling draws the name tags of mobs hidden behind walls through its own tag-only render state, built
 * without the vanilla extract (so the Tailwind name tag distance never saw it). Such states have no camera
 * distance set; the name tag distance and budget are applied to them here, at submit time.
 */
@Mixin(EntityRenderer.class)
public abstract class CulledNameTagMixin {
    @WrapWithCondition(method = "submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submitNameTag(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V"))
    private boolean tailwind$culledTag(EntityRenderer<?, ?> renderer, EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                                      CameraRenderState camera) {
        if (state.nameTag == null || state.distanceToCameraSq != 0.0 || !state.isInvisible) {
            return true; // normal state: handled at extract time
        }
        Vec3 c = camera.pos;
        double dx = state.x - c.x;
        double dy = state.y - c.y;
        double dz = state.z - c.z;
        return !NameTags.dropLateTag(state instanceof AvatarRenderState, dx * dx + dy * dy + dz * dz);
    }
}
