package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.config.RedstoneSettings;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.core.BlockPos;

/**
 * Redstone particles (powered dust, lit redstone torches, powered repeaters, powered levers): decided where the
 * block's animateTick spawns them, so a skipped particle costs nothing at all (no particle object, no option object).
 */
public final class RedstoneParticles {
    public static final Stats.Counter SKIPPED = Stats.counter("redstone.particles_skipped");

    private static boolean active;
    private static int percent = 100;
    private static double maxDistSq = Double.MAX_VALUE;
    private static long seed = 0x9E3779B97F4A7C15L;

    private RedstoneParticles() {
    }

    static void refresh(RedstoneSettings s, boolean enabled) {
        percent = s.particlePercent;
        maxDistSq = s.particleDistance >= 32 ? Double.MAX_VALUE : (double) s.particleDistance * s.particleDistance;
        active = enabled && (percent < 100 || s.particleDistance < 32);
    }

    /** True = do not spawn the particles of this block in this animate tick. */
    public static boolean skip(BlockPos pos) {
        if (!active) {
            return false;
        }
        boolean skip;
        if (percent <= 0) {
            skip = true;
        } else {
            double dx = pos.getX() + 0.5 - RebuildThrottle.camX;
            double dy = pos.getY() + 0.5 - RebuildThrottle.camY;
            double dz = pos.getZ() + 0.5 - RebuildThrottle.camZ;
            if (dx * dx + dy * dy + dz * dz > maxDistSq) {
                skip = true;
            } else if (percent >= 100) {
                skip = false;
            } else {
                // xorshift: cheap and does not touch the game's random sequence
                long x = seed;
                x ^= x << 13;
                x ^= x >>> 7;
                x ^= x << 17;
                seed = x;
                skip = (int) ((x >>> 33) % 100) >= percent;
            }
        }
        if (skip) {
            SKIPPED.inc();
        }
        return skip;
    }
}
