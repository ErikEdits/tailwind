package com.erikedits.tailwind.blockentities;

import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.core.BlockEntityGate;
import com.erikedits.tailwind.mixin.blockentities.FrustumAccessor;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Per block entity view frustum check. Vanilla and Sodium only check whole sections, so a section at the edge
 * of the screen draws all its chests and signs, also those that are off-screen. The box checked is the block
 * grown by one block on every side (two up and down for banners), so nothing that reaches out of its block
 * is cut. Kinds that draw far outside their block (beacon beams, end gateways, structure blocks, modded ones)
 * are never touched.
 *
 * Off when EntityCulling is installed (it already does this) and while an Iris shader pack is on (block
 * entities behind the camera still throw shadows into view).
 */
final class BeFrustumFilter implements BlockEntityGate.Filter {
    static volatile boolean enabled = true;

    /** The culling frustum of the frame being drawn, set by LevelRendererFrustumMixin. */
    private static @Nullable Frustum frustum;
    private @Nullable FrustumAccessor active;

    static void setFrustum(Frustum f) {
        frustum = f;
    }

    @Override
    public void beginFrame(Vec3 camera) {
        Frustum f = frustum;
        active = enabled && f != null && !Compat.ENTITY_CULLING && !IrisShaders.inUse() ? (FrustumAccessor) f : null;
    }

    @Override
    public boolean skip(BlockEntity blockEntity, double distSq) {
        FrustumAccessor f = active;
        if (f == null) {
            return false;
        }
        int kind = BeKind.of(blockEntity.getType());
        if (kind == BeKind.NONE) {
            return false;
        }
        BlockPos p = blockEntity.getBlockPos();
        double x = p.getX();
        double y = p.getY();
        double z = p.getZ();
        double down = kind == BeKind.BANNER ? 2.0 : 1.0;
        double up = kind == BeKind.BANNER ? 3.0 : 2.0;
        int r = f.tailwind$cubeInFrustum(x - 1.0, y - down, z - 1.0, x + 2.0, y + up, z + 2.0);
        return r != -2 && r != -1;
    }
}
