package com.erikedits.tailwind.mixin.redstone.no_sodium;

import com.erikedits.tailwind.redstone.RebuildThrottle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Every section marked dirty from outside (block changes, light changes): count how often it changes. */
@Mixin(ViewArea.class)
public abstract class ViewAreaMixin {
    @WrapOperation(method = "setDirty",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;setDirty(Z)V"))
    private void tailwind$dirty(SectionRenderDispatcher.RenderSection section, boolean playerChanged, Operation<Void> original) {
        RebuildThrottle.onDirty(((RebuildThrottle.Holder) section).tailwind$throttle());
        original.call(section, playerChanged);
    }
}
