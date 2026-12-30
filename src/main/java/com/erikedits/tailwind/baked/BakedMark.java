package com.erikedits.tailwind.baked;

/**
 * Per block entity state of the baking, added to every BlockEntity by mixin.baked.BlockEntityBakedMixin.
 *
 * "dynamic" is written on the render thread and read by the chunk builder threads: true = this block entity
 * must not be baked into the next mesh of its section (its lid moves, the block entity renderer draws it).
 * Everything else is render thread only, except {@link #tailwind$setSkippedOpen(boolean)} which the builder
 * threads set when they found a moving lid that was not tracked yet.
 */
public interface BakedMark {
    boolean tailwind$dynamic();

    void tailwind$setDynamic(boolean dynamic);

    /** In {@link Lids}' list of block entities whose lid is (or may soon be) moving. Render thread. */
    boolean tailwind$tracked();

    void tailwind$setTracked(boolean tracked);

    /** Last lid event from the server: true = opened (someone looks inside), false = closed. Render thread. */
    boolean tailwind$openEvent();

    void tailwind$setOpenEvent(boolean open);

    /** Ticks the lid has been at rest (closed) while tracked. Render thread. */
    int tailwind$restTicks();

    void tailwind$setRestTicks(int ticks);

    /** Client tick until which the block entity stays dynamic even without an event (own click on it). */
    long tailwind$prewarmUntil();

    void tailwind$setPrewarmUntil(long tick);

    /** A builder thread left this block entity out of a mesh because its lid moved (volatile). */
    boolean tailwind$skippedOpen();

    void tailwind$setSkippedOpen(boolean skipped);
}
