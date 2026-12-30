package com.erikedits.tailwind.mixin.core;

import com.erikedits.tailwind.core.EntityGate;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Remembers in which frame the entity gate skipped this entity (for Iris' shadow pass). */
@Mixin(Entity.class)
public abstract class EntityMarkMixin implements EntityGate.Mark {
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
