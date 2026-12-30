package com.erikedits.tailwind.config;

/**
 * Settings section "entities" (config file key, lang keys tailwind.option.entities.&lt;field&gt;).
 * Area "entities": crowd limiter, per-category render distances, entity budget, occlusion fallback,
 * client tick throttle for entities that are not drawn.
 *
 * Read on the hot path as Config.get().entities.field (plain field reads); the filters cache derived values
 * (squared distances) in a Config.onChange listener and once per frame.
 *
 * None of these settings touch items, XP orbs, item frames or display entities (items area) and none of them
 * hide the local player, the camera entity, what the player rides, or the entity under the crosshair.
 */
public final class EntitySettings {
    // ---- crowd limiter: piles of identical mobs in one small cell

    /** Draw only a few entities of the same kind per small cell (mob farms, kill chambers, breeders). */
    @Option(group = "entities_crowd")
    public boolean crowdLimit = true;

    /** How many entities of the same kind are drawn per cell; the nearest ones to the camera stay. */
    @Option(min = 1, max = 16, step = 1, unit = "count")
    public int crowdMaxPerCell = 4;

    /** Edge length of a cell in blocks. */
    @Option(min = 0.5, max = 4, step = 0.25, unit = "blocks")
    public double crowdCellSize = 1.0;

    /** Entities closer than this are always drawn; 0 = the limit also works right next to you. */
    @Option(min = 0, max = 32, step = 1, unit = "blocks", special = 0)
    public int crowdMinDistance = 0;

    /** Babies, villager professions, sheep colours, cow/chicken/pig variants ... count as different kinds. */
    @Option
    public boolean crowdKeepVariants = true;

    // ---- per-category render distances (0 = vanilla); big mobs (ghasts, ...) are drawn proportionally further

    @Option(group = "entities_distance")
    public boolean distanceLimits = true;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int hostileDistance = 64;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int passiveDistance = 48;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int villagerDistance = 48;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int golemDistance = 48;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int waterDistance = 32;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int ambientDistance = 24;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int projectileDistance = 48;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int vehicleDistance = 48;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int armorStandDistance = 64;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int hangingDistance = 64;

    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int otherDistance = 0;

    /** Other players; 0 = vanilla (default), so players are never hidden unless this is set. */
    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int playerDistance = 0;

    // ---- entity budget

    /** At most this many entities per frame, the nearest ones are kept; 0 = no limit. */
    @Option(group = "entities_budget", min = 0, max = 3000, step = 50, unit = "count", special = 0)
    public int budget = 0;

    /** Lowers the number of drawn entities while the FPS is below the target, restores it when the FPS is back. */
    @Option
    public boolean adaptive = false;

    @Option(min = 20, max = 240, step = 5)
    public int adaptiveTargetFps = 60;

    /** The adaptive mode never goes below this share of the entities (or of the budget). */
    @Option(min = 10, max = 100, step = 5, unit = "percent")
    public int adaptiveMinPercent = 30;

    // ---- occlusion culling fallback (only without EntityCulling)

    /** Do not draw entities hidden behind solid blocks. Does nothing when EntityCulling is installed. */
    @Option(group = "entities_occlusion")
    public boolean occlusionCulling = true;

    @Option(min = 0, max = 32, step = 1, unit = "blocks")
    public int occlusionMinDistance = 4;

    @Option(min = 16, max = 256, step = 8, unit = "blocks")
    public int occlusionMaxDistance = 96;

    @Option(min = 10, max = 2000, step = 10, unit = "count")
    public int occlusionTestsPerFrame = 200;

    // ---- client ticks of entities that are not drawn

    /** Entities that are far away and not drawn are updated less often on your side (purely visual). */
    @Option(group = "entities_ticks")
    public boolean tickThrottle = true;

    @Option(min = 8, max = 128, step = 4, unit = "blocks")
    public int tickThrottleDistance = 24;

    @Option(min = 2, max = 10, step = 1)
    public int tickThrottleInterval = 4;

    /** Also throttle while EntityCulling's own tick culling is on (ours is lighter; EntityCulling keeps the near ones). */
    @Option
    public boolean tickThrottleWithEntityCulling = false;
}
