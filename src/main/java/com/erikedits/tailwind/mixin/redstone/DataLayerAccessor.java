package com.erikedits.tailwind.mixin.redstone;

import net.minecraft.world.level.chunk.DataLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read access to a light layer's nibbles without DataLayer.getData() (which would allocate and change the layer). */
@Mixin(DataLayer.class)
public interface DataLayerAccessor {
    @Accessor("data")
    byte[] tailwind$data();

    @Accessor("defaultValue")
    int tailwind$defaultValue();
}
