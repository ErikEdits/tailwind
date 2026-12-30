package com.erikedits.tailwind.mixin.clientwork.probe;

import com.erikedits.tailwind.clientwork.Probe;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Diagnostic: how long starting a sound takes on the main thread, and the wait for the sound thread in it. */
@Mixin(SoundEngine.class)
public abstract class ProbeSoundEngineMixin {
    @Inject(method = "play", at = @At("HEAD"), require = 0)
    private void tailwind$playBegin(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        Probe.begin(Probe.SOUND_PLAY);
    }

    @Inject(method = "play", at = @At("RETURN"), require = 0)
    private void tailwind$playEnd(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        Probe.end(Probe.SOUND_PLAY);
        if (Probe.on && cir.getReturnValue() != null) {
            Probe.SOUND_RESULTS[cir.getReturnValue().ordinal()]++;
        }
    }

    @Inject(method = "play", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;"), require = 0)
    private void tailwind$joinBegin(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        Probe.begin(Probe.SOUND_JOIN);
    }

    @Inject(method = "play", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;", shift = At.Shift.AFTER), require = 0)
    private void tailwind$joinEnd(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        Probe.end(Probe.SOUND_JOIN);
    }
}
