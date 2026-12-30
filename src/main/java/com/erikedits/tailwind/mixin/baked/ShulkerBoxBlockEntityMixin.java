package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.Baked;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lid event (someone opens / closes it): the lid will move, so the baked model makes way for the renderer. */
@Mixin(ShulkerBoxBlockEntity.class)
public abstract class ShulkerBoxBlockEntityMixin {
    @Inject(method = "triggerEvent", at = @At("HEAD"))
    private void tailwind$lidEvent(int id, int value, CallbackInfoReturnable<Boolean> cir) {
        if (id == 1) {
            Baked.onLidEvent((BlockEntity) (Object) this, value > 0);
        }
    }
}
