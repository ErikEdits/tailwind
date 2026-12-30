package com.erikedits.tailwind.mixin.redstone;

import com.erikedits.tailwind.redstone.ClientLight;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Far block light changes in the client world are left to the server's light packets (see ClientLight). */
@Mixin(LevelChunk.class)
public abstract class ClientLightMixin {
    @Shadow
    @Final
    Level level;

    @WrapWithCondition(method = "setBlockState",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/lighting/LevelLightEngine;checkBlock(Lnet/minecraft/core/BlockPos;)V"),
            require = 0)
    private boolean tailwind$farLightFromServer(LevelLightEngine engine, BlockPos pos) {
        return ClientLight.check(this.level, pos);
    }
}
