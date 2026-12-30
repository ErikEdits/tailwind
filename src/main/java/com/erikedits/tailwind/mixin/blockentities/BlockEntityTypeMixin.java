package com.erikedits.tailwind.mixin.blockentities;

import com.erikedits.tailwind.blockentities.BeKind;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Keeps the Tailwind kind of a block entity type (see BeKind), so the per-frame lookup is a field read. */
@Mixin(BlockEntityType.class)
public abstract class BlockEntityTypeMixin implements BeKind.Holder {
    @Unique
    private int tailwind$kind = -1;

    @Override
    public int tailwind$kind() {
        return tailwind$kind;
    }

    @Override
    public void tailwind$setKind(int kind) {
        tailwind$kind = kind;
    }
}
