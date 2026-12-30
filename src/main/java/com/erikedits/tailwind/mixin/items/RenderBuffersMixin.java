package com.erikedits.tailwind.mixin.items;

import com.erikedits.tailwind.items.CutoutItems;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.SequencedMap;

/**
 * Gives the cutout item render type (CutoutItems) its own fixed buffer in the world buffer source, like the
 * translucent item sheet has. Then it is drawn once per frame, at the moment vanilla draws the items
 * (ItemCutoutBatchMixin), instead of going through the shared buffer.
 */
@Mixin(RenderBuffers.class)
public abstract class RenderBuffersMixin {
    @ModifyVariable(method = "<init>", at = @At("STORE"), ordinal = 0)
    private SequencedMap<RenderType, ByteBufferBuilder> tailwind$cutoutItemBuffer(SequencedMap<RenderType, ByteBufferBuilder> fixed) {
        RenderType type = CutoutItems.type();
        if (!fixed.containsKey(type)) {
            fixed.put(type, new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE));
        }
        return fixed;
    }
}
