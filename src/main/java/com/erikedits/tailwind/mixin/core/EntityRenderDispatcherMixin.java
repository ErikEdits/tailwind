package com.erikedits.tailwind.mixin.core;

import com.erikedits.tailwind.core.EntityGate;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The entity gate: vanilla's "draw it" goes through Tailwind's filters (see EntityGate). */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "prepare", at = @At("RETURN"))
    private void tailwind$beginFrame(Camera camera, Entity crosshairPickEntity, CallbackInfo ci) {
        EntityGate.beginFrame(camera, crosshairPickEntity);
    }

    /** ModifyReturnValue, not a cancellable inject: no callback object for each of thousands of entities a frame. */
    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean tailwind$gate(boolean draw, @Local(argsOnly = true) Entity entity) {
        return draw && !EntityGate.skip(entity);
    }
}
