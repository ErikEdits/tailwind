package com.erikedits.tailwind.mixin.entities;

import com.erikedits.tailwind.entities.EntityData;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Remembers the frame in which an entity was last drawn (its render state made). Entities that EntityCulling
 * culls never get here (it answers earlier in LevelRenderer.extractEntity), so they count as not drawn.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityDrawnMixin {
    @Inject(method = "extractEntity", at = @At("HEAD"))
    private <E extends Entity> void tailwind$drawn(E entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
        ((EntityData) entity).tailwind$setDrawnFrame(Stats.frame());
    }
}
