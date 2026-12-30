package com.erikedits.tailwind.mixin.baked;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/** The chunk layer of each block (beds go to the solid layer while they are baked). */
@Mixin(ItemBlockRenderTypes.class)
public interface ItemBlockRenderTypesAccessor {
    @Accessor("TYPE_BY_BLOCK")
    static Map<Block, ChunkSectionLayer> tailwind$typeByBlock() {
        throw new AssertionError();
    }
}
