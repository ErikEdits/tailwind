package com.erikedits.tailwind.mixin.clientwork.tick;

import com.erikedits.tailwind.clientwork.ItemTicks;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Light client tick for dropped items that are not drawn and whose moves the server sends anyway (see
 * {@link ItemTicks}): only what vanilla's item tick does besides moving (pickup delay, age). The old position was
 * already saved by ClientLevel.tickNonPassenger; on the server (integrated server) nothing changes.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Shadow
    private int age;

    @Shadow
    private int pickupDelay;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void tailwind$lightTick(CallbackInfo ci) {
        if (ItemTicks.lightTick((ItemEntity) (Object) this)) {
            if (this.pickupDelay > 0 && this.pickupDelay != 32767) {
                this.pickupDelay--;
            }
            if (this.age != -32768) {
                this.age++;
            }
            ci.cancel();
        }
    }
}
