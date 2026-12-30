package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.baked.BakedSprites;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

/**
 * A resource pack texture of an odd size (not a multiple of 2^mip levels) would lower the mip levels of the whole
 * block atlas. Such added textures are dropped again; that type then simply keeps its block entity renderer.
 */
@Mixin(SpriteLoader.class)
public abstract class SpriteLoaderMixin {
    @Shadow
    @Final
    private Identifier location;

    @ModifyVariable(method = "stitch", at = @At("HEAD"), argsOnly = true)
    private List<SpriteContents> tailwind$dropOddBakedSprites(List<SpriteContents> list, @Local(argsOnly = true) int mipLevels) {
        if (!TextureAtlas.LOCATION_BLOCKS.equals(location) || mipLevels <= 0) {
            return list;
        }
        int need = 1 << mipLevels;
        List<SpriteContents> out = null;
        for (int i = 0; i < list.size(); i++) {
            SpriteContents c = list.get(i);
            boolean drop = BakedSprites.isOurs(c.name())
                    && Math.min(Integer.lowestOneBit(c.width()), Integer.lowestOneBit(c.height())) < need;
            if (drop && out == null) {
                out = new ArrayList<>(list.subList(0, i));
            }
            if (drop) {
                Tailwind.LOG.info("Tailwind: {} ({}x{}) would lower the block atlas mip levels; it stays with its block entity renderer",
                        c.name(), c.width(), c.height());
                c.close();
            } else if (out != null) {
                out.add(c);
            }
        }
        return out != null ? out : list;
    }
}
