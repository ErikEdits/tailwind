package com.erikedits.tailwind.mixin.blockentities;

import com.erikedits.tailwind.blockentities.BlockEntities;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hands the culling frustum of the frame to the block entity frustum filter (vanilla and Sodium). */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererFrustumMixin {
    @ModifyExpressionValue(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;prepareCullFrustum(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/client/renderer/culling/Frustum;"))
    private Frustum tailwind$captureFrustum(Frustum frustum) {
        BlockEntities.setFrustum(frustum);
        return frustum;
    }
}
