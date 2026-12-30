package com.erikedits.tailwind.mixin.baked.compat_sodium;

import com.erikedits.tailwind.baked.BakedLight;
import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sodium: baked quads get the light their block entity renderer would use (see BakedLight). */
@Mixin(value = AbstractBlockRenderContext.class, remap = false)
public abstract class AbstractBlockRenderContextMixin {
    @Shadow
    protected BlockAndTintGetter level;
    @Shadow
    protected BlockState state;
    @Shadow
    protected BlockPos pos;
    @Shadow
    @Final
    protected QuadLightData quadLightData;

    // the target names no descriptor: it has Minecraft types, which are not remapped in a remap = false target
    @Inject(method = "shadeQuad", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/caffeinemc/mods/sodium/client/model/light/LightPipeline;calculate"))
    private void tailwind$rendererLight(CallbackInfo ci) {
        BlockState s = this.state;
        if (s != null && s.hasBlockEntity()) {
            int l = BakedLight.of(s, this.level, this.pos);
            if (l != -1) {
                int[] lm = this.quadLightData.lm;
                lm[0] = l;
                lm[1] = l;
                lm[2] = l;
                lm[3] = l;
            }
        }
    }
}
