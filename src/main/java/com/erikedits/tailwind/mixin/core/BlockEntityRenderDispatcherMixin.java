package com.erikedits.tailwind.mixin.core;

import com.erikedits.tailwind.core.BlockEntityGate;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The block entity gate (see BlockEntityGate). Runs after vanilla's own checks (renderer, level, distance)
 * and before the render state is made. Used by vanilla and by Sodium's block entity pass alike.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @Inject(method = "prepare", at = @At("RETURN"))
    private void tailwind$beginFrame(Camera camera, CallbackInfo ci) {
        BlockEntityGate.beginFrame(camera);
    }

    @Inject(method = "tryExtractRenderState",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;createRenderState()Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;"),
            cancellable = true)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void tailwind$gate(
            E blockEntity, float partialTick, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling,
            CallbackInfoReturnable<S> cir) {
        if (BlockEntityGate.skip(blockEntity)) {
            cir.setReturnValue(null);
        }
    }
}
