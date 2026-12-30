package com.erikedits.tailwind.mixin.clientwork.tick.no_lithium;

import com.erikedits.tailwind.clientwork.ItemTicks;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts the entities of the client level that can be bumped into (for {@link ItemTicks#nothingToBumpInto}). */
@Mixin(targets = "net.minecraft.client.multiplayer.ClientLevel$EntityCallbacks")
public abstract class ClientLevelCallbacksMixin {
    @Inject(method = "onTrackingStart(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
    private void tailwind$tracked(Entity entity, CallbackInfo ci) {
        ItemTicks.tracked(entity);
    }

    @Inject(method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
    private void tailwind$untracked(Entity entity, CallbackInfo ci) {
        ItemTicks.untracked(entity);
    }
}
