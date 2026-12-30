package com.erikedits.tailwind.mixin.entities;

import com.erikedits.tailwind.entities.Entities;
import com.erikedits.tailwind.entities.TickThrottle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client entity ticks (timing + tick throttle for mobs that are not drawn) and block changes (occlusion cache).
 */
@Mixin(value = ClientLevel.class, priority = 900) // the light tick runs before EntityCulling's tick culling
public abstract class ClientLevelMixin {
    @Inject(method = "tickEntities", at = @At("HEAD"))
    private void tailwind$beginTicks(CallbackInfo ci) {
        TickThrottle.beginEntityTicks();
    }

    @Inject(method = "tickEntities", at = @At("RETURN"))
    private void tailwind$endTicks(CallbackInfo ci) {
        TickThrottle.endEntityTicks();
    }

    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void tailwind$throttle(Entity entity, CallbackInfo ci) {
        if (TickThrottle.lightTick(entity)) {
            ci.cancel();
        }
    }

    @Inject(method = "setBlocksDirty", at = @At("HEAD"))
    private void tailwind$blockChanged(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        if (oldState.isSolidRender() != newState.isSolidRender()) {
            Entities.opaqueBlockChanged(pos);
        }
    }
}
