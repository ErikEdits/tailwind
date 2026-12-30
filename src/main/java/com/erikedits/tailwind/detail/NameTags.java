package com.erikedits.tailwind.detail;

import com.erikedits.tailwind.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Name tags of entities (mobs with a visible custom name, armor stands with names, other players).
 *
 * Decided at extract time, before vanilla asks the entity for its display name: a skipped tag costs nothing
 * (no team/visibility checks, no display name component with hover event, no text layout, no glyph quads for
 * the two text passes). Players have their own distance (vanilla by default).
 */
public final class NameTags {
    static final Stats.Counter SKIPPED = Stats.counter("detail.nametags_skipped");
    static final Stats.Counter DRAWN = Stats.counter("detail.nametags_drawn");
    static final FrameBudget BUDGET = new FrameBudget();

    private NameTags() {
    }

    /** True = no name tag, without asking vanilla (the entity is beyond the name tag distance). */
    public static boolean tooFar(Entity entity, double distSq) {
        if (!DetailState.nameTagsActive) {
            return false;
        }
        double cap = entity instanceof Player ? DetailState.playerNameTagSq : DetailState.nameTagSq;
        if (distSq >= cap && distSq < 4096.0) {
            // only entities that could have a tag at all are worth asking about (vanilla stops at 64 blocks)
            if (entity.shouldShowName() || entity instanceof Player) {
                SKIPPED.inc();
            }
            return true;
        }
        return false;
    }

    /** Called after vanilla said "show the tag": false = over the per-frame budget (nearest win). */
    public static boolean admit(double distSq) {
        if (!DetailState.nameTagsActive) {
            return true;
        }
        if (BUDGET.admit(distSq)) {
            DRAWN.inc();
            return true;
        }
        SKIPPED.inc();
        return false;
    }

    /**
     * For name tags that bypass the normal extract (EntityCulling makes tag-only states for mobs hidden behind
     * walls): true = drop this tag at submit time.
     */
    public static boolean dropLateTag(boolean player, double distSq) {
        if (!DetailState.nameTagsActive) {
            return false;
        }
        double cap = player ? DetailState.playerNameTagSq : DetailState.nameTagSq;
        if (distSq >= cap || !BUDGET.admit(distSq)) {
            SKIPPED.inc();
            return true;
        }
        DRAWN.inc();
        return false;
    }

    static void endFrame() {
        BUDGET.setLimit(DetailState.nameTagsActive ? DetailState.maxNameTags : 0);
        BUDGET.endFrame();
    }
}
