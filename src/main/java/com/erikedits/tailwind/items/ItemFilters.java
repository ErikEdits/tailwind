package com.erikedits.tailwind.items;

import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.core.EntityGate;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The item area's entity gate filters (EntityGate decides "do not draw this entity in this frame").
 *
 *  - items.distance  dropped items, XP orbs and display entities beyond their distance cap
 *  - items.clump     more than N dropped items of one kind (or N XP orbs) in one block cell
 *  - items.budget    more than N dropped items in the frame: only the nearest N are drawn
 *
 * Within {@link ItemView#FULL_DETAIL} blocks nothing is skipped. Render thread only, no allocation.
 */
final class ItemFilters {
    private ItemFilters() {
    }

    /** Distance caps (asked first: cheapest). Also refreshes the per-frame settings. */
    static final EntityGate.Filter DISTANCE = new EntityGate.Filter() {
        @Override
        public void beginFrame(Vec3 camera) {
            ItemView.refresh();
        }

        @Override
        public boolean skip(Entity entity, double distSq) {
            if (entity instanceof ItemEntity) {
                return distSq > ItemView.dropSq;
            }
            if (entity instanceof ExperienceOrb) {
                return distSq > ItemView.orbSq;
            }
            if (entity instanceof Display) {
                if (entity instanceof Display.TextDisplay) {
                    return distSq > ItemView.textDisplaySq;
                }
                if (entity instanceof Display.ItemDisplay) {
                    return distSq > ItemView.itemDisplaySq;
                }
                if (entity instanceof Display.BlockDisplay) {
                    return distSq > ItemView.blockDisplaySq;
                }
            }
            return false;
        }
    };

    /**
     * Same kind in the same block: the first N in the world's entity order (which is the order the client got
     * them, stable from frame to frame) are drawn, the rest of the pile is not. A pile looks the same.
     */
    static final EntityGate.Filter CLUMP = new EntityGate.Filter() {
        private static final int ORB_KIND = 0x5EED_0B;
        private final CellCounter cells = new CellCounter(4096);

        @Override
        public void beginFrame(Vec3 camera) {
            cells.nextFrame();
        }

        @Override
        public boolean skip(Entity entity, double distSq) {
            int limit;
            int kind;
            if (entity instanceof ItemEntity item) {
                limit = ItemView.clumpLimit;
                if (limit <= 0) {
                    return false;
                }
                kind = System.identityHashCode(item.getItem().getItem());
            } else if (entity instanceof ExperienceOrb) {
                limit = ItemView.orbClumpLimit;
                if (limit <= 0) {
                    return false;
                }
                kind = ORB_KIND;
            } else {
                return false;
            }
            if (EntityCullingCompat.culled(entity)) {
                return false;
            }
            int n = cells.increment(CellCounter.key(entity.getX(), entity.getY(), entity.getZ(), kind));
            if (n <= limit || distSq <= ItemView.FULL_DETAIL_SQ) {
                return false;
            }
            // closer piles keep twice as many, so they look as full as in vanilla
            return distSq > ItemView.CLUMP_NEAR_SQ || n > 2 * limit;
        }
    };

    /**
     * At most N dropped items per frame, nearest first. The cut-off distance comes from the previous frame
     * (k-th nearest candidate) and only moves when it changed by more than a block, so items at the edge do
     * not flicker.
     */
    static final EntityGate.Filter BUDGET = new EntityGate.Filter() {
        private float[] dists = new float[4096];
        private int n;
        private double cut = Double.MAX_VALUE;
        private double cutSq = Double.MAX_VALUE;

        @Override
        public void beginFrame(Vec3 camera) {
            int budget = ItemView.budget;
            if (budget <= 0 || n <= budget) {
                cut = Double.MAX_VALUE;
            } else {
                double kth = Math.sqrt(select(dists, n, budget - 1));
                if (cut == Double.MAX_VALUE || Math.abs(kth - cut) > 1.0) {
                    cut = kth;
                }
            }
            cutSq = cut == Double.MAX_VALUE ? Double.MAX_VALUE : Math.max(cut * cut, ItemView.FULL_DETAIL_SQ);
            n = 0;
        }

        @Override
        public boolean skip(Entity entity, double distSq) {
            if (ItemView.budget <= 0 || !(entity instanceof ItemEntity) || EntityCullingCompat.culled(entity)) {
                return false;
            }
            // vanilla drops entities in hidden sections only after the gate (Sodium already before it):
            // those must not use up the budget
            if (!Compat.SODIUM && !Minecraft.getInstance().levelRenderer.isSectionCompiledAndVisible(entity.blockPosition())) {
                return false;
            }
            if (n == dists.length) {
                dists = java.util.Arrays.copyOf(dists, n * 2);
            }
            dists[n++] = (float) distSq;
            return distSq > cutSq;
        }
    };

    /** k-th smallest value of a[0..n) (0-based), reorders a. */
    static float select(float[] a, int n, int k) {
        int lo = 0;
        int hi = n - 1;
        while (lo < hi) {
            float pivot = a[(lo + hi) >>> 1];
            int i = lo;
            int j = hi;
            while (i <= j) {
                while (a[i] < pivot) {
                    i++;
                }
                while (a[j] > pivot) {
                    j--;
                }
                if (i <= j) {
                    float t = a[i];
                    a[i] = a[j];
                    a[j] = t;
                    i++;
                    j--;
                }
            }
            if (k <= j) {
                hi = j;
            } else if (k >= i) {
                lo = i;
            } else {
                return a[k];
            }
        }
        return a[k];
    }

    static void register() {
        EntityGate.register("items.distance", EntityGate.ORDER_DISTANCE, DISTANCE);
        EntityGate.register("items.clump", EntityGate.ORDER_CROWD, CLUMP);
        EntityGate.register("items.budget", EntityGate.ORDER_BUDGET, BUDGET);
    }
}
