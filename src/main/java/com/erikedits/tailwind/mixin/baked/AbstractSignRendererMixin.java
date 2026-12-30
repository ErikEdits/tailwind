package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.Baked;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A baked sign's board is part of the chunk mesh: the sign renderer only draws the text. */
@Mixin(AbstractSignRenderer.class)
public abstract class AbstractSignRendererMixin {
    @WrapWithCondition(method = "submitSignWithText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/AbstractSignRenderer;submitSign(Lcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/level/block/state/properties/WoodType;Lnet/minecraft/client/model/Model$Simple;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
    private boolean tailwind$skipBakedBoard(AbstractSignRenderer self, PoseStack pose, int light, WoodType wood, Model.Simple model,
                                           ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling, SubmitNodeCollector collector,
                                           @Local(argsOnly = true) SignRenderState state) {
        return !Baked.signBoardBaked(state.blockState);
    }
}
