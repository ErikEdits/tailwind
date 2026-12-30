package com.erikedits.tailwind.config;

/**
 * Settings section "redstone" (config file key, lang keys tailwind.option.redstone.&lt;field&gt;).
 * Area "redstone": chunk-section rebuild throttling, light updates, pistons, redstone particles.
 *
 * Read on the hot path as Config.get().redstone.field (plain field reads, no locking); derived values
 * (nanoseconds, squared distances) are cached by redstone.Redstone in a Config.onChange listener.
 */
public final class RedstoneSettings {
    // ---- chunk section rebuilds (the main cost of busy redstone)

    /** Sections that change all the time (clocks) are rebuilt at most once per rebuildIntervalMs. */
    @Option(group = "redstone_rebuilds")
    public boolean throttleRebuilds = true;

    /** Shortest time between two rebuilds of a busy section. */
    @Option(min = 50, max = 1000, step = 25, unit = "ms")
    public int rebuildIntervalMs = 200;

    /** A section counts as busy when it changes in at least this many ticks per second. */
    @Option(min = 1, max = 20, step = 1, unit = "count")
    public int busyChangesPerSecond = 3;

    /** Sections with any block closer than this to the camera are always rebuilt at once. */
    @Option(min = 0, max = 64, step = 4, unit = "blocks")
    public int instantRadius = 16;

    /** Piston moves and blocks with a block entity appearing or vanishing are always shown at once. */
    @Option
    public boolean instantPistons = true;

    /**
     * A redstone part that only switches state (dust power, repeater, observer, lamp, hopper ...) redraws only
     * its own section instead of up to 8 sections around it.
     */
    @Option
    public boolean ownSectionOnly = true;

    // ---- light

    /**
     * Light data from the server that is the same as what the client already computed does not rebuild
     * anything; changed light rebuilds only the sections next to the changed blocks (vanilla: 27 sections
     * around every changed light section).
     */
    @Option(group = "redstone_light")
    public boolean preciseServerLight = true;

    /**
     * Block light changes farther away than this are not worked out by the client itself: the server sends the
     * new light of every section it changes anyway (on any server, also singleplayer), so far changes appear
     * with that packet, a tick or two later. A farm that grows and harvests glowing blocks (sea pickles, glow
     * berries, lamps) otherwise keeps the client's light engine busy every frame. 0 = the client computes all
     * of it (vanilla).
     */
    @Option(group = "redstone_light", min = 0, max = 64, step = 4, unit = "blocks", special = 0)
    public int clientLightDistance = 24;

    // ---- moving pistons

    /** Moving piston blocks farther away than this are not drawn while they move (vanilla: 68). */
    @Option(group = "redstone_pistons", min = 8, max = 68, step = 4, unit = "blocks", special = 68)
    public int pistonDistance = 48;

    /** At most this many moving piston blocks are drawn per frame, the nearest first. 0 = no limit. */
    @Option(min = 0, max = 512, step = 16, unit = "count", special = 0)
    public int maxMovingPistons = 128;

    /**
     * Moving blocks are drawn from a recording of their first frame as long as the light around them stays the same
     * (redstone.MovingBlockCache). Looks exactly the same.
     */
    @Option
    public boolean cacheMovingBlocks = true;

    // ---- particles

    /** Share of redstone particles (dust, torches, repeaters, levers) that are still spawned. */
    @Option(group = "redstone_particles", min = 0, max = 100, step = 5, unit = "percent")
    public int particlePercent = 50;

    /** Redstone particles farther away than this are not spawned at all (vanilla: 32). */
    @Option(min = 0, max = 32, step = 2, unit = "blocks", special = 32)
    public int particleDistance = 24;
}
