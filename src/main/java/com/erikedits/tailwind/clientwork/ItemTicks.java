package com.erikedits.tailwind.clientwork;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.entities.EntityData;
import com.erikedits.tailwind.stats.Stats;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Client ticking of dropped items (the client's own copy only; the server is untouched).
 *
 * Light ticks: every client tick vanilla runs the full item physics on the client too (two fluid scans, gravity,
 * block and entity collisions, block effects, friction). That is only a guess of the next position: the server
 * sends the real one. For an item in water the server marks the item for sync every tick and sends every move
 * bigger than 1/400 of a block; an item lying still on the ground does not move, and when it starts moving the
 * server sends that at once (on-ground change). For such items that are not drawn the guess is useless, so they
 * only count their age and pickup delay (what vanilla's tick does besides moving). Their position still comes from
 * the server packets. As soon as an item is drawn again it gets the full vanilla tick. Falling or flying items
 * (the server sends those only every 20 ticks) always keep the full tick.
 *
 * Empty collision searches: when an entity moves, vanilla searches all entities around it for something it could
 * bump into. For anything that does not change canCollideWith only entities whose class overrides
 * canBeCollidedWith count (boats, shulkers, happy ghasts, modded ones). The client level counts those; with none
 * there the search can only find nothing and is skipped (mixin.clientwork.tick.no_lithium, Lithium has its own).
 *
 * Light sources (LambDynamicLights): see mixin.clientwork.compat_lambdynlights_runtime.LambDynLightsMixin.
 */
public final class ItemTicks {
    public static final Stats.Counter LIGHT = Stats.counter("clientwork.item_light_ticks");
    public static final Stats.Counter FULL = Stats.counter("clientwork.item_full_ticks");
    public static final Stats.Counter SEARCHES_SKIPPED = Stats.counter("clientwork.entity_collision_searches_skipped");
    public static final Stats.Counter LIGHT_SCANS_SKIPPED = Stats.counter("clientwork.light_source_scans_skipped");
    public static final Stats.Counter ITEM_LIGHTS_CUT = Stats.counter("clientwork.far_item_lights_cut");

    /** Extra blocks an item that glows may move away before it stops glowing (no on/off flicker at the edge). */
    private static final int LIGHT_HYSTERESIS = 4;

    /** Drawn in one of the last frames = drawn (same window as the entity tick throttle). */
    private static final int DRAWN_FRAMES = 3;

    /** Render thread only (client item ticks and tests). */
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    private static final String CAN_BE_COLLIDED_WITH = entityMethod("method_30948");
    private static final String CAN_COLLIDE_WITH = entityMethod("method_30949");
    private static final boolean NAMES_OK = declared(Entity.class, CAN_BE_COLLIDED_WITH) && declared(Entity.class, CAN_COLLIDE_WITH);

    /** Classes whose instances can be bumped into (override canBeCollidedWith). */
    private static final ClassValue<Boolean> COLLIDER = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return overrides(type, CAN_BE_COLLIDED_WITH);
        }
    };

    /** Classes with their own collision rule (override canCollideWith: boats, minecarts, wind charges ...). */
    private static final ClassValue<Boolean> OWN_RULE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return overrides(type, CAN_COLLIDE_WITH);
        }
    };

    private static volatile boolean lightTicks;
    private static volatile boolean skipSearches;
    private static volatile boolean quickLightRemove;
    private static volatile int itemLightDistance;

    /** The client level the collider count belongs to, and the count. Render thread only. */
    private static Level countedLevel;
    private static int colliders;

    private ItemTicks() {
    }

    static void init() {
        if (!NAMES_OK) {
            Tailwind.LOG.warn("Entity collision method names not found, empty collision searches are not skipped");
        }
        Config.onChange(cfg -> {
            lightTicks = cfg.general.enabled && cfg.clientWork.undrawnItemTicks;
            skipSearches = NAMES_OK && cfg.general.enabled && cfg.clientWork.skipEmptyEntityCollisions;
            quickLightRemove = cfg.general.enabled && cfg.clientWork.quickLightRemove;
            itemLightDistance = cfg.general.enabled ? Math.max(0, cfg.clientWork.itemLightDistance) : 0;
        });
    }

    /**
     * At the start of ItemEntity.tick. True = the item may skip its physics this tick (the caller then only counts
     * age and pickup delay and cancels the vanilla tick).
     */
    public static boolean lightTick(ItemEntity item) {
        if (!lightTicks) {
            return false;
        }
        Level level = item.level();
        if (!level.isClientSide()) {
            return false;
        }
        if (Stats.frame() - ((EntityData) item).tailwind$drawnFrame() <= DRAWN_FRAMES
                || item.isPassenger() || item.isVehicle() || item.getItem().isEmpty() || !keptUpToDate(item, level)) {
            FULL.inc();
            return false;
        }
        LIGHT.inc();
        return true;
    }

    /** The server sends every move of this item: it lies still on the ground, or it is in water. */
    public static boolean keptUpToDate(ItemEntity item, Level level) {
        if (item.onGround()) {
            Vec3 v = item.getDeltaMovement();
            if (v.x * v.x + v.z * v.z <= 1.0E-5) {
                return true;
            }
        }
        // the server's water test (Entity.updateFluidHeightAndDoFluidPushing): a water block in the item's box
        // (shrunk by 0.001) whose surface is at or above the bottom of that box
        AABB box = item.getBoundingBox();
        double minY = box.minY + 0.001;
        int x0 = Mth.floor(box.minX + 0.001), x1 = Mth.ceil(box.maxX - 0.001);
        int y0 = Mth.floor(minY), y1 = Mth.ceil(box.maxY - 0.001);
        int z0 = Mth.floor(box.minZ + 0.001), z1 = Mth.ceil(box.maxZ - 0.001);
        BlockPos.MutableBlockPos pos = POS;
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                for (int z = z0; z < z1; z++) {
                    pos.set(x, y, z);
                    FluidState fluid = level.getFluidState(pos);
                    if (fluid.is(FluidTags.WATER) && y + fluid.getHeight(level, pos) >= minY) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** In Entity.collide: true = the entity search for collisions can only find nothing. */
    public static boolean nothingToBumpInto(Level level, Entity mover) {
        if (skipSearches && colliders == 0 && level == countedLevel && level.isClientSide()
                && !OWN_RULE.get(mover.getClass())) {
            SEARCHES_SKIPPED.inc();
            return true;
        }
        return false;
    }

    /** An entity was added to a client level. */
    public static void tracked(Entity entity) {
        Level level = entity.level();
        if (level != countedLevel) {
            countedLevel = level;
            colliders = 0;
        }
        if (COLLIDER.get(entity.getClass())) {
            colliders++;
        }
    }

    /** An entity left a client level. */
    public static void untracked(Entity entity) {
        if (entity.level() == countedLevel && colliders > 0 && COLLIDER.get(entity.getClass())) {
            colliders--;
        }
    }

    /** LambDynamicLights compat (mixin.clientwork.compat_lambdynlights_runtime): answer "not a light source" quickly. */
    public static boolean quickLightRemove() {
        return quickLightRemove;
    }

    /**
     * LambDynamicLights compat: true = this dropped item is too far from the camera to light up its surroundings
     * (LambDynamicLights then gets luminance 0 for it and drops it as a light source). An item that glows keeps
     * glowing up to {@link #LIGHT_HYSTERESIS} blocks farther. Client tick (render thread).
     */
    public static boolean farItemLight(ItemEntity item) {
        int d = itemLightDistance;
        if (d <= 0 || !item.level().isClientSide()) {
            return false;
        }
        Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        double dx = item.getX() - c.x, dy = item.getY() - c.y, dz = item.getZ() - c.z;
        EntityData data = (EntityData) item;
        double limit = data.tailwind$itemLit() ? d + LIGHT_HYSTERESIS : d;
        boolean near = dx * dx + dy * dy + dz * dz <= limit * limit;
        data.tailwind$setItemLit(near);
        if (!near) {
            ITEM_LIGHTS_CUT.inc();
        }
        return !near;
    }

    /** Entities that can be bumped into in the current client level (for tests). */
    public static int colliders() {
        return colliders;
    }

    private static boolean overrides(Class<?> type, String name) {
        try {
            for (Class<?> c = type; c != null && c != Entity.class; c = c.getSuperclass()) {
                if (declared(c, name)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable t) {
            return true; // cannot tell: treat it as special, never skip because of it
        }
    }

    private static boolean declared(Class<?> c, String name) {
        try {
            c.getDeclaredMethod(name, Entity.class);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private static String entityMethod(String intermediary) {
        try {
            return FabricLoader.getInstance().getMappingResolver()
                    .mapMethodName("intermediary", "net.minecraft.class_1297", intermediary, "(Lnet/minecraft/class_1297;)Z");
        } catch (Throwable t) {
            return intermediary;
        }
    }
}
