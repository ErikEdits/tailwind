package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.stats.Stats;

/** Drawing of moving blocks (pistons): counted and timed per frame. */
public final class MovingBlocks {
    public static final Stats.Counter DRAWN = Stats.counter("redstone.moving_blocks");
    public static final Stats.Counter TIME_US = Stats.counter("redstone.moving_blocks_us");

    private static long start;
    private static long nanos;

    private MovingBlocks() {
    }

    public static void begin(int count) {
        if (MovingBlockCache.recording) {
            return; // the cache's own single-block call inside the frame's call
        }
        DRAWN.add(count);
        start = System.nanoTime();
    }

    public static void end() {
        if (MovingBlockCache.recording) {
            return;
        }
        nanos += System.nanoTime() - start;
        long us = nanos / 1000;
        if (us > 0) {
            TIME_US.add(us);
            nanos -= us * 1000;
        }
    }
}
