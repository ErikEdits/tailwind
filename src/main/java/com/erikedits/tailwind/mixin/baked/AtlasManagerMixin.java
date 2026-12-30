package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.BakedModels;
import net.minecraft.client.resources.model.AtlasManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The atlases of a resource reload are uploaded: make the baked models from the new block atlas sprites. */
@Mixin(AtlasManager.class)
public abstract class AtlasManagerMixin {
    @Inject(method = "updateSpriteMaps", at = @At("TAIL"))
    private void tailwind$bakeModels(CallbackInfo ci) {
        BakedModels.onAtlasReloaded();
    }
}
