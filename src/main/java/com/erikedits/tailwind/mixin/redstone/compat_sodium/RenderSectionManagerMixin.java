package com.erikedits.tailwind.mixin.redstone.compat_sodium;

import com.erikedits.tailwind.redstone.SodiumRebuilds;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkUpdateTypes;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sodium's scheduleRebuild: Sodium has already cleared its copy of the section's blocks (so neighbours always mesh
 * against current blocks) and is about to mark the section for a rebuild. Busy sections are held back here and
 * handed over later by SodiumRebuilds.tick() (see SodiumRebuilds).
 */
@Mixin(value = RenderSectionManager.class, remap = false)
public abstract class RenderSectionManagerMixin implements SodiumRebuilds.Manager {
    @Shadow
    private boolean upgradePendingUpdate(RenderSection section, int updateType) {
        throw new AssertionError();
    }

    @WrapOperation(method = "scheduleRebuild",
            at = @At(value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/RenderSectionManager;upgradePendingUpdate(Lnet/caffeinemc/mods/sodium/client/render/chunk/RenderSection;I)Z"))
    private boolean tailwind$throttle(RenderSectionManager self, RenderSection section, int updateType, Operation<Boolean> original,
                                     int x, int y, int z, boolean playerChanged) {
        if (SodiumRebuilds.hold(self, section, updateType, playerChanged)) {
            return false;
        }
        boolean fresh = original.call(self, section, updateType);
        SodiumRebuilds.accepted(section, fresh);
        return fresh;
    }

    @Override
    public boolean tailwind$requestRebuild(RenderSection section) {
        return upgradePendingUpdate(section, ChunkUpdateTypes.REBUILD);
    }
}
