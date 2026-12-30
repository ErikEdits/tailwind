package com.erikedits.tailwind.mixin.redstone.no_sodium;

import com.erikedits.tailwind.redstone.RebuildThrottle;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Throttle bookkeeping per vanilla render section; cleared when the section is moved to another position. */
@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class RenderSectionMixin implements RebuildThrottle.Holder {
    @Unique
    private final RebuildThrottle.State tailwind$throttle = new RebuildThrottle.State();

    @Override
    public RebuildThrottle.State tailwind$throttle() {
        return tailwind$throttle;
    }

    @Inject(method = "setSectionNode", at = @At("HEAD"))
    private void tailwind$moved(long node, CallbackInfo ci) {
        // also called from the constructor; the null check keeps it safe whatever order the initialisers run in
        if (tailwind$throttle != null) {
            tailwind$throttle.reset();
        }
    }
}
