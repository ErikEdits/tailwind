package com.erikedits.tailwind.mixin.detail;

import com.erikedits.tailwind.detail.LayerCategory;
import com.erikedits.tailwind.detail.Layers;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Remembers the group of each layer object (equipment, overlay, small detail, keep), so it is a field read. */
@Mixin(RenderLayer.class)
public abstract class RenderLayerMixin implements LayerCategory {
    @Unique
    private byte tailwind$category;

    @Override
    public byte tailwind$category() {
        byte c = tailwind$category;
        if (c == Layers.UNKNOWN) {
            c = Layers.categoryOf((RenderLayer<?, ?>) (Object) this);
            tailwind$category = c;
        }
        return c;
    }
}
