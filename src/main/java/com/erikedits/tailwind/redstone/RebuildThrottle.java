package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.RedstoneSettings;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.TargetBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hot-section rebuild throttling, shared by the vanilla path (mixin.redstone.no_sodium) and the Sodium path
 * (mixin.redstone.compat_sodium + {@link SodiumRebuilds}).
 *
 * Every chunk section (16x16x16) that is re-dirtied by the server (block changes, light changes) gets a
 * "heat": roughly the number of ticks per second in which it changed (exponential decay, 1 s). A section is
 * busy when its heat reaches {@code busyChangesPerSecond}. A busy section is rebuilt at most once per
 * {@code rebuildIntervalMs}; changes in between are collected and shown with the next rebuild. Nothing is
 * ever dropped: vanilla keeps the dirty flag set, the Sodium path keeps the section in a pending list and
 * hands it to Sodium as soon as the interval is over.
 *
 * Always instant (never held back):
 *  - the first change of a quiet section (heat below the threshold)
 *  - changes made by the player (vanilla "important" / Sodium "playerChanged")
 *  - sections with any block within {@code instantRadius} of the camera
 *  - piston moves and blocks with a block entity appearing or vanishing ({@code instantPistons}); without this
 *    the moving block (a block entity that is only found by a section rebuild) would appear late
 *  - the very first build of a section
 *
 * All on the render thread.
 */
public final class RebuildThrottle {
    public static final Stats.Counter REBUILDS = Stats.counter("redstone.rebuilds");
    public static final Stats.Counter HELD = Stats.counter("redstone.rebuilds_held");
    public static final Stats.Counter WAITING = Stats.gauge("redstone.sections_waiting");
    public static final Stats.Counter OWN_SECTION = Stats.counter("redstone.own_section_only");

    /** Per-section bookkeeping, one object per render section (vanilla and Sodium). */
    public static final class State {
        /** System.nanoTime() of the last rebuild we let through (or 0 = never). */
        public long lastBuild;
        public float heat;
        public int heatTick = Integer.MIN_VALUE;
        /** A piston move / block entity change is waiting in this section: rebuild at once. */
        public boolean urgent;
        /** Vanilla: currently held back (for the counters). Sodium: in the pending list. */
        public boolean held;

        public void reset() {
            lastBuild = 0;
            heat = 0;
            heatTick = Integer.MIN_VALUE;
            urgent = false;
            held = false;
        }
    }

    /** Implemented by the RenderSection mixins (vanilla and Sodium). */
    public interface Holder {
        State tailwind$throttle();
    }

    // ---- settings, refreshed every frame (live changes need no listener)
    static boolean active;
    static long intervalNanos;
    static float busyHeat;
    static double instantRadiusSq;
    static boolean instantPistons;
    /** Piston moves farther away than this are normal changes: their moving block is not drawn there anyway. */
    static double urgentRadiusSq;
    static boolean ownSectionOnly;

    // ---- per frame / per tick
    static double camX, camY, camZ;
    static int tick;

    /** exp(-dt / 20 ticks): heat decay over dt ticks. */
    private static final float[] DECAY = new float[100];

    static {
        for (int i = 0; i < DECAY.length; i++) {
            DECAY[i] = (float) Math.exp(-i / 20.0);
        }
    }

    /**
     * Set while a block change is being turned into dirty sections (see the block change mixin): the sections it
     * dirties must be rebuilt at once.
     */
    public static boolean urgentChange;

    private RebuildThrottle() {
    }

    static void refresh(RedstoneSettings s, boolean enabled) {
        active = enabled && s.throttleRebuilds;
        intervalNanos = s.rebuildIntervalMs * 1_000_000L;
        busyHeat = s.busyChangesPerSecond;
        instantRadiusSq = (double) s.instantRadius * s.instantRadius;
        instantPistons = enabled && s.instantPistons;
        int urgent = Math.min(s.pistonDistance, 68); // vanilla draws moving blocks up to 68 blocks
        urgentRadiusSq = (double) urgent * urgent;
        ownSectionOnly = enabled && s.ownSectionOnly;
    }

    static void setCamera(double x, double y, double z) {
        camX = x;
        camY = y;
        camZ = z;
    }

    static void tick() {
        tick++;
    }

    public static boolean active() {
        return active;
    }

    // ---- block changes

    public static final int CHANGE_NORMAL = 0;
    /** Rebuild the sections at once (piston move, block entity appears or vanishes). */
    public static final int CHANGE_URGENT = 1;
    /** Only the section of the block itself needs a new mesh. */
    public static final int CHANGE_OWN_SECTION = 2;

