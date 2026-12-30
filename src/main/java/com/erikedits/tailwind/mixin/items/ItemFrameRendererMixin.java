package com.erikedits.tailwind.mixin.items;

import com.erikedits.tailwind.items.ItemView;
import com.erikedits.tailwind.stats.Stats;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Item frames and glow item frames: the frame is always drawn; the framed item only up to
 * items.frameItemDistance (and in its cheap form beyond the model distances), a framed map only up to
 * items.mapDistance. A far map keeps its map-frame look (mapId stays set), only the map picture and its
 * markers are not prepared and not drawn.
 */
@Mixin(ItemFrameRenderer.class)
public abstract class ItemFrameRendererMixin {
    @Unique
    private static final Stats.Counter ITEMS = Stats.counter("items.frame_items_hidden");
    @Unique
    private static final Stats.Counter MAPS = Stats.counter("items.maps_hidden");

    @WrapOperation(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/item/ItemModelResolver;updateForNonLiving(Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/Entity;)V"))
    private void tailwind$framedItem(ItemModelResolver resolver, ItemStackRenderState itemState, ItemStack stack,
                                    ItemDisplayContext context, Entity frame, Operation<Void> original,
                                    @Local(argsOnly = true) ItemFrameRenderState state) {
        double distSq = state.distanceToCameraSq;
        if (ItemView.frameItemFar(distSq)) {
            itemState.clear();
            if (!stack.isEmpty() && !stack.has(DataComponents.MAP_ID)) {
                ITEMS.inc();
            }
            return;
        }
        boolean cheap = ItemView.beginModel(distSq);
        try {
            original.call(resolver, itemState, stack, context, frame);
        } finally {
            if (cheap) {
                ItemView.endModel();
            }
        }
    }

    @WrapOperation(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MapRenderer;extractRenderState(Lnet/minecraft/world/level/saveddata/maps/MapId;Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;Lnet/minecraft/client/renderer/state/MapRenderState;)V"))
    private void tailwind$farMap(MapRenderer mapRenderer, MapId id, MapItemSavedData data, MapRenderState mapState,
                                Operation<Void> original, @Local(argsOnly = true) ItemFrameRenderState state) {
        if (ItemView.mapFar(state.distanceToCameraSq)) {
            mapState.texture = null;
            mapState.decorations.clear();
            MAPS.inc();
            return;
        }
        original.call(mapRenderer, id, data, mapState);
    }

    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MapRenderer;render(Lnet/minecraft/client/renderer/state/MapRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ZI)V"))
    private void tailwind$skipFarMap(MapRenderer mapRenderer, MapRenderState mapState, PoseStack poseStack,
                                    SubmitNodeCollector collector, boolean inFrame, int light, Operation<Void> original) {
        if (mapState.texture != null) {
            original.call(mapRenderer, mapState, poseStack, collector, inFrame, light);
        }
    }
}
