package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.config.RedstoneSettings;
import com.erikedits.tailwind.core.BlockEntityGate;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * Block entity gate filter "redstone.pistons": blocks that a piston is moving right now. The game re-tessellates
 * every moving block (and the piston head) from its block model in every frame, with smooth lighting, which is
 * expensive when a farm has many pistons firing at once.
 *
 *  - farther than {@code pistonDistance}: not drawn while moving (vanilla stops at 68 blocks); the block shows up
 *    where it lands as soon as the move is over (2 ticks).
 *  - at most {@code maxMovingPistons} per frame, the nearest ones: a distance histogram of last frame's moving
 *    blocks gives this frame's cut-off distance, so no sorting and no allocation.
 */
public final class MovingPistons implements BlockEntityGate.Filter {
    static final MovingPistons INSTANCE = new MovingPistons();

    /** One bucket per block of distance, 0 .. 68. */
    private static final int BUCKETS = 70;
    private final int[] histogram = new int[BUCKETS];

    private double maxDistSq = Double.MAX_VALUE;
    private int maxCount;
    private double cutoffSq = Double.MAX_VALUE;
    private boolean active;

    private MovingPistons() {
    }

    void refresh(RedstoneSettings s, boolean enabled) {
        active = enabled && (s.pistonDistance < 68 || s.maxMovingPistons > 0);
        maxDistSq = s.pistonDistance >= 68 ? Double.MAX_VALUE : (double) s.pistonDistance * s.pistonDistance;
        maxCount = s.maxMovingPistons;
    }

    @Override
    public void beginFrame(Vec3 camera) {
        int limit = maxCount;
        double cut = Double.MAX_VALUE;
        if (limit > 0) {
            int sum = 0;
            for (int b = 0; b < BUCKETS; b++) {
                sum += histogram[b];
                if (sum > limit) {
                    cut = (double) b * b; // everything from this bucket on is cut
                    break;
                }
            }
        }
        cutoffSq = cut;
        Arrays.fill(histogram, 0);
    }

    @Override
    public boolean skip(BlockEntity blockEntity, double distSq) {
        if (!active || !(blockEntity instanceof PistonMovingBlockEntity)) {
            return false;
        }
        if (distSq > maxDistSq) {
            return true;
        }
        int b = (int) Math.sqrt(distSq);
        histogram[b < BUCKETS ? b : BUCKETS - 1]++;
        return distSq >= cutoffSq;
    }
}
