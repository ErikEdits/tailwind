package com.erikedits.tailwind.mixin.baked;

import com.erikedits.tailwind.baked.BakedSprites;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceList;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * The block atlas also gets the chest, shulker box and bed entity textures (read from the same files as their own
 * atlases, so resource packs apply), for the baked block entity models. Added after the packs' own sources.
 */
@Mixin(SpriteSourceList.class)
public abstract class SpriteSourceListMixin {
    @Shadow
    @Final
    private List<SpriteSource> sources;

    @Inject(method = "load", at = @At("RETURN"))
    private static void tailwind$addBakedSprites(ResourceManager resourceManager, Identifier atlas, CallbackInfoReturnable<SpriteSourceList> cir) {
        if (AtlasIds.BLOCKS.equals(atlas)) {
            ((SpriteSourceListMixin) (Object) cir.getReturnValue()).sources.addAll(BakedSprites.sources());
        }
    }
}
