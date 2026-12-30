package com.erikedits.tailwind.baked;

import net.minecraft.client.color.block.BlockColor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Per-side brightness of baked block entities: the block entity renderer lights its model with the two entity
 * light directions (light.glsl: 0.4 ambient + 0.6 * sum of max(0, dot(light, normal)), at most 1), terrain uses
 * fixed block shading instead (up 1.0, north/south 0.8, east/west 0.6, down 0.5). The baked quads are drawn
 * without block shading and get the entity value as tint, so a chest looks the same whether it is baked or drawn
 * by its renderer (no jump in brightness when a lid opens).
 *
 * Only the tint indices of baked quads are answered here; every other index goes to the block's previous colour
 * provider (or white), so particles and other models are not affected.
 */
public final class BakedTint implements BlockColor {
    /** Horizontal directions of turned faces (standing signs, hanging sign chains): 64 steps around Y. */
    private static final int TURNED = 64;
    static final int SLOTS = 6 + TURNED;
    /** [overworld/end, nether][slot] target brightness of the entity shader. */
    private static final float[][] ENTITY = new float[2][SLOTS];

    static {
        float[] l0 = norm(0.2f, 1.0f, -0.7f);
        float[] l1 = norm(-0.2f, 1.0f, 0.7f);
        float[] n1 = norm(-0.2f, -1.0f, 0.7f); // the nether's second light points down
        for (Direction d : Direction.values()) {
            ENTITY[0][d.ordinal()] = light(l0, l1, d.getStepX(), d.getStepY(), d.getStepZ());
            ENTITY[1][d.ordinal()] = light(l0, n1, d.getStepX(), d.getStepY(), d.getStepZ());
        }
        for (int k = 0; k < TURNED; k++) {
            double a = k * (2.0 * Math.PI / TURNED);
            float x = (float) Math.cos(a);
            float z = (float) Math.sin(a);
            ENTITY[0][6 + k] = light(l0, l1, x, 0f, z);
            ENTITY[1][6 + k] = light(l0, n1, x, 0f, z);
        }
    }

    /**
     * Light slot of a face normal: the side for axis-aligned faces, else one of 64 horizontal directions (faces
     * turned around Y like a standing sign at 22.5 degrees); other turned faces use the nearest side.
     */
    static int slot(Vector3fc n, Direction nearest) {
        float len = n.length();
        if (len < 1.0e-6f) {
            return nearest.ordinal();
        }
        float x = n.x() / len;
        float y = n.y() / len;
        float z = n.z() / len;
        if (Math.abs(x) > 0.999f || Math.abs(y) > 0.999f || Math.abs(z) > 0.999f || Math.abs(y) > 1.0e-3f) {
            return nearest.ordinal();
        }
        long k = Math.round(Math.atan2(z, x) / (2.0 * Math.PI) * TURNED);
        return 6 + (int) Math.floorMod(k, (long) TURNED);
    }

    private final @Nullable BlockColor previous;

    public BakedTint(@Nullable BlockColor previous) {
        this.previous = previous;
    }

    private static float[] norm(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }

    private static float light(float[] a, float[] b, float x, float y, float z) {
        float da = Math.max(0f, a[0] * x + a[1] * y + a[2] * z);
        float db = Math.max(0f, b[0] * x + b[1] * y + b[2] * z);
        return Math.min(1f, (da + db) * 0.6f + 0.4f);
    }

    /** Brightness factor for a slot, as a grey ARGB colour. base = what the terrain mesher multiplies in (unshaded). */
    static int grey(int slot, float base) {
        boolean nether = base < 0.95f; // unshaded terrain is 0.9 in the nether, 1.0 elsewhere
        float f = ENTITY[nether ? 1 : 0][slot] / base;
        int c = Math.round(Math.max(0f, Math.min(1f, f)) * 255f);
        return 0xFF000000 | c << 16 | c << 8 | c;
    }

    @Override
    public int getColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        int slot = tintIndex - BakedGeometry.TINT_BASE;
        if (slot >= 0 && slot < SLOTS) {
            // unshaded quads: the same for every side (0.9 in the nether, else 1)
            return grey(slot, level != null ? level.getShade(Direction.UP, false) : 1f);
        }
        return previous != null ? previous.getColor(state, level, pos, tintIndex) : -1;
    }
}
