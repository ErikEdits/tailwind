package com.erikedits.tailwind.config;

/**
 * Settings section "particles" (config file key, lang keys tailwind.option.particles.&lt;field&gt;).
 * Area "particles": particle limits, per-type caps, distance culling.
 *
 * Read on the hot path only through the caches in com.erikedits.tailwind.particles (filled by a
 * Config.onChange listener).
 *
 * Every limit works at spawn time: a particle that is not made costs nothing (no tick, no drawing).
 * Particles closer than {@link #protectedRadius} are never removed by Tailwind.
 */
public final class ParticleSettings {
    /** Master switch of this section. */
    @Option(group = "particles_general")
    public boolean enabled = true;

    /**
     * At most this many particles at once. From half of it on, new particles far away are refused first:
     * the fuller it gets, the closer a new particle has to be.
     */
    @Option(min = 500, max = 16000, step = 250, unit = "count", special = 16000)
    public int maxParticles = 6000;

    /** Normal particles further away than this are not made (vanilla: 32 blocks). */
    @Option(min = 8, max = 32, step = 1, unit = "blocks", special = 32)
    public int distance = 32;

    /**
     * Particles that vanilla shows at any distance (campfire smoke, mob death poofs, explosions, damage
     * hearts, sweep attacks, /particle force) are not made further away than this.
     */
    @Option(min = 16, max = 128, step = 8, unit = "blocks", special = 128)
    public int forcedDistance = 64;

    /** Particles closer to the camera than this are never refused (your own mining, hits, eating ...). */
    @Option(min = 0, max = 16, step = 1, unit = "blocks")
    public int protectedRadius = 5;

    /**
     * Short-lived particles (under 2 seconds) far behind the camera are not made: they are gone before you
     * could turn around.
     */
    @Option
    public boolean skipBehindCamera = true;

    /** A particle looks up the light at its block once per tick instead of once per frame. */
    @Option
    public boolean cacheLight = true;

    /**
     * Faster particle tick with the same result as vanilla: moving particles skip the collision search when there
     * is provably nothing to hit (water, air, bubble columns), and dead particles are removed in one pass.
     */
    @Option
    public boolean fastTick = true;

    // ---- caps per kind (live particles of that kind at once; beyond half of it, far ones are refused first)

    /** Bubble columns, bubbles and bubble pops (item elevators, soul sand/magma columns). */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000, group = "particles_caps")
    public int bubbleCap = 600;

    /** Water splashes, rain drops, fishing and underwater particles. */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int splashCap = 400;

    /** Smoke and campfire smoke. */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int smokeCap = 800;

    /** Flames and lava pops (furnaces, torches, spawners, lava). */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int flameCap = 400;

    /** Mob death poofs, explosions and clouds (kill chambers, TNT). */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int poofCap = 500;

    /** Crits, magic crits, damage hearts and sweep attacks of other players and far fights. */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int combatCap = 300;

    /** Happy and angry villager particles, hearts, composter particles (breeders, trading halls, crop farms). */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int villagerCap = 300;

    /** Block and item break particles (farms that break blocks, mobs eating, sprinting dust). */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int breakCap = 600;

    /** Dripping, falling and landing drops (water, lava, honey, dripstone, obsidian tears). */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int dripCap = 300;

    /** Redstone dust and other dust particles. */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int dustCap = 600;

    /** Potion effect swirls, witch particles. */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int effectCap = 400;

    /** Portal particles (nether portals, endermen, ender chests). */
    @Option(min = 50, max = 4000, step = 50, unit = "count", special = 4000)
    public int portalCap = 400;
}
