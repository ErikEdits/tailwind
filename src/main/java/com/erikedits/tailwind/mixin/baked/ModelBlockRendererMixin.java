package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.BakedLight;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Vanilla chunk mesher, flat lighting (baked models have no ambient occlusion): baked quads get the light their
 * block entity renderer would use (see BakedLight). Also the breaking overlay with Sodium.
 */
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {
    @ModifyVariable(method = "renderModelFaceFlat", argsOnly = true, ordinal = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/BlockAndTintGetter;getShade(Lnet/minecraft/core/Direction;Z)F"))
    private int tailwind$rendererLight(int light, @Local(argsOnly = true) BlockAndTintGetter level,
                                      @Local(argsOnly = true) BlockState state, @Local(argsOnly = true) BlockPos pos) {
        int l = BakedLight.of(state, level, pos);
        return l == -1 ? light : l;
    }
}
