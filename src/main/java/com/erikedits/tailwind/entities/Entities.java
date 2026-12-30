package com.erikedits.tailwind.entities;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.core.EntityGate;
import com.erikedits.tailwind.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Start-up of the "entities" area. Called once from Tailwind on client start.
 *
 * Filters on the entity gate, cheapest first:
 *   entities.distance   per-category render distance (DistanceLimits)
 *   entities.crowd      piles of identical mobs per cell (CrowdLimiter, decided per client tick)
 *   entities.budget     at most N entities per frame, nearest first, optional adaptive mode (EntityBudget)
 *   entities.occlusion  hidden behind solid blocks, only without EntityCulling (OcclusionCulling)
 * plus the client tick throttle for far mobs that are not drawn (TickThrottle, via ClientLevelMixin).
 */
public final class Entities {
    private static final CrowdLimiter CROWD = new CrowdLimiter();
    private static OcclusionCulling occlusion;

    private Entities() {
    }

    public static void init() {
        EntityGate.register("entities.distance", EntityGate.ORDER_DISTANCE, new DistanceLimits());
        EntityGate.register("entities.crowd", EntityGate.ORDER_CROWD, CROWD);
        EntityGate.register("entities.budget", EntityGate.ORDER_BUDGET, new EntityBudget());
        if (Compat.ENTITY_CULLING) {
            Tailwind.LOG.info("Tailwind: EntityCulling found, its occlusion culling is used instead of Tailwind's own");
        } else {
            occlusion = new OcclusionCulling();
            EntityGate.register("entities.occlusion", EntityGate.ORDER_OCCLUSION, occlusion);
        }
        Hooks.onClientTick(CROWD::tick);
        Hooks.onLevelChange(level -> {
            CROWD.reset();
            if (occlusion != null) {
                occlusion.reset();
            }
        });
    }

    /** True when the crowd limiter hides this entity at the moment (for tests and debugging). */
    public static boolean crowdHidden(net.minecraft.world.entity.Entity entity) {
        return CROWD.hidden(entity);
    }

    /** A block changed between opaque and not opaque (ClientLevelMixin). */
    public static void opaqueBlockChanged(BlockPos pos) {
        OcclusionCulling o = occlusion;
        if (o == null || !Config.enabled()) {
            return;
        }
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        double range = Config.get().entities.occlusionMaxDistance + 16;
        if (pos.distToCenterSqr(cam) <= range * range) {
            o.blockChanged();
        }
    }
}
