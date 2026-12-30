package com.erikedits.tailwind.entities;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.EntitySettings;
import com.erikedits.tailwind.config.TailwindConfig;
import com.erikedits.tailwind.core.EntityGate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Per-category maximum render distance on top of vanilla's own entity distance (which only ever gets shorter).
 *
 * Cost per entity and frame: one cached byte, one array read, one compare. Only for entities beyond the limit
 * the size factor and the keep-visible rules are checked. Big entities (ghasts, ...) get the limit times their
 * size (up to 4x), like vanilla scales its own distance with the bounding box.
 */
final class DistanceLimits implements EntityGate.Filter {
    /** Squared limit per Kind, 0 = no limit. */
    private final double[] limitSq = new double[Kind.COUNT];
    private boolean active;

    @Override
    public void beginFrame(Vec3 camera) {
        // re-read every frame: settings may be flipped live without a save (benchmark), and it is only a few fields
        configure(Config.get());
    }

    void configure(TailwindConfig cfg) {
        EntitySettings s = cfg.entities;
        java.util.Arrays.fill(limitSq, 0);
        set(Kind.HOSTILE, s.hostileDistance);
        set(Kind.PASSIVE, s.passiveDistance);
        set(Kind.VILLAGER, s.villagerDistance);
        set(Kind.GOLEM, s.golemDistance);
        set(Kind.WATER, s.waterDistance);
        set(Kind.AMBIENT, s.ambientDistance);
        set(Kind.PROJECTILE, s.projectileDistance);
        set(Kind.VEHICLE, s.vehicleDistance);
        set(Kind.ARMOR_STAND, s.armorStandDistance);
        set(Kind.HANGING, s.hangingDistance);
        set(Kind.OTHER, s.otherDistance);
        set(Kind.PLAYER, s.playerDistance);
        boolean any = false;
        for (double d : limitSq) {
            any |= d > 0;
        }
        active = s.distanceLimits && any;
    }

    private void set(int kind, int blocks) {
        limitSq[kind] = blocks > 0 ? (double) blocks * blocks : 0;
    }

    @Override
    public boolean skip(Entity entity, double distSq) {
        if (!active) {
            return false;
        }
        double lim = limitSq[Kind.of(entity)];
        if (lim == 0 || distSq <= lim) {
            return false;
        }
        AABB box = entity.getBoundingBox();
        double size = (box.getXsize() + box.getYsize() + box.getZsize()) / 3.0;
        if (size > 1.0) {
            double f = Math.min(size, 4.0);
            if (distSq <= lim * f * f) {
                return false;
            }
        }
        return !Kind.keepVisible(entity);
    }
}
