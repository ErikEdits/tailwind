package com.erikedits.tailwind.entities;

import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.EntitySettings;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;

/**
 * Client tick throttle for mobs that are not drawn and far away (purely the client's own copy; the server is
 * untouched and keeps sending positions).
 *
 * Such a mob gets a full client tick only every tickThrottleInterval ticks. In between it gets a light tick:
 * old position/rotation saved, tick counter, the hurt timer, and the position: a pending interpolation target is
 * taken over at once (so the box is always where the server has the mob, even a little sooner than vanilla). Skipped: fluid checks, the per-tick entity query
 * for pushing, walk/head animation, mob-specific visual updates. As soon as it is drawn again (or comes nearer)
 * it is fully ticked again.
 *
 * Never throttled: anything that is not a Mob, passengers and vehicles, mobs drawn in the last frames, mobs
 * nearer than tickThrottleDistance, and mobs that make client-side sounds in their tick (warden heartbeat,
 * blaze, guardian, phantom, enderman, sniffer, breeze, copper golem). With EntityCulling's own tick culling
 * active this steps aside (EntityCulling then reduces the ticks of entities it does not draw), unless
 * tickThrottleWithEntityCulling is set: then the far ones get this lighter tick first and EntityCulling keeps the rest.
 */
public final class TickThrottle {
    static final Stats.Counter LIGHT = Stats.counter("entities.light_ticks");
    static final Stats.Counter TICK_MICROS = Stats.gauge("entities.tick_us");

    private static final Minecraft MC = Minecraft.getInstance();
    private static boolean active;
    private static int interval;
    private static double minDistSq;
    private static double camX, camY, camZ;
    private static long tickStart;
    private static long tickNanosAvg;

    private TickThrottle() {
    }

    /** Before the client ticks its entities. */
    public static void beginEntityTicks() {
        tickStart = System.nanoTime();
        EntitySettings s = Config.get().entities;
        active = Config.enabled() && s.tickThrottle
                && (!Compat.ENTITY_CULLING || s.tickThrottleWithEntityCulling || !EntityCullingBridge.tickCullingActive());
        if (active) {
            interval = s.tickThrottleInterval;
            minDistSq = (double) s.tickThrottleDistance * s.tickThrottleDistance;
            Vec3 cam = MC.gameRenderer.getMainCamera().position();
            camX = cam.x;
            camY = cam.y;
            camZ = cam.z;
        }
    }

    /** After the client ticked its entities. */
    public static void endEntityTicks() {
        long t = System.nanoTime() - tickStart;
        tickNanosAvg = tickNanosAvg == 0 ? t : (tickNanosAvg * 7 + t) / 8;
        TICK_MICROS.set(tickNanosAvg / 1000);
    }

    /** Average client entity tick time in nanoseconds (smoothed). */
    public static long tickNanos() {
        return tickNanosAvg;
    }

    /** Called instead of the full client tick; true = a light tick was done and the full tick must be skipped. */
    public static boolean lightTick(Entity entity) {
        if (!active || !(entity instanceof Mob mob) || entity.isPassenger() || entity.isVehicle()) {
            return false;
        }
        EntityData d = (EntityData) entity;
        if (Stats.frame() - d.tailwind$drawnFrame() <= 3) {
            d.tailwind$setLightTicks(0);
            return false;
        }
        double dx = entity.getX() - camX, dy = entity.getY() - camY, dz = entity.getZ() - camZ;
        if (dx * dx + dy * dy + dz * dz < minDistSq || entity == MC.getCameraEntity() || soundInTick(entity)) {
            d.tailwind$setLightTicks(0);
            return false;
        }
        int n = d.tailwind$lightTicks() + 1;
        if (n >= interval) {
            d.tailwind$setLightTicks(0);
            return false;
        }
        d.tailwind$setLightTicks(n);
        entity.setOldPosAndRot();
        entity.tickCount++;
        InterpolationHandler h = mob.getInterpolation();
        if (h != null && h.hasActiveInterpolation()) {
            // straight to the position the server sent (vanilla would glide there over 3 ticks, with a collision
            // query each tick); nobody sees it, and the box is where the server has the mob
            entity.snapTo(h.position(), h.yRot(), h.xRot());
            h.cancel();
        }
        if (mob.hurtTime > 0) {
            mob.hurtTime--;
        }
        LIGHT.inc();
        return true;
    }

    private static boolean soundInTick(Entity e) {
        return e instanceof Warden || e instanceof Blaze || e instanceof Guardian || e instanceof Phantom
                || e instanceof EnderMan || e instanceof Sniffer || e instanceof Breeze || e instanceof CopperGolem;
    }
}
