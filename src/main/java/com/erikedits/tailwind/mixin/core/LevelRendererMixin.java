package com.erikedits.tailwind.mixin.core;

import com.erikedits.tailwind.core.Hooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** World join / change / leave: every area clears its caches. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "setLevel", at = @At("HEAD"))
    private void tailwind$levelChange(@Nullable ClientLevel level, CallbackInfo ci) {
        Hooks.levelChange(level);
    }
}
