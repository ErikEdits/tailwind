package com.erikedits.tailwind.mixin.clientwork.probe;

import com.erikedits.tailwind.clientwork.Probe;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Diagnostic: light updates queued by chunk packets and block changes (see Probe). */
@Mixin(LevelRenderer.class)
public abstract class ProbeLevelRendererMixin {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;pollLightUpdates()V"), require = 0)
    private void tailwind$pollBegin(CallbackInfo ci) {
        Probe.begin(Probe.LIGHT_POLL);
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;pollLightUpdates()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$pollEnd(CallbackInfo ci) {
        Probe.end(Probe.LIGHT_POLL);
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/lighting/LevelLightEngine;runLightUpdates()I"), require = 0)
    private void tailwind$runBegin(CallbackInfo ci) {
        Probe.begin(Probe.LIGHT_RUN);
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/lighting/LevelLightEngine;runLightUpdates()I", shift = At.Shift.AFTER), require = 0)
    private void tailwind$runEnd(CallbackInfo ci) {
        Probe.end(Probe.LIGHT_RUN);
    }
}
