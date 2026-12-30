package com.erikedits.tailwind.mixin.core;

import com.erikedits.tailwind.core.Hooks;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Frame end and client tick events for every area. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void tailwind$frameEnd(boolean renderLevel, CallbackInfo ci) {
        Stats.endFrame();
        Hooks.frameEnd();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void tailwind$tickEnd(CallbackInfo ci) {
        Hooks.clientTick();
    }
}
