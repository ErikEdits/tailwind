package com.erikedits.tailwind.mixin.clientwork.tick.no_lithium;

import com.erikedits.tailwind.clientwork.ItemTicks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Skips the entity search of Entity.collide on the client when it can only find nothing (no entity that can be
 * bumped into in the level, see {@link ItemTicks}). Not applied with Lithium, which replaces this call itself.
 */
@Mixin(Entity.class)
public abstract class EntityCollideMixin {
    @WrapOperation(method = "collide",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> tailwind$skipEmptySearch(Level level, Entity entity, AABB box, Operation<List<VoxelShape>> original) {
        if (ItemTicks.nothingToBumpInto(level, entity)) {
            return List.of();
        }
        return original.call(level, entity, box);
    }
}
