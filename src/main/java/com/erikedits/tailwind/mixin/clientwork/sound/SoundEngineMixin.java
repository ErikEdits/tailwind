package com.erikedits.tailwind.mixin.clientwork.sound;

import com.erikedits.tailwind.clientwork.AsyncChannels;
import com.erikedits.tailwind.clientwork.Sounds;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.audio.Library;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.CompletableFuture;

/** Async sound start (see Sounds): the main thread no longer waits for the sound thread for every new sound. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @WrapOperation(method = "play",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/sounds/ChannelAccess;createHandle(Lcom/mojang/blaze3d/audio/Library$Pool;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<ChannelAccess.ChannelHandle> tailwind$asyncHandle(ChannelAccess access, Library.Pool pool,
                                                                              Operation<CompletableFuture<ChannelAccess.ChannelHandle>> original) {
        if (pool == Library.Pool.STATIC && Sounds.asyncStart()) {
            Sounds.ASYNC_STARTS.inc();
            return CompletableFuture.completedFuture(((AsyncChannels) access).tailwind$createHandleNow(pool));
        }
        return original.call(access, pool);
    }
}
