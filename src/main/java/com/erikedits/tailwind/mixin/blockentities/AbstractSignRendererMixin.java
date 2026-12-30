package com.erikedits.tailwind.mixin.blockentities;

import com.erikedits.tailwind.blockentities.SignTextLod;
import com.erikedits.tailwind.config.Config;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sign text level of detail (see SignTextLod): far signs without text, the hidden side not drawn, empty lines
 * not submitted. Works the same with ImmediatelyFast's sign text buffering (it reads the same render state).
 */
@Mixin(AbstractSignRenderer.class)
public abstract class AbstractSignRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/SignBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/SignRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
            at = @At("RETURN"))
    private void tailwind$textLod(SignBlockEntity sign, SignRenderState state, float partialTick, Vec3 camera,
                                 ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling, CallbackInfo ci) {
        SignTextLod.apply(sign, state, camera);
    }

    @WrapWithCondition(method = "submitSignText",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitText(Lcom/mojang/blaze3d/vertex/PoseStack;FFLnet/minecraft/util/FormattedCharSequence;ZLnet/minecraft/client/gui/Font$DisplayMode;IIII)V"))
    private boolean tailwind$skipEmptyLine(SubmitNodeCollector collector, PoseStack poseStack, float x, float y,
                                          FormattedCharSequence text, boolean shadow, Font.DisplayMode mode,
                                          int light, int color, int background, int outline) {
        return !Config.enabled() || !SignTextLod.isEmpty(text);
    }
}
