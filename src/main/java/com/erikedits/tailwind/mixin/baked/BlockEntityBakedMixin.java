package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.BakedMark;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The per block entity state of the baking (see BakedMark). */
@Mixin(BlockEntity.class)
public abstract class BlockEntityBakedMixin implements BakedMark {
    @Unique
    private volatile boolean tailwind$dynamic;
    @Unique
    private volatile boolean tailwind$skippedOpen;
    @Unique
    private boolean tailwind$tracked;
    @Unique
    private boolean tailwind$openEvent;
    @Unique
    private int tailwind$restTicks;
    @Unique
    private long tailwind$prewarmUntil;

    @Override
    public boolean tailwind$dynamic() {
        return tailwind$dynamic;
    }

    @Override
    public void tailwind$setDynamic(boolean dynamic) {
        tailwind$dynamic = dynamic;
    }

    @Override
    public boolean tailwind$tracked() {
        return tailwind$tracked;
    }

    @Override
    public void tailwind$setTracked(boolean tracked) {
        tailwind$tracked = tracked;
    }

    @Override
    public boolean tailwind$openEvent() {
        return tailwind$openEvent;
    }

    @Override
    public void tailwind$setOpenEvent(boolean open) {
        tailwind$openEvent = open;
    }

    @Override
    public int tailwind$restTicks() {
        return tailwind$restTicks;
    }

    @Override
    public void tailwind$setRestTicks(int ticks) {
        tailwind$restTicks = ticks;
    }

    @Override
    public long tailwind$prewarmUntil() {
        return tailwind$prewarmUntil;
    }

    @Override
    public void tailwind$setPrewarmUntil(long tick) {
        tailwind$prewarmUntil = tick;
    }

    @Override
    public boolean tailwind$skippedOpen() {
        return tailwind$skippedOpen;
    }

    @Override
    public void tailwind$setSkippedOpen(boolean skipped) {
        tailwind$skippedOpen = skipped;
    }
}
