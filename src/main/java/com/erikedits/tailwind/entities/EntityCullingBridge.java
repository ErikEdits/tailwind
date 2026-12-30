package com.erikedits.tailwind.entities;

import dev.tr7zw.entityculling.EntityCullingModBase;
import dev.tr7zw.entityculling.versionless.EntityCullingVersionlessBase;

/** Reads EntityCulling's settings. Only loaded when EntityCulling is installed (see Compat.ENTITY_CULLING). */
final class EntityCullingBridge {
    private EntityCullingBridge() {
    }

    /** True when EntityCulling reduces the ticks of entities it does not draw (its "tick culling"). */
    static boolean tickCullingActive() {
        EntityCullingModBase ec = EntityCullingModBase.instance;
        return ec != null && ec.config != null && ec.config.tickCulling && !ec.config.skipEntityCulling
                && EntityCullingVersionlessBase.enabled;
    }
}
