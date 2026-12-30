package com.erikedits.tailwind.mixin.detail;

import com.erikedits.tailwind.detail.DetailState;
import com.erikedits.tailwind.detail.NameTags;
import com.erikedits.tailwind.detail.Shadows;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Shadows and name tags, both decided at extract time (before vanilla does the work):
 *  - the block scan under an entity for its shadow is skipped beyond the shadow distance / over the budget,
 *    and the shadow fades out over the last quarter of the distance;
 *  - a name tag beyond the name tag distance is never asked for (no team checks, no display name).
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Shadow
    protected abstract float getShadowRadius(S state);

    @WrapWithCondition(method = "finalizeRenderState",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;extractShadow(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/client/Minecraft;Lnet/minecraft/world/level/Level;)V"))
    private boolean tailwind$shadow(EntityRenderer<T, S> self, S state, Minecraft minecraft, Level level) {
        if (!DetailState.shadowsActive || state.isInvisible || !minecraft.options.entityShadows().get()
                || getShadowRadius(state) <= 0.0F) {
            return true; // vanilla makes no shadow here anyway (or the feature is off)
        }
        if (Shadows.skip(state)) {
            state.shadowPieces.clear();
            state.shadowRadius = 0.0F;
            return false;
        }
        return true;
    }

    @WrapOperation(method = "extractShadow",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getShadowStrength(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)F"))
    private float tailwind$shadowFade(EntityRenderer<T, S> self, S state, Operation<Float> original) {
        return original.call(self, state) * Shadows.fade(state);
    }

    @WrapOperation(method = "extractRenderState",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;shouldShowName(Lnet/minecraft/world/entity/Entity;D)Z"))
    private boolean tailwind$nameTag(EntityRenderer<T, S> self, T entity, double distSq, Operation<Boolean> original) {
        if (NameTags.tooFar(entity, distSq)) {
            return false;
        }
        return original.call(self, entity, distSq) && NameTags.admit(distSq);
    }
}
