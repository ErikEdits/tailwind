package com.erikedits.tailwind.entities;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Walks the block grid along a straight line (Amanatides-Woo) and reports whether a solid, opaque full block
 * (BlockState.isSolidRender: stone, dirt, planks ...; not glass, leaves, slabs, fences) is in the way.
 *
 * The chunk section of the last block is kept, so most steps cost one palette read. Missing chunks and
 * sections count as air (never hides anything wrongly). Render thread only; call {@link #begin} once per frame.
 */
final class VoxelRay {
    private static final double END = 1.0 - 1e-6;
    private static final int MAX_STEPS = 1024;

    private ClientLevel level;
    private int secX = Integer.MIN_VALUE, secY, secZ;
    private @Nullable LevelChunkSection section;
    /** Blocks checked since {@link #begin}. */
    int steps;

    void begin(ClientLevel level) {
        this.level = level;
        secX = Integer.MIN_VALUE;
        section = null;
        steps = 0;
    }

    void end() {
        level = null;
        section = null;
    }

    /**
     * True when nothing opaque is between the two points. The block holding the start point is not checked
     * (camera inside a block), the end point lies on a block corner and only the blocks before it count.
     */
    boolean clear(double ox, double oy, double oz, double tx, double ty, double tz) {
        double dx = tx - ox, dy = ty - oy, dz = tz - oz;
        int x = floor(ox), y = floor(oy), z = floor(oz);
        int stepX = dx > 0 ? 1 : dx < 0 ? -1 : 0;
        int stepY = dy > 0 ? 1 : dy < 0 ? -1 : 0;
        int stepZ = dz > 0 ? 1 : dz < 0 ? -1 : 0;
        double tDeltaX = stepX != 0 ? 1.0 / Math.abs(dx) : Double.MAX_VALUE;
        double tDeltaY = stepY != 0 ? 1.0 / Math.abs(dy) : Double.MAX_VALUE;
        double tDeltaZ = stepZ != 0 ? 1.0 / Math.abs(dz) : Double.MAX_VALUE;
        double tMaxX = stepX > 0 ? (x + 1 - ox) * tDeltaX : stepX < 0 ? (ox - x) * tDeltaX : Double.MAX_VALUE;
        double tMaxY = stepY > 0 ? (y + 1 - oy) * tDeltaY : stepY < 0 ? (oy - y) * tDeltaY : Double.MAX_VALUE;
        double tMaxZ = stepZ > 0 ? (z + 1 - oz) * tDeltaZ : stepZ < 0 ? (oz - z) * tDeltaZ : Double.MAX_VALUE;
        for (int i = 0; i < MAX_STEPS; i++) {
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    if (tMaxX >= END) {
                        return true;
                    }
                    x += stepX;
                    tMaxX += tDeltaX;
                } else {
                    if (tMaxZ >= END) {
                        return true;
                    }
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            } else if (tMaxY < tMaxZ) {
                if (tMaxY >= END) {
                    return true;
                }
                y += stepY;
                tMaxY += tDeltaY;
            } else {
                if (tMaxZ >= END) {
                    return true;
                }
                z += stepZ;
                tMaxZ += tDeltaZ;
            }
            if (opaque(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    /** True for a solid, opaque full block. */
    boolean opaque(int x, int y, int z) {
        steps++;
        int sx = x >> 4, sy = y >> 4, sz = z >> 4;
        if (sx != secX || sy != secY || sz != secZ) {
            secX = sx;
            secY = sy;
            secZ = sz;
            section = null;
            LevelChunk chunk = level.getChunkSource().getChunk(sx, sz, ChunkStatus.FULL, false);
            if (chunk != null) {
                int idx = chunk.getSectionIndexFromSectionY(sy);
                if (idx >= 0 && idx < chunk.getSectionsCount()) {
                    LevelChunkSection s = chunk.getSection(idx);
                    if (!s.hasOnlyAir()) {
                        section = s;
                    }
                }
            }
        }
        LevelChunkSection s = section;
        return s != null && s.getBlockState(x & 15, y & 15, z & 15).isSolidRender();
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}
