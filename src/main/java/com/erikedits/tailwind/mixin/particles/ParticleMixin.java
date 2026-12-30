package com.erikedits.tailwind.mixin.particles;

import com.erikedits.tailwind.particles.ParticleCollisions;
import com.erikedits.tailwind.particles.ParticleData;
import com.erikedits.tailwind.particles.Particles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Every particle remembers its Tailwind kind, and the light at its block for the current client tick.
 *
 * Vanilla looks the light up for every particle in every frame (a new BlockPos, a chunk check and two light
 * engine lookups). It is the same block and nearly always the same light within one tick (1/20 s), so the value
 * is kept until the particle enters another block or the next tick starts. Subclasses that call
 * super.getLightColor (flames, glowing particles) use the cached base value; their own changes stay as they are.
 *
 * Moving particles skip the collision search when there is provably nothing to collide with (see
 * ParticleCollisions; same result as vanilla).
 */
@Mixin(Particle.class)
public abstract class ParticleMixin implements ParticleData {
    @Shadow
    protected double x;
    @Shadow
    protected double y;
    @Shadow
    protected double z;

    @Unique
    private int tailwind$kind;
    @Unique
    private long tailwind$lightPos = Long.MIN_VALUE;
    @Unique
    private int tailwind$lightTick;
    @Unique
    private int tailwind$light;

    @Override
    public int tailwind$kind() {
        return tailwind$kind;
    }

    @Override
    public void tailwind$setKind(int kind) {
        tailwind$kind = kind;
    }

    @Override
    public double tailwind$x() {
        return x;
    }

    @Override
    public double tailwind$y() {
        return y;
    }

    @Override
    public double tailwind$z() {
        return z;
    }

    @WrapOperation(method = "getLightColor",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int tailwind$cachedLight(BlockAndTintGetter level, BlockPos pos, Operation<Integer> original) {
        if (!Particles.cacheLight()) {
            return original.call(level, pos);
        }
        long key = pos.asLong();
        int tick = Particles.tick();
        if (key != tailwind$lightPos || tick != tailwind$lightTick) {
            tailwind$light = original.call(level, pos);
            tailwind$lightPos = key;
            tailwind$lightTick = tick;
        }
        return tailwind$light;
    }

    @WrapOperation(method = "move",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;collideBoundingBox(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 tailwind$freeMove(Entity entity, Vec3 movement, AABB box, Level level, List<?> colliders,
                                  Operation<Vec3> original) {
        if (entity == null && colliders.isEmpty() && ParticleCollisions.on()
                && ParticleCollisions.free(level, box, movement.x, movement.y, movement.z)) {
            return movement;
        }
        return original.call(entity, movement, box, level, colliders);
    }
}
