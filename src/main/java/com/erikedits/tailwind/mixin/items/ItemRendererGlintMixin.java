package com.erikedits.tailwind.mixin.items;

import com.erikedits.tailwind.items.CutoutItems;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * With Improved Transparency, vanilla draws the glint of flat items into the item entity target, next to the
 * item. The cutout item type (CutoutItems) writes into the same target, so its glint must go there too.
 */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererGlintMixin {
    @ModifyReturnValue(method = "useTransparentGlint", at = @At("RETURN"))
    private static boolean tailwind$cutoutGlint(boolean original, RenderType renderType) {
        return original || (CutoutItems.is(renderType) && Minecraft.useShaderTransparency());
    }
}
