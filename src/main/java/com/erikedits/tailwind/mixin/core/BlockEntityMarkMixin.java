package com.erikedits.tailwind.mixin.core;

import com.erikedits.tailwind.core.BlockEntityGate;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Remembers in which frame the block entity gate skipped this block entity (for Iris' shadow pass). */
@Mixin(BlockEntity.class)
public abstract class BlockEntityMarkMixin implements BlockEntityGate.Mark {
    @Unique
    private long tailwind$skippedFrame;

    @Override
    public long tailwind$skippedFrame() {
        return tailwind$skippedFrame;
    }

    @Override
    public void tailwind$setSkippedFrame(long frame) {
        tailwind$skippedFrame = frame;
    }
}
