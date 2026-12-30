package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.BakedModels;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The block models of a resource reload are in place: skip states a resource pack gives a real block model. */
@Mixin(ModelManager.class)
public abstract class ModelManagerMixin {
    @Inject(method = "apply", at = @At("TAIL"))
    private void tailwind$checkBlockModels(CallbackInfo ci) {
        BakedModels.onBlockModelsReloaded();
    }
}
