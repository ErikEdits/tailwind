package com.erikedits.tailwind.mixin.clientwork.probe;

import com.erikedits.tailwind.clientwork.Probe;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Diagnostic timing of the frame phases (see Probe); only a boolean check while the probe is off. */
@Mixin(Minecraft.class)
public abstract class ProbeMinecraftMixin {
    // ---- runTick

    @Inject(method = "runTick", at = @At("HEAD"), require = 0)
    private void tailwind$runTickBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.RUN_TICK);
    }

    @Inject(method = "runTick", at = @At("RETURN"), require = 0)
    private void tailwind$runTickEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.RUN_TICK);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketProcessor;processQueuedPackets()V"), require = 0)
    private void tailwind$packetsBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.PACKETS);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketProcessor;processQueuedPackets()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$packetsEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.PACKETS);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runAllTasks()V"), require = 0)
    private void tailwind$tasksBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.TASKS);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runAllTasks()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$tasksEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.TASKS);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureManager;tick()V"), require = 0)
    private void tailwind$texturesBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.TEXTURES);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureManager;tick()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$texturesEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.TEXTURES);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;executePendingTasks()V"), require = 0)
    private void tailwind$gpuBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.GPU_ASYNC);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;executePendingTasks()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$gpuEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.GPU_ASYNC);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;updateSource(Lnet/minecraft/client/Camera;)V"), require = 0)
    private void tailwind$sourceBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.SOUND_SOURCE);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;updateSource(Lnet/minecraft/client/Camera;)V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$sourceEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.SOUND_SOURCE);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"), require = 0)
    private void tailwind$renderBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.RENDER);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$renderEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.RENDER);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V"), require = 0)
    private void tailwind$blitBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.BLIT);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$blitEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.BLIT);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay(Lcom/mojang/blaze3d/TracyFrameCapture;)V"), require = 0)
    private void tailwind$displayBegin(boolean renderLevel, CallbackInfo ci) {
        Probe.begin(Probe.DISPLAY);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay(Lcom/mojang/blaze3d/TracyFrameCapture;)V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$displayEnd(boolean renderLevel, CallbackInfo ci) {
        Probe.end(Probe.DISPLAY);
    }

    // ---- tick

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void tailwind$tickBegin(CallbackInfo ci) {
        Probe.begin(Probe.TICK);
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void tailwind$tickEnd(CallbackInfo ci) {
        Probe.end(Probe.TICK);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V"), require = 0)
    private void tailwind$entitiesBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_ENTITIES);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$entitiesEnd(CallbackInfo ci) {
        Probe.end(Probe.T_ENTITIES);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickBlockEntities()V"), require = 0)
    private void tailwind$blockEntitiesBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_BLOCK_ENTITIES);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickBlockEntities()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$blockEntitiesEnd(CallbackInfo ci) {
        Probe.end(Probe.T_BLOCK_ENTITIES);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/MusicManager;tick()V"), require = 0)
    private void tailwind$musicBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_MUSIC);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/MusicManager;tick()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$musicEnd(CallbackInfo ci) {
        Probe.end(Probe.T_MUSIC);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;tick(Z)V"), require = 0)
    private void tailwind$soundBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_SOUND);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;tick(Z)V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$soundEnd(CallbackInfo ci) {
        Probe.end(Probe.T_SOUND);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tick(Ljava/util/function/BooleanSupplier;)V"), require = 0)
    private void tailwind$levelBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_LEVEL);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tick(Ljava/util/function/BooleanSupplier;)V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$levelEnd(CallbackInfo ci) {
        Probe.end(Probe.T_LEVEL);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;animateTick(III)V"), require = 0)
    private void tailwind$animateBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_ANIMATE);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;animateTick(III)V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$animateEnd(CallbackInfo ci) {
        Probe.end(Probe.T_ANIMATE);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;tick()V"), require = 0)
    private void tailwind$particlesBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_PARTICLES);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;tick()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$particlesEnd(CallbackInfo ci) {
        Probe.end(Probe.T_PARTICLES);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;tick()V"), require = 0)
    private void tailwind$gameRendererBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_GAME_RENDERER);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;tick()V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$gameRendererEnd(CallbackInfo ci) {
        Probe.end(Probe.T_GAME_RENDERER);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;tick(Z)V"), require = 0)
    private void tailwind$guiBegin(CallbackInfo ci) {
        Probe.begin(Probe.T_GUI);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;tick(Z)V", shift = At.Shift.AFTER), require = 0)
    private void tailwind$guiEnd(CallbackInfo ci) {
        Probe.end(Probe.T_GUI);
    }
}
