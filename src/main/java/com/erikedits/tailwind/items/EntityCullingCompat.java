package com.erikedits.tailwind.items;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.compat.Compat;
import net.minecraft.world.entity.Entity;

/**
 * EntityCulling hides entities behind walls (after the entity gate). Items it hides anyway must not use up
 * the per-block or per-frame item limits, or a pile behind a wall could hide the visible items next to it.
 */
final class EntityCullingCompat {
    private static final boolean OK = Compat.ENTITY_CULLING && check();

    private EntityCullingCompat() {
    }

    /** True when EntityCulling will not draw this entity in this frame. */
    static boolean culled(Entity entity) {
        return OK && Inner.culled(entity);
    }

    private static boolean check() {
        try {
            Class<?> c = Class.forName("dev.tr7zw.entityculling.access.Cullable");
            c.getMethod("isCulled");
            c.getMethod("isForcedVisible");
            return true;
        } catch (Throwable t) {
            Tailwind.LOG.info("Tailwind: EntityCulling found, but not its Cullable interface; item limits do not ask it");
            return false;
        }
    }

    private static final class Inner {
        static boolean culled(Entity entity) {
            return entity instanceof dev.tr7zw.entityculling.access.Cullable c && c.isCulled() && !c.isForcedVisible();
        }
    }
}
