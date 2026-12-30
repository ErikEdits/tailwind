package com.erikedits.tailwind.mixin.clientwork.tick;

import com.erikedits.tailwind.clientwork.Ticking;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Every tick of an interpolating entity (every mob, item, minecart the server moves) vanilla adds the entity's own
 * movement since the last step to the interpolation target, but only if the target box is free of collisions. The
 * collision check runs even when the entity did not move by itself (the normal case for mobs on the client): the
 * movement is then exactly zero and adding it changes nothing, whatever the check says. That check is skipped.
 */
@Mixin(InterpolationHandler.class)
public abstract class InterpolationHandlerMixin {
    @Shadow
    @Final
    private Entity entity;

    @ModifyExpressionValue(method = "interpolate",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/InterpolationHandler;previousTickPosition:Lnet/minecraft/world/phys/Vec3;", ordinal = 0))
    private Vec3 tailwind$skipIdleCollision(Vec3 previous) {
        if (previous != null && Ticking.idleInterpolation()) {
            Vec3 now = this.entity.position();
            if (now.x == previous.x && now.y == previous.y && now.z == previous.z) {
                Ticking.IDLE_INTERPOLATION_SKIPPED.inc();
                return null;
            }
        }
        return previous;
    }
}
