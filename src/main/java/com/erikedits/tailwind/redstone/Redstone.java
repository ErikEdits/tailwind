package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.RedstoneSettings;
import com.erikedits.tailwind.core.BlockEntityGate;
import com.erikedits.tailwind.core.Hooks;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

/**
 * Start-up of the "redstone" area. Called once from Tailwind on client start.
 *
 * What the area does (details in each class):
 *  - {@link RebuildThrottle} (+ {@link VanillaRebuilds}, {@link SodiumRebuilds}): busy chunk sections are rebuilt at
 *    most every few hundred ms, redstone parts that only switch state redraw only their own section
 *  - {@link ServerLight}: light packets from the server only rebuild sections whose light really changed
 *  - {@link MovingPistons}: distance and count cap for blocks moved by pistons
 *  - {@link MovingBlockCache}: moving blocks are drawn from a recording while the light around them stays the same
 *  - {@link RedstoneParticles}: fewer redstone particles
 *
 * Settings are re-read once per frame ({@link #beginFrame(Camera)}), so every change works at once, also when a
 * benchmark flips fields of Config.get() directly.
 */
public final class Redstone {
    /** Main-thread time of the light engine in the last frame (client light + server light packets), in µs. */
    public static final Stats.Counter LIGHT_TIME = Stats.gauge("redstone.light_time_us");
    /** Main-thread time of terrain set-up (visibility, rebuild scheduling, mesh uploads) in the last frame, in µs. */
    public static final Stats.Counter TERRAIN_TIME = Stats.gauge("redstone.terrain_time_us");

    private Redstone() {
    }

    public static void init() {
        // after the block entity area's frustum check (ORDER_DISTANCE + 10): pistons outside the view do not use up
        // the "nearest N moving blocks" budget
        BlockEntityGate.register("redstone.pistons", BlockEntityGate.ORDER_DISTANCE + 20, MovingPistons.INSTANCE);
        Hooks.onClientTick(Redstone::tick);
        Hooks.onLevelChange(level -> {
            MovingBlockCache.clear();
            if (Compat.SODIUM) {
                SodiumRebuilds.clear();
            }
        });
        refresh();
    }

    /** Start of LevelRenderer.renderLevel. */
    public static void beginFrame(Camera camera) {
        refresh();
        Vec3 p = camera.position();
        RebuildThrottle.setCamera(p.x, p.y, p.z);
    }

    private static void refresh() {
        RedstoneSettings s = Config.get().redstone;
        boolean on = Config.enabled();
        RebuildThrottle.refresh(s, on);
        ServerLight.active = on && s.preciseServerLight;
        ClientLight.limitSq = on && s.clientLightDistance > 0 ? (double) s.clientLightDistance * s.clientLightDistance : 0;
        MovingPistons.INSTANCE.refresh(s, on);
        MovingBlockCache.refresh(on && s.cacheMovingBlocks);
        RedstoneParticles.refresh(s, on);
    }

    private static void tick() {
        RebuildThrottle.tick();
        MovingBlockCache.tick();
        if (Compat.SODIUM) {
            SodiumRebuilds.tick();
        }
    }
}
