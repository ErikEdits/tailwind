package com.erikedits.tailwind.detail;

import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.EntityType;

/**
 * Entity shadows (the round dark blobs under mobs and items).
 *
 * Vanilla builds every shadow at extract time: it looks at up to 2x2x2 blocks under the entity (chunk lookup,
 * block state, light level, collision shape) and makes one piece per block, every frame, for every entity
 * closer than 16 blocks. Tailwind ends shadows earlier (they fade out over the last quarter of the distance,
 * so nothing pops), uses a separate, shorter distance for dropped items and XP orbs, and can cap the number of
 * shadows per frame (nearest first). A skipped shadow costs nothing: the block scan is not done at all.
 */
public final class Shadows {
    static final Stats.Counter SKIPPED = Stats.counter("detail.shadows_skipped");
    static final Stats.Counter DRAWN = Stats.counter("detail.shadows_drawn");
    static final FrameBudget BUDGET = new FrameBudget();

    private Shadows() {
    }

    private static boolean isItem(EntityRenderState state) {
        EntityType<?> t = state.entityType;
        return t == EntityType.ITEM || t == EntityType.EXPERIENCE_ORB;
    }

    /** True = do not build the shadow of this entity in this frame. Called before vanilla's shadow scan. */
    public static boolean skip(EntityRenderState state) {
        if (!DetailState.shadowsActive) {
            return false;
        }
        double d = state.distanceToCameraSq;
        if (d >= 256.0) {
            return false; // vanilla makes no shadow from 16 blocks on anyway, nothing to save or count
        }
        double cap = isItem(state) ? DetailState.itemShadowSq : DetailState.shadowSq;
        if (d >= cap || !BUDGET.admit(d)) {
            SKIPPED.inc();
            return true;
        }
        DRAWN.inc();
        return false;
    }

    /**
     * Fade factor for the shadow strength: 1 up to three quarters of the shadow distance, then down to 0 at the
     * shadow distance. Vanilla's own fade (to 0 at 16 blocks) still applies on top.
     */
    public static float fade(EntityRenderState state) {
        if (!DetailState.shadowsActive) {
            return 1.0F;
        }
        double d = state.distanceToCameraSq;
        boolean item = isItem(state);
        double cap = item ? DetailState.itemShadowSq : DetailState.shadowSq;
        double start = item ? DetailState.itemShadowFadeStartSq : DetailState.shadowFadeStartSq;
        if (d <= start || cap == DetailState.NEVER) {
            return 1.0F;
        }
        return (float) Math.max(0.0, (cap - d) / (cap - start));
    }

    static void endFrame() {
        BUDGET.setLimit(DetailState.shadowsActive ? DetailState.maxShadows : 0);
        BUDGET.endFrame();
    }
}
