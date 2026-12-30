package com.erikedits.tailwind.mixin.items;

import com.erikedits.tailwind.items.BoxCorners;
import com.erikedits.tailwind.items.CutoutItems;
import com.erikedits.tailwind.items.FlatQuads;
import com.erikedits.tailwind.items.ItemView;
import com.erikedits.tailwind.stats.Stats;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.google.common.base.Suppliers;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.item.BlockModelWrapper;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The plain item model (almost every item).
 *
 * - While a far dropped or framed item is resolved (ItemView.beginModel), flat sprite items get only their
 *   front and back quads and the glint is left out. Everywhere else (hand, GUI, near items) this changes nothing.
 * - Models whose sprites have no see-through pixels use the cutout item render type instead of the
 *   depth-sorted translucent one (see CutoutItems), everywhere except the GUI.
 * - The bounding box of the item (computed every frame for dropped and shelf items) uses only the 8 box
 *   corners when that gives exactly the same box (see BoxCorners).
 */
@Mixin(BlockModelWrapper.class)
public abstract class BlockModelWrapperMixin {
    @Unique
    private static final Stats.Counter FLAT = Stats.counter("items.flat_lod");
    @Unique
    private static final Stats.Counter GLINT = Stats.counter("items.glint_off");
    @Unique
    private static final Stats.Counter CUTOUT = Stats.counter("items.cutout");
    @Unique
    private static final Stats.Counter SORTED = Stats.counter("items.sorted");

    @Shadow
    @Final
    private Supplier<Vector3fc[]> extents;

    /** Set at bake time: all sprites of this model are opaque or fully discarded. */
    @Unique
    private boolean tailwind$opaque;

    /** The model's extents reduced to its box corners where exact (computed on first use). */
    @Unique
    private Supplier<Vector3fc[]> tailwind$corners;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void tailwind$checkSprites(List<ItemTintSource> tints, List<BakedQuad> quads, ModelRenderProperties properties,
                                      Function<ItemStack, RenderType> renderType, CallbackInfo ci) {
        this.tailwind$opaque = CutoutItems.eligible(quads);
        Supplier<Vector3fc[]> all = this.extents;
        this.tailwind$corners = Suppliers.memoize(() -> BoxCorners.reduce(all.get()));
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setExtents(Ljava/util/function/Supplier;)V"))
    private void tailwind$cornerExtents(ItemStackRenderState.LayerRenderState layer, Supplier<Vector3fc[]> supplier, Operation<Void> original) {
        original.call(layer, supplier == this.extents && ItemView.enabled() ? this.tailwind$corners : supplier);
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z"))
    @SuppressWarnings("unchecked")
    private boolean tailwind$flatFar(List<BakedQuad> layerQuads, Collection<BakedQuad> modelQuads, Operation<Boolean> original) {
        if (ItemView.flatNow() && modelQuads instanceof List<?>) {
            List<BakedQuad> far = FlatQuads.far((List<BakedQuad>) modelQuads);
            if (far != modelQuads) {
                FLAT.inc();
                return original.call(layerQuads, far);
            }
        }
        return original.call(layerQuads, modelQuads);
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
    private boolean tailwind$noGlintFar(ItemStack stack, Operation<Boolean> original) {
        boolean foil = original.call(stack);
        if (foil && ItemView.noGlintNow()) {
            GLINT.inc();
            return false;
        }
        return foil;
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setRenderType(Lnet/minecraft/client/renderer/rendertype/RenderType;)V"))
    private void tailwind$cutout(ItemStackRenderState.LayerRenderState layer, RenderType type, Operation<Void> original,
                                @Local(argsOnly = true) ItemDisplayContext context) {
        if (type == Sheets.translucentItemSheet() && context != ItemDisplayContext.GUI) {
            if (this.tailwind$opaque && ItemView.cutoutOn() && tailwind$opaqueTints(layer.tintLayers)) {
                CUTOUT.inc();
                original.call(layer, CutoutItems.type());
                return;
            }
            SORTED.inc();
        }
        original.call(layer, type);
    }

    /** A tint color with alpha below 255 makes the translucent shader blend; keep vanilla then (unused slots are -1). */
    @Unique
    private static boolean tailwind$opaqueTints(int[] colors) {
        for (int c : colors) {
            if ((c >>> 24) != 0xFF) {
                return false;
            }
        }
        return true;
    }
}
