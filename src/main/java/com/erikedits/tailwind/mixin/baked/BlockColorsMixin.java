package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.BakedTint;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SignBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chests, shulker boxes, beds and signs get the per-side "entity lighting" tint of their baked quads (see BakedTint). */
@Mixin(BlockColors.class)
public abstract class BlockColorsMixin {
    @Inject(method = "createDefault", at = @At("RETURN"))
    private static void tailwind$bakedTint(CallbackInfoReturnable<BlockColors> cir) {
        BlockColors colors = cir.getReturnValue();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (b instanceof ChestBlock || b instanceof EnderChestBlock || b instanceof ShulkerBoxBlock || b instanceof BedBlock
                    || b instanceof SignBlock) {
                BlockColor previous = ((BlockColorsAccessor) colors).tailwind$blockColors().byId(BuiltInRegistries.BLOCK.getId(b));
                colors.register(new BakedTint(previous), b);
            }
        }
    }
}
