package com.erikedits.tailwind.particles;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.ParticleSettings;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Decides at spawn time whether a new particle is made. Main/render thread only (all particle spawning happens
 * there: packets, animateTick, entity and block entity ticks).
 *
 * Rules, in this order:
 *  1. Exempt kinds, particles inside the protected radius and the block you are mining are always made.
 *  2. Distance: normal particles beyond {@code distance}, "forced" ones beyond {@code forcedDistance}.
 *  3. Pressure: once the global count or the count of the particle's kind is over half of its limit, the allowed
 *     distance shrinks linearly with the count, down to {@link #NEAR_DISTANCE} at the limit. Over the limit only
 *     particles within that distance are made, evenly thinned out (fewer and fewer of them), until at 1.5 times
 *     the limit only the protected radius is left. So when it gets full, far particles go first, and close up
 *     a campfire field or a bubble column gets thinner instead of losing whole smoke or bubble streams.
 *  4. Behind the camera: short-lived particles (2 seconds or less) far behind the camera.
 *
 * The live counts are recounted after every particle tick (exact) and counted up between ticks.
 */
public final class ParticleLimiter {
    static final Stats.Counter REFUSED_DISTANCE = Stats.counter("particles.refused_distance");
    static final Stats.Counter REFUSED_LIMIT = Stats.counter("particles.refused_limit");
    static final Stats.Counter REFUSED_CAP = Stats.counter("particles.refused_cap");
    static final Stats.Counter REFUSED_BEHIND = Stats.counter("particles.refused_behind");
    static final Stats.Counter LIVE = Stats.gauge("particles.live");

    /** Lifetime (ticks) up to which a particle counts as short-lived for the behind-camera rule. */
    private static final int SHORT_LIFETIME = 40;
    /** Behind = more than ~110 degrees away from the view direction. */
    private static final double BEHIND_COS = -0.34;
    /** The behind-camera rule only starts this far away (or at the protected radius, if larger). */
    private static final double BEHIND_MIN_DISTANCE = 8.0;
    /** Over the limit, particles closer than this are thinned out instead of refused. */
    private static final double NEAR_DISTANCE = 12.0;

    // ---- settings cache (written by the config listener, read on the render thread)
    private static boolean active;
    private static double protectedSq;
    private static double protectedDist;
    private static double normalDist;
    private static double normalSq;
    private static double forcedDist;
    private static double forcedSq;
    private static int maxTotal;
    private static double nearDist;
    private static boolean behindCamera;
    private static double behindMinSq;
    static boolean cacheLight;
    private static final int[] CAP = new int[ParticleKind.COUNT];

    // ---- live state
    private static final int[] LIVE_BY_KIND = new int[ParticleKind.COUNT];
    private static int liveTotal;

    /** True while ClientLevel.doAddParticle runs with force / override limiter. */
    static boolean forced;
    /** > 0 while the client adds the particles of the block you are mining (ClientLevel.addBreakingBlockEffect). */
    static int important;
    /** Kind decided in createParticle for the particle that is being made, or -1 when add() is called directly. */
    static int pendingKind = -1;

    private ParticleLimiter() {
    }

    static void apply(ParticleSettings s) {
        active = s.enabled;
        protectedDist = s.protectedRadius;
        protectedSq = protectedDist * protectedDist;
        normalDist = Math.max(s.distance, protectedDist);
        normalSq = s.distance >= 32 ? Double.POSITIVE_INFINITY : normalDist * normalDist;
        forcedDist = Math.max(s.forcedDistance, protectedDist);
        forcedSq = s.forcedDistance >= 128 ? Double.POSITIVE_INFINITY : forcedDist * forcedDist;
        maxTotal = s.maxParticles >= 16000 ? Integer.MAX_VALUE : s.maxParticles;
        nearDist = Math.max(NEAR_DISTANCE, protectedDist);
        behindCamera = s.skipBehindCamera;
        double behindMin = Math.max(BEHIND_MIN_DISTANCE, protectedDist);
        behindMinSq = behindMin * behindMin;
        cacheLight = s.cacheLight;
        ParticleCollisions.enabled = s.fastTick;
        CAP[ParticleKind.OTHER] = Integer.MAX_VALUE;
        CAP[ParticleKind.EXEMPT] = Integer.MAX_VALUE;
        CAP[ParticleKind.BUBBLE] = cap(s.bubbleCap);
        CAP[ParticleKind.SPLASH] = cap(s.splashCap);
        CAP[ParticleKind.SMOKE] = cap(s.smokeCap);
        CAP[ParticleKind.FLAME] = cap(s.flameCap);
        CAP[ParticleKind.POOF] = cap(s.poofCap);
        CAP[ParticleKind.COMBAT] = cap(s.combatCap);
        CAP[ParticleKind.VILLAGER] = cap(s.villagerCap);
        CAP[ParticleKind.BREAK] = cap(s.breakCap);
        CAP[ParticleKind.DRIP] = cap(s.dripCap);
        CAP[ParticleKind.DUST] = cap(s.dustCap);
        CAP[ParticleKind.EFFECT] = cap(s.effectCap);
        CAP[ParticleKind.PORTAL] = cap(s.portalCap);
    }

    private static int cap(int v) {
        return v >= 4000 ? Integer.MAX_VALUE : v;
    }

    static boolean on() {
        return active && Config.enabled();
    }

    /**
     * ParticleEngine.createParticle, before the particle is made. True = do not make it.
     * Sets {@link #pendingKind} for the add() that follows when the particle is made.
     */
    static boolean refuseNew(int kind, double x, double y, double z) {
        if (!on()) {
            pendingKind = kind;
            return false;
        }
        if (refuse(kind, x, y, z, forced)) {
            return true;
        }
        pendingKind = kind;
        return false;
    }

    /**
     * ParticleEngine.add: the particle exists now (lifetime known). True = do not add it.
     * {@code fromCreate} = the distance rules already ran in createParticle.
     */
    static boolean refuseAdd(Particle particle, ParticleData data, int kind, boolean fromCreate) {
        data.tailwind$setKind(kind);
        if (!on()) {
            count(kind);
            return false;
        }
        double x = data.tailwind$x();
        double y = data.tailwind$y();
        double z = data.tailwind$z();
        if (!fromCreate && refuse(kind, x, y, z, false)) {
            return true;
        }
        if (behindCamera && kind != ParticleKind.EXEMPT && important == 0 && particle.getLifetime() <= SHORT_LIFETIME
                && behind(x, y, z)) {
            REFUSED_BEHIND.inc();
            return true;
        }
        count(kind);
        return false;
    }

    private static void count(int kind) {
        LIVE_BY_KIND[kind]++;
        liveTotal++;
    }

    private static boolean refuse(int kind, double x, double y, double z, boolean isForced) {
        if (kind == ParticleKind.EXEMPT || important > 0) {
            return false;
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 c = camera.position();
        double dx = x - c.x;
        double dy = y - c.y;
        double dz = z - c.z;
        double dSq = dx * dx + dy * dy + dz * dz;
        if (dSq <= protectedSq) {
            return false;
        }
        if (dSq > (isForced ? forcedSq : normalSq)) {
            REFUSED_DISTANCE.inc();
            return true;
        }
        double far = isForced ? forcedDist : normalDist;
        if (pressure(liveTotal, maxTotal, far, dSq)) {
            REFUSED_LIMIT.inc();
            return true;
        }
        if (pressure(LIVE_BY_KIND[kind], CAP[kind], far, dSq)) {
            REFUSED_CAP.inc();
            return true;
        }
        return false;
    }

    /** True = refuse a particle at this squared distance (outside the protected radius) at this fill level. */
    private static boolean pressure(int count, int limit, double far, double dSq) {
        if (limit == Integer.MAX_VALUE) {
            return false;
        }
        int half = limit >> 1;
        if (count < half) {
            return false;
        }
        double near = Math.min(nearDist, far);
        if (count < limit) {
            double t = (double) (count - half) / (limit - half);
            double d = far + (near - far) * t;
            return dSq > d * d;
        }
        // over the limit: only near particles, fewer and fewer of them, none at 1.5 times the limit
        if (dSq > near * near || half <= 0) {
            return true;
        }
        int over = count - limit;
        return over >= half || nextInt(half) < over;
    }

    private static int seed = 0x2545F491;

    /** Cheap xorshift random number in [0, bound), render thread only. */
    private static int nextInt(int bound) {
        int x = seed;
        x ^= x << 13;
        x ^= x >>> 17;
        x ^= x << 5;
        seed = x;
        return (x & 0x7fffffff) % bound;
    }

    private static boolean behind(double x, double y, double z) {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 c = camera.position();
        double dx = x - c.x;
        double dy = y - c.y;
        double dz = z - c.z;
        double dSq = dx * dx + dy * dy + dz * dz;
        if (dSq <= behindMinSq) {
            return false;
        }
        Vector3fc f = camera.forwardVector();
        double dot = dx * f.x() + dy * f.y() + dz * f.z();
        // dot / |d| < BEHIND_COS, without the square root (both sides negative)
        return dot < 0 && dot * dot > BEHIND_COS * BEHIND_COS * dSq;
    }

    // ---- counting

    /** Start of a recount (end of ParticleEngine.tick). */
    static void beginRecount() {
        java.util.Arrays.fill(LIVE_BY_KIND, 0);
        liveTotal = 0;
    }

    static void recount(ParticleData p) {
        LIVE_BY_KIND[p.tailwind$kind()]++;
        liveTotal++;
    }

    static void endRecount() {
        LIVE.set(liveTotal);
    }

    static void clear() {
        java.util.Arrays.fill(LIVE_BY_KIND, 0);
        liveTotal = 0;
    }

    /** Live particles of a kind (as last counted), for tests and the F3 screen. */
    public static int live(int kind) {
        return LIVE_BY_KIND[kind];
    }

    public static int liveTotal() {
        return liveTotal;
    }
}
