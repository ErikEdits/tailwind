package com.erikedits.tailwind.blockentities;

import com.erikedits.tailwind.core.BlockEntityGate;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Per-kind distance limits (signs, banners, heads, beds, spawner mobs, decorations ...). Vanilla draws them all
 * up to 64 blocks; a setting of 64 means "like vanilla" and costs nothing extra.
 */
final class BeDistanceFilter implements BlockEntityGate.Filter {
    /** Squared distance limit per {@link BeKind}; +inf = no limit. Written by the config listener, read per block entity. */
    static final double[] MAX_SQ = new double[BeKind.COUNT];

    static {
        java.util.Arrays.fill(MAX_SQ, Double.POSITIVE_INFINITY);
    }

    @Override
    public boolean skip(BlockEntity blockEntity, double distSq) {
        return distSq > MAX_SQ[BeKind.of(blockEntity.getType())];
    }
}
