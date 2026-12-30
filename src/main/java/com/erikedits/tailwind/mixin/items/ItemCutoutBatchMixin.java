package com.erikedits.tailwind.mixin.items;

import com.erikedits.tailwind.items.CutoutItems;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the cutout items right before the translucent items, the moment vanilla draws all flat items (after
 * the other entities, XP orbs and text backgrounds). So what is drawn over what stays exactly as in vanilla.
 * If this hook ever misses, the buffer is still drawn by the final endBatch() of the pass.
 */
@Mixin(LevelRenderer.class)
public abstract class ItemCutoutBatchMixin {
    @Shadow
    @Final
    private RenderBuffers renderBuffers;

    @Inject(method = {"method_62214", "lambda$addMainPass$1"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Sheets;translucentItemSheet()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private void tailwind$drawCutoutItems(CallbackInfo ci) {
        this.renderBuffers.bufferSource().endBatch(CutoutItems.type());
    }
}