    /** How a client block change old -&gt; neu at pos has to be turned into section rebuilds. */
    public static int classify(BlockPos pos, BlockState old, BlockState neu) {
        Block ob = old.getBlock();
        Block nb = neu.getBlock();
        if (ob != nb) {
            // Piston moves (block <-> moving_piston), chests, hoppers ... placed or removed: their block entity
            // is only picked up by a section rebuild (vanilla and Sodium), so the rebuild must not wait - unless it
            // is so far away that a moving block would not be drawn anyway.
            if (instantPistons && (old.hasBlockEntity() || neu.hasBlockEntity())) {
                double dx = pos.getX() + 0.5 - camX, dy = pos.getY() + 0.5 - camY, dz = pos.getZ() + 0.5 - camZ;
                if (dx * dx + dy * dy + dz * dz <= urgentRadiusSq) {
                    return CHANGE_URGENT;
                }
            }
            return CHANGE_NORMAL;
        }
        if (ownSectionOnly && old != neu && old.getFluidState() == neu.getFluidState() && isSwitchingPart(ob)) {
            return CHANGE_OWN_SECTION;
        }
        return CHANGE_NORMAL;
    }

    /**
     * Redstone parts whose states differ only in what the part itself looks like: same shape for culling, same
     * ambient occlusion, no fluid. A state change of these cannot change the mesh of a neighbouring section (light
     * changes, e.g. of a lamp, reach the neighbours through the light engine's own section updates).
     */
    static boolean isSwitchingPart(Block b) {
        return b instanceof RedStoneWireBlock
                || b instanceof DiodeBlock // repeater, comparator
                || b instanceof ObserverBlock
                || b instanceof RedstoneLampBlock
                || b instanceof RedstoneTorchBlock // + wall torch
                || b instanceof HopperBlock
                || b instanceof DispenserBlock // + dropper
                || b instanceof NoteBlock
                || b instanceof LeverBlock
                || b instanceof ButtonBlock
                || b instanceof BasePressurePlateBlock
                || b instanceof TargetBlock
                || b instanceof DaylightDetectorBlock
                || b instanceof CrafterBlock
                || b instanceof CopperBulbBlock
                || b instanceof TripWireHookBlock
                || b instanceof BaseRailBlock;
    }

    // ---- sections

    /** A dirty request reached the section: update its heat (once per tick) and remember urgent changes. */
    public static void onDirty(State s) {
        int dt = tick - s.heatTick;
        if (dt != 0) {
            s.heat = (dt > 0 && dt < DECAY.length ? s.heat * DECAY[dt] : 0f) + 1f;
            s.heatTick = tick;
        }
        if (urgentChange) {
            s.urgent = true;
        }
    }

    /**
     * True = hold this rebuild back for now. {@code originX/Y/Z} = the section's lowest block corner.
     * Does not change the state; call {@link #passed(State, long)} when the rebuild goes ahead.
     */
    public static boolean shouldHold(State s, int originX, int originY, int originZ, long now) {
        if (!active || s.urgent || s.heat < busyHeat) {
            return false;
        }
        if (now - s.lastBuild >= intervalNanos) {
            return false;
        }
        return distanceSq(originX, originY, originZ) >= instantRadiusSq;
    }

    public static void passed(State s, long now) {
        s.lastBuild = now;
        s.urgent = false;
        s.held = false;
    }

    /** True when the section is busy (vanilla: such sections are never built synchronously in the frame). */
    public static boolean busy(State s) {
        return active && !s.urgent && s.heat >= busyHeat;
    }

    /** Due again = the interval since the last rebuild is over (or throttling is off). */
    static boolean due(State s, long now) {
        return !active || now - s.lastBuild >= intervalNanos;
    }

    /** Squared distance from the camera to the closest point of the section. */
    static double distanceSq(int originX, int originY, int originZ) {
        double dx = axis(camX, originX);
        double dy = axis(camY, originY);
        double dz = axis(camZ, originZ);
        return dx * dx + dy * dy + dz * dz;
    }

    private static double axis(double cam, int min) {
        if (cam < min) {
            return min - cam;
        }
        double max = min + 16;
        return cam > max ? cam - max : 0;
    }

    /** Called by Config users that changed nothing but want the current state (tests). */
    public static boolean enabledInConfig() {
        return Config.enabled() && Config.get().redstone.throttleRebuilds;
    }
}
