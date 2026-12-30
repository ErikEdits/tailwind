package com.erikedits.tailwind.particles;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;

/**
 * Start-up of the "particles" area. Called once from Tailwind on client start.
 *
 * Features: global particle limit with far-first refusal, distance limits, per-kind caps, short-lived particles
 * behind the camera, per-tick light cache. Everything works at spawn time (ParticleEngineMixin), so a refused
 * particle is never made, ticked or drawn.
 */
public final class Particles {
    /** Client tick counter for the light cache. */
    private static int tick;
    /** Blocks broken this close to the camera (you, or a farm right next to you) always get their particles. */
    private static final double NEAR_DESTROY_SQ = 8.0 * 8.0;
    private static boolean destroyNear;

    private Particles() {
    }

    public static void init() {
        Config.onChange(cfg -> ParticleLimiter.apply(cfg.particles));
        Hooks.onClientTick(() -> tick++);
        Hooks.onLevelChange(level -> {
            ParticleLimiter.clear();
            ParticleCollisions.clearAll();
        });
    }

    public static int tick() {
        return tick;
    }

    public static boolean cacheLight() {
        return ParticleLimiter.cacheLight && ParticleLimiter.on();
    }

    // ---- called by the mixins (render thread)

    /** ParticleEngine.createParticle HEAD. True = refuse (return null). */
    public static boolean createParticle(ParticleOptions options, double x, double y, double z) {
        return ParticleLimiter.refuseNew(ParticleKind.of(options.getType()), x, y, z);
    }

    /** Saved and restored around createParticle, in case a particle is made while another one is being made. */
    public static int pendingKind() {
        return ParticleLimiter.pendingKind;
    }

    public static void setPendingKind(int kind) {
        ParticleLimiter.pendingKind = kind;
    }

    /** ParticleEngine.add HEAD. True = do not add. */
    public static boolean add(Particle particle) {
        int pending = ParticleLimiter.pendingKind;
        ParticleLimiter.pendingKind = -1;
        boolean fromCreate = pending >= 0;
        int kind = fromCreate ? pending : ParticleKind.of(particle);
        return ParticleLimiter.refuseAdd(particle, (ParticleData) particle, kind, fromCreate);
    }

    public static void setForced(boolean forced) {
        ParticleLimiter.forced = forced;
    }

    public static void beginImportant() {
        ParticleLimiter.important++;
    }

    public static void endImportant() {
        if (ParticleLimiter.important > 0) {
            ParticleLimiter.important--;
        }
    }

    /** ClientLevel.addDestroyBlockEffect HEAD: a block was broken. */
    public static void beginDestroy(BlockPos pos) {
        Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        destroyNear = pos.distToCenterSqr(c.x, c.y, c.z) <= NEAR_DESTROY_SQ;
        if (destroyNear) {
            ParticleLimiter.important++;
        }
    }

    public static void endDestroy() {
        if (destroyNear) {
            destroyNear = false;
            endImportant();
        }
    }

    public static void beginRecount() {
        ParticleLimiter.beginRecount();
    }

    public static void recount(Particle particle) {
        ParticleLimiter.recount((ParticleData) particle);
    }

    public static void endRecount() {
        ParticleLimiter.endRecount();
    }

    public static void clear() {
        ParticleLimiter.clear();
    }
}
