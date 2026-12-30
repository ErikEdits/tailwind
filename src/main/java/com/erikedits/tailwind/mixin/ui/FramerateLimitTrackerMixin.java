package com.erikedits.tailwind.mixin.ui;

import com.erikedits.tailwind.ui.AfkBoost;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's idle tracker sees every key, mouse button, scroll and mouse movement: the AFK boost uses the same signal. */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateLimitTrackerMixin {
    @Inject(method = "onInputReceived", at = @At("HEAD"))
    private void tailwind$input(CallbackInfo ci) {
        AfkBoost.onInput();
    }
}
