package com.erikedits.tailwind.mixin.redstone.no_sodium;

import com.erikedits.tailwind.redstone.VanillaRebuilds;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's per-frame rebuild loop: busy sections wait for their interval (their dirty flag stays set), and are
 * never compiled synchronously inside the frame.
 */
@Mixin(LevelRenderer.class)
public abstract class CompileSectionsMixin {
    @Inject(method = "compileSections", at = @At("HEAD"))
    private void tailwind$begin(Camera camera, CallbackInfo ci) {
        VanillaRebuilds.beginCompile();
    }

    @Inject(method = "compileSections", at = @At("RETURN"))
    private void tailwind$end(Camera camera, CallbackInfo ci) {
        VanillaRebuilds.endCompile();
    }

    @WrapOperation(method = "compileSections",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;isDirty()Z"))
    private boolean tailwind$isDirty(SectionRenderDispatcher.RenderSection section, Operation<Boolean> original) {
        return VanillaRebuilds.isDirty(section, original.call(section));
    }

    @WrapOperation(method = "compileSections",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher;rebuildSectionSync(Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;Lnet/minecraft/client/renderer/chunk/RenderRegionCache;)V"))
    private void tailwind$noSyncBuild(SectionRenderDispatcher dispatcher, SectionRenderDispatcher.RenderSection section,
                                     RenderRegionCache cache, Operation<Void> original) {
        if (VanillaRebuilds.buildAsync(section)) {
            section.rebuildSectionAsync(cache);
        } else {
            original.call(dispatcher, section, cache);
        }
    }
}
