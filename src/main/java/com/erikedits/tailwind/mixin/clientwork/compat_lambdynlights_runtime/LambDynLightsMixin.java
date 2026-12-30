package com.erikedits.tailwind.mixin.clientwork.compat_lambdynlights_runtime;

import com.erikedits.tailwind.clientwork.ItemTicks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.Set;

/**
 * LambDynamicLights removes a light source by walking through all its light sources (removeLightSource), and it
 * calls that for every particle that dies, also when the particle never was a light source. Every dropped item that
 * glows is a light source (a sea pickle farm has thousands of them), so every dying particle walked through
 * thousands of entries. When the source is not in the set there is nothing to remove; one hash lookup tells
 * (LambDynamicLights' own containsLightSource asks the same set the same way). Only applied when LambDynamicLights
 * has this method and field (ClientWorkMixinPlugin checks), so other versions are left alone.
 *
 * Far dropped items: getLuminanceFrom is asked every tick for every entity. For a dropped item farther than
 * clientWork.itemLightDistance it answers 0, so LambDynamicLights drops the item as a light source: no chunk
 * section rebuilds around it while it floats along a water stream, and no place in the light lookup.
 */
@Mixin(targets = "dev.lambdaurora.lambdynlights.LambDynLights", remap = false)
public abstract class LambDynLightsMixin {
    @Shadow
    @Final
    private Set<?> dynamicLightSources;

    @Inject(method = "removeLightSource(Ldev/lambdaurora/lambdynlights/engine/source/EntityDynamicLightSourceBehavior;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void tailwind$nothingToRemove(@Coerce Object source, CallbackInfo ci) {
        if (ItemTicks.quickLightRemove() && !this.dynamicLightSources.contains(source)) {
            ItemTicks.LIGHT_SCANS_SKIPPED.inc();
            ci.cancel();
        }
    }

    @Inject(method = "getLuminanceFrom", at = @At("HEAD"), cancellable = true, require = 0)
    private static void tailwind$farItemNoLight(Entity entity, CallbackInfoReturnable<Integer> cir) {
        if (entity instanceof ItemEntity item && ItemTicks.farItemLight(item)) {
            cir.setReturnValue(0);
        }
    }
}
