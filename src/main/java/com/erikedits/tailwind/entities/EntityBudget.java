package com.erikedits.tailwind.entities;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.EntitySettings;
import com.erikedits.tailwind.core.EntityGate;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * Entity budget: at most N entities are drawn per frame, the nearest ones.
 *
 * No sorting: every entity that reaches this filter (vanilla would draw it and the cheaper filters kept it) is
 * counted into a 1-block distance histogram. At the start of the next frame the histogram gives the distance
 * within which N entities fit, and entities beyond that distance are skipped. The cut distance only moves when
 * the count at the current cut is clearly off (hysteresis), so entities at the edge do not blink.
 *
 * Adaptive mode: once per second the measured FPS is compared with the target. Below the target the number of
 * drawn entities is lowered step by step (never below adaptiveMinPercent), above the target plus a margin it is
 * raised again. With budget 0 the adaptive mode works on the number of entities that would be drawn.
 */
final class EntityBudget implements EntityGate.Filter {
    static final Stats.Counter LIMIT = Stats.gauge("entities.budget_limit");
    static final Stats.Counter CUT = Stats.gauge("entities.budget_cut_blocks");

    private static final int BUCKETS = 512;
    private static final double NO_CUT = Double.MAX_VALUE;

    private final Minecraft mc = Minecraft.getInstance();
    private final int[] hist = new int[BUCKETS];
    private int counted;
    private int cutBlocks = -1; // -1 = no cut
    private double cutSq = NO_CUT;
    private boolean limiting;
    private boolean counting;
    /** Adaptive scale, 1 = full budget. */
    private double scale = 1.0;
    private long lastAdaptNanos = System.nanoTime();
    private int lastEligible;

    @Override
    public void beginFrame(Vec3 camera) {
        EntitySettings s = Config.get().entities;
        int eligible = counted;
        lastEligible = eligible;
        adapt(s, eligible);
        int limit = limit(s, eligible);
        boolean wasLimiting = limiting;
        limiting = limit > 0;
        counting = limiting || s.adaptive; // the adaptive mode needs the count even while it does not limit
        if (limiting) {
            if (wasLimiting) {
                updateCut(limit, eligible);
            }
        } else {
            cutBlocks = -1;
        }
        if (counted > 0) {
            Arrays.fill(hist, 0);
        }
        counted = 0;
        cutSq = cutBlocks < 0 ? NO_CUT : (double) cutBlocks * cutBlocks;
        LIMIT.set(limit);
        CUT.set(cutBlocks < 0 ? 0 : cutBlocks);
    }

    @Override
    public boolean skip(Entity entity, double distSq) {
        if (!counting) {
            return false;
        }
        int b = (int) Math.sqrt(distSq);
        hist[b < BUCKETS ? b : BUCKETS - 1]++;
        counted++;
        return distSq >= cutSq && !Kind.keepVisible(entity);
    }

    /** Effective budget this frame, 0 = no limit. */
    private int limit(EntitySettings s, int eligible) {
        if (!s.adaptive) {
            scale = 1.0;
            return s.budget;
        }
        int base = s.budget > 0 ? s.budget : eligible;
        if (scale >= 0.999) {
            return s.budget;
        }
        int min = Math.max(50, (int) (base * s.adaptiveMinPercent / 100.0));
        return Math.max(min, (int) (base * scale));
    }

    private void updateCut(int limit, int eligible) {
        if (eligible <= limit) {
            // everything fits; drop the cut only when clearly below the limit (or no cut yet)
            if (cutBlocks < 0 || eligible <= limit * 0.9) {
                cutBlocks = -1;
            }
            return;
        }
        if (cutBlocks >= 0) {
            int drawn = countBelow(cutBlocks);
            if (drawn <= limit && drawn >= limit * 0.85) {
                return; // close enough, keep the cut where it is
            }
        }
        // smallest distance d with (entities nearer than d) <= limit < (entities nearer than d + 1)
        int sum = 0;
        int d = 0;
        while (d < BUCKETS && sum + hist[d] <= limit) {
            sum += hist[d];
            d++;
        }
        cutBlocks = Math.max(d, 1);
    }

    private int countBelow(int blocks) {
        int sum = 0;
        for (int i = 0, n = Math.min(blocks, BUCKETS); i < n; i++) {
            sum += hist[i];
        }
        return sum;
    }

    /** Once per second: lower or raise the adaptive scale from the measured FPS. */
    private void adapt(EntitySettings s, int eligible) {
        if (!s.adaptive) {
            return;
        }
        long now = System.nanoTime();
        if (now - lastAdaptNanos < 1_000_000_000L) {
            return;
        }
        lastAdaptNanos = now;
        int fps = Stats.fps();
        double target = s.adaptiveTargetFps;
        int frameLimit = mc.getFramerateLimitTracker().getFramerateLimit();
        if (frameLimit < 260) {
            target = Math.min(target, frameLimit * 0.9); // a frame limit (also the AFK limit) is not a slow game
        }
        if (mc.options.enableVsync().get()) {
            target = Math.min(target, mc.getWindow().getRefreshRate() * 0.9);
        }
        if (mc.screen != null || mc.isPaused() || !mc.isWindowActive()) {
            return; // menus and an unfocused window say nothing about the entity load
        }
        int base = s.budget > 0 ? Math.min(s.budget, eligible) : eligible;
        if (fps < target * 0.95 && base > 50) {
            scale = Math.max(s.adaptiveMinPercent / 100.0, scale * 0.85);
        } else if (fps > target * 1.15 || base <= 50) {
            scale = Math.min(1.0, scale * 1.08);
        }
    }

    double scale() {
        return scale;
    }

    int lastEligible() {
        return lastEligible;
    }
}
