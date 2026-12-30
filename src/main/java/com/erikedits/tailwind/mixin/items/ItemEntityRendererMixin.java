package com.erikedits.tailwind.mixin.items;

import com.erikedits.tailwind.items.ItemView;
import com.erikedits.tailwind.stats.Stats;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Dropped items far away: the item model is resolved in its cheap form (flat items without edge faces, no
 * glint, see ItemView.beginModel) and a stack shows fewer of its 1 to 5 model copies.
 * The first copies stay where vanilla puts them (same random seed), only the extra ones are left out.
 */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    @Unique
    private static final Stats.Counter COPIES = Stats.counter("items.copies_saved");

    @WrapOperation(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;extractItemGroupRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/client/renderer/item/ItemModelResolver;)V"))
    private void tailwind$cheaperFar(ItemEntityRenderState state, Entity entity, ItemStack stack, ItemModelResolver resolver,
                                    Operation<Void> original) {
        double distSq = state.distanceToCameraSq;
        boolean cheap = ItemView.beginModel(distSq);
        try {
            original.call(state, entity, stack, resolver);
        } finally {
            if (cheap) {
                ItemView.endModel();
            }
        }
        int max = ItemView.maxCopies(distSq);
        if (state.count > max) {
            COPIES.add(state.count - max);
            state.count = max;
        }
    }
}
