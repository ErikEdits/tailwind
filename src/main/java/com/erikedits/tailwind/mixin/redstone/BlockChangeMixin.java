package com.erikedits.tailwind.mixin.redstone;

import com.erikedits.tailwind.redstone.RebuildThrottle;
import com.erikedits.tailwind.redstone.Redstone;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Block changes on the client become section rebuilds here (vanilla and Sodium alike: Sodium replaces the methods
 * that are called, not these call sites).
 *
 *  - Piston moves / block entities appearing or vanishing are flagged "urgent" for the throttle while their sections
 *    are marked dirty.
 *  - A redstone part that only switches state marks only its own section (vanilla: every section within one block).
 *
 * Also the per-frame start of the redstone area and two cheap timing gauges (light, terrain set-up).
 */
@Mixin(LevelRenderer.class)
public abstract class BlockChangeMixin {
    @Shadow
    private void setSectionDirty(int x, int y, int z, boolean important) {
        throw new AssertionError();
    }

    @Unique
    private long tailwind$lightStart;
    @Unique
    private long tailwind$terrainStart;

    /** blockChanged -&gt; setBlockDirty(pos, important): sections within one block of the changed block. */
    @WrapOperation(method = "blockChanged",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;setBlockDirty(Lnet/minecraft/core/BlockPos;Z)V"))
    private void tailwind$blockChanged(LevelRenderer self, BlockPos pos, boolean important, Operation<Void> original,
                                      BlockGetter level, BlockPos pos2, BlockState oldState, BlockState newState, int flags) {
        int kind = RebuildThrottle.classify(pos, oldState, newState);
        if (kind == RebuildThrottle.CHANGE_OWN_SECTION) {
            RebuildThrottle.OWN_SECTION.inc();
            setSectionDirty(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4, important);
            return;
        }
        RebuildThrottle.urgentChange = kind == RebuildThrottle.CHANGE_URGENT;
        try {
            original.call(self, pos, important);
        } finally {
            RebuildThrottle.urgentChange = false;
        }
    }

    /** Level.setBlock -&gt; ClientLevel.setBlocksDirty -&gt; here: the same sections a second time (when the model differs). */
    @WrapOperation(method = "setBlockDirty(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;setBlocksDirty(IIIIII)V"))
    private void tailwind$modelChanged(LevelRenderer self, int x0, int y0, int z0, int x1, int y1, int z1, Operation<Void> original,
                                      BlockPos pos, BlockState oldState, BlockState newState) {
        int kind = RebuildThrottle.classify(pos, oldState, newState);
        if (kind == RebuildThrottle.CHANGE_OWN_SECTION) {
            setSectionDirty(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4, false);
            return;
        }
        RebuildThrottle.urgentChange = kind == RebuildThrottle.CHANGE_URGENT;
        try {
            original.call(self, x0, y0, z0, x1, y1, z1);
        } finally {
            RebuildThrottle.urgentChange = false;
        }
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void tailwind$beginFrame(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker, boolean renderOutline,
                                    Camera camera, Matrix4f frustumMatrix, Matrix4f projection, Matrix4f cullProjection,
                                    GpuBufferSlice fog, Vector4f fogColor, boolean sky, CallbackInfo ci) {
        Redstone.beginFrame(camera);
    }

    // ---- timing gauges (never required: they must not break the game when another mod moved the calls)

    @Inject(method = "renderLevel", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;pollLightUpdates()V"))
    private void tailwind$lightStart(CallbackInfo ci) {
        tailwind$lightStart = System.nanoTime();
    }

    @Inject(method = "renderLevel", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/lighting/LevelLightEngine;runLightUpdates()I", shift = At.Shift.AFTER))
    private void tailwind$lightEnd(CallbackInfo ci) {
        Redstone.LIGHT_TIME.set((System.nanoTime() - tailwind$lightStart) / 1000);
    }

    @Inject(method = "renderLevel", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;cullTerrain(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;Z)V"))
    private void tailwind$terrainStart(CallbackInfo ci) {
        tailwind$terrainStart = System.nanoTime();
    }

    @Inject(method = "renderLevel", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;compileSections(Lnet/minecraft/client/Camera;)V", shift = At.Shift.AFTER))
    private void tailwind$terrainEnd(CallbackInfo ci) {
        Redstone.TERRAIN_TIME.set((System.nanoTime() - tailwind$terrainStart) / 1000);
    }
}
