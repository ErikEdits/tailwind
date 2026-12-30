package com.erikedits.tailwind.mixin.baked.compat_fabric_renderer_indigo;

import com.erikedits.tailwind.baked.BakedLight;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Indigo's flat lighting: baked quads get the light their block entity renderer would use (see BakedLight). */
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.AbstractTerrainRenderContext", remap = false)
// Named by string: Fabric API is not a compile dependency.
public abstract class AbstractTerrainRenderContextMixin {
    @ModifyReturnValue(method = "flatLight", at = @At("RETURN"))
    private int tailwind$rendererLight(int light, @Local BlockState state, @Local BlockPos pos) {
        int l = BakedLight.ofCompiling(state, pos);
        return l == -1 ? light : l;
    }
}
