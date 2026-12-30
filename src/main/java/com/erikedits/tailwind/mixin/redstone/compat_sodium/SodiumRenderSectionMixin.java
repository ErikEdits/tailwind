package com.erikedits.tailwind.mixin.redstone.compat_sodium;

import com.erikedits.tailwind.redstone.RebuildThrottle;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Throttle bookkeeping per Sodium render section (Sodium makes one object per section position). */
@Mixin(value = RenderSection.class, remap = false)
public abstract class SodiumRenderSectionMixin implements RebuildThrottle.Holder {
    @Unique
    private final RebuildThrottle.State tailwind$throttle = new RebuildThrottle.State();

    @Override
    public RebuildThrottle.State tailwind$throttle() {
        return tailwind$throttle;
    }
}
