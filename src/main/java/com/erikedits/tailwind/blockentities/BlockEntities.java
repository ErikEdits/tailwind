package com.erikedits.tailwind.blockentities;

import com.erikedits.tailwind.config.BlockEntitySettings;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.core.BlockEntityGate;
import net.minecraft.client.renderer.culling.Frustum;

/**
 * Start-up of the "blockentities" area. Called once from Tailwind on client start.
 *
 * Features:
 *  - distance limits per kind of block entity (BeDistanceFilter, block entity gate),
 *  - per block entity frustum check (BeFrustumFilter, block entity gate),
 *  - sign text level of detail (SignTextLod + AbstractSignRendererMixin).
 */
public final class BlockEntities {
    /** Vanilla draws block entities up to 64 blocks away; a setting of 64 or more means "no extra limit". */
    static final int VANILLA_DISTANCE = 64;

    private BlockEntities() {
    }

    public static void init() {
        BlockEntityGate.register("blockentities.distance_skipped", BlockEntityGate.ORDER_DISTANCE, new BeDistanceFilter());
        BlockEntityGate.register("blockentities.frustum_skipped", BlockEntityGate.ORDER_DISTANCE + 10, new BeFrustumFilter());
        Config.onChange(cfg -> apply(cfg.blockEntities));
    }

    /** Render thread, once per frame, from LevelRendererFrustumMixin. */
    public static void setFrustum(Frustum frustum) {
        BeFrustumFilter.setFrustum(frustum);
    }

    private static void apply(BlockEntitySettings s) {
        double[] max = BeDistanceFilter.MAX_SQ;
        max[BeKind.NONE] = Double.POSITIVE_INFINITY;
        max[BeKind.STORAGE] = sq(s.storageDistance);
        max[BeKind.SIGN] = sq(s.signDistance);
        max[BeKind.BANNER] = sq(s.bannerDistance);
        max[BeKind.HEAD] = sq(s.headDistance);
        max[BeKind.BED] = sq(s.bedDistance);
        max[BeKind.SPAWNER] = sq(s.spawnerDistance);
        max[BeKind.DECORATION] = sq(s.decorationDistance);
        max[BeKind.CONDUIT] = sq(s.conduitDistance);
        BeFrustumFilter.enabled = s.frustumCulling;
        SignTextLod.textDistSq = sq(s.signTextDistance);
        SignTextLod.active = true;
    }

    private static double sq(int blocks) {
        return blocks >= VANILLA_DISTANCE ? Double.POSITIVE_INFINITY : (double) blocks * blocks;
    }
}
