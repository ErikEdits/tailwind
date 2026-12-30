package com.erikedits.tailwind.particles;

import com.erikedits.tailwind.stats.Stats;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Exact shortcut for particle collisions ({@code Particle.move -> Entity.collideBoundingBox}).
 *
 * A particle collides only with blocks (no entity, no world border). Vanilla walks every block around the moved
 * box ({@code BlockCollisions}) and keeps those whose collision shape touches it. This class does the same walk
 * with the same rules, but without building shapes, iterators and lists, and answers only "is there nothing to
 * collide with?". If so the movement is returned unchanged, which is exactly what vanilla returns for an empty
 * collider list. In every other case vanilla (or Lithium) runs as before.
 *
 * Rules of {@code BlockCollisions} that are mirrored (cursor over the box grown by one block, "type" = how many
 * coordinates lie on that outer layer):
 *  - type 0 (blocks the box is in): need an empty collision shape. Only states with a fixed shape are trusted
 *    (no dynamic shape, nothing reaching out of the block); for those the shape does not depend on position or
 *    context, so the cached one is the one vanilla would get.
 *  - type 1 (face neighbours): vanilla only looks at blocks with a large collision shape (fences, walls ...).
 *  - type 2 (edge neighbours): vanilla only looks at moving pistons.
 *  - type 3 (corners): never looked at.
 *
 * The answer is cached per block the box is in, and kept until a block within one block of it changes
 * (LevelChunk.setBlockState on the client) or a chunk arrives (all forgotten); a stale "blocked" would only mean
 * the normal vanilla search, a stale "free" cannot happen. Bubbles and smoke of a whole farm share a few thousand
 * blocks that rarely change. Render thread only.
 */
public final class ParticleCollisions {
    static final Stats.Counter SKIPPED = Stats.counter("particles.collisions_skipped");

    private static final byte FREE = 1;
    private static final byte BLOCKED = 2;
    private static final int MAX_CACHED = 262_144;
    private static final Long2ByteOpenHashMap CACHE = new Long2ByteOpenHashMap();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    static boolean enabled = true;

    private ParticleCollisions() {
    }

    /** A block of the client world changes (LevelChunk.setBlockState): forget the blocks whose answer used it. */
    public static void blockChanged(BlockPos pos) {
        if (CACHE.isEmpty()) {
            return;
        }
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    CACHE.remove(BlockPos.asLong(x + dx, y + dy, z + dz));
                }
            }
        }
    }

    /** A chunk arrived or the world changed: forget everything. */
    public static void clearAll() {
        if (!CACHE.isEmpty()) {
            CACHE.clear();
            CACHE.trim(1024);
        }
    }

    public static boolean on() {
        return enabled && ParticleLimiter.on();
    }

    /**
     * True when a particle box moved by (dx, dy, dz) has nothing to collide with, i.e. vanilla's
     * {@code Entity.collideBoundingBox(null, movement, box, level, List.of())} returns the movement unchanged.
     */
    public static boolean free(Level level, AABB box, double dx, double dy, double dz) {
        // box.expandTowards(dx, dy, dz) without the new AABB
        double minX = dx < 0.0 ? box.minX + dx : box.minX;
        double maxX = dx > 0.0 ? box.maxX + dx : box.maxX;
        double minY = dy < 0.0 ? box.minY + dy : box.minY;
        double maxY = dy > 0.0 ? box.maxY + dy : box.maxY;
        double minZ = dz < 0.0 ? box.minZ + dz : box.minZ;
        double maxZ = dz > 0.0 ? box.maxZ + dz : box.maxZ;
        int x0 = Mth.floor(minX - 1.0E-7);
        int x1 = Mth.floor(maxX + 1.0E-7);
        int y0 = Mth.floor(minY - 1.0E-7);
        int y1 = Mth.floor(maxY + 1.0E-7);
        int z0 = Mth.floor(minZ - 1.0E-7);
        int z1 = Mth.floor(maxZ + 1.0E-7);
        boolean free;
        if (x0 == x1 && y0 == y1 && z0 == z1) {
            long key = BlockPos.asLong(x0, y0, z0);
            byte cached = CACHE.get(key);
            if (cached == 0) {
                free = walk(level, x0, x1, y0, y1, z0, z1);
                if (CACHE.size() >= MAX_CACHED) {
                    CACHE.clear();
                }
                CACHE.put(key, free ? FREE : BLOCKED);
            } else {
                free = cached == FREE;
            }
        } else {
            free = walk(level, x0, x1, y0, y1, z0, z1);
        }
        if (free) {
            SKIPPED.inc();
        }
        return free;
    }

    private static boolean walk(Level level, int x0, int x1, int y0, int y1, int z0, int z1) {
        BlockPos.MutableBlockPos pos = POS;
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            int tx = x < x0 || x > x1 ? 1 : 0;
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                int txz = tx + (z < z0 || z > z1 ? 1 : 0);
                for (int y = y0 - 1; y <= y1 + 1; y++) {
                    int type = txz + (y < y0 || y > y1 ? 1 : 0);
                    if (type == 3) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (type == 0) {
                        // hasLargeCollisionShape() is also true for dynamic shapes (no shape cache)
                        if (state.hasLargeCollisionShape() || !state.getCollisionShape(level, pos).isEmpty()) {
                            return false;
                        }
                    } else if (type == 1) {
                        if (state.hasLargeCollisionShape()) {
                            return false;
                        }
                    } else if (state.is(Blocks.MOVING_PISTON)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
