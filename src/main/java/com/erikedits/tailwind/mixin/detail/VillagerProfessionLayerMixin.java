package com.erikedits.tailwind.mixin.detail;

import com.erikedits.tailwind.detail.Detail;
import com.erikedits.tailwind.detail.DetailState;
import com.erikedits.tailwind.detail.Layers;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Villagers and zombie villagers.
 *
 * 1. The level badge (the small stone/iron/gold/emerald/diamond patch on the belt) is a full extra model pass
 *    with a nearly empty texture; it is skipped beyond the "small details" distance.
 * 2. Vanilla builds the three texture names of every villager every frame ("textures/entity/villager/" +
 *    kind + "/" + name + ".png", plus path validation, an Optional and a lambda), so the render type lookup
 *    then has to hash a brand-new string. The names only depend on the biome type / profession / level, so
 *    they are cached per layer (keys are the registry holders, which never change while a world is loaded).
 *    The render type lookup itself stays vanilla, so texture mods (ETF) still see every call.
 */
@Mixin(VillagerProfessionLayer.class)
public abstract class VillagerProfessionLayerMixin {
    @Unique
    private final Reference2ObjectOpenHashMap<Object, Identifier> tailwind$typeIds = new Reference2ObjectOpenHashMap<>();
    @Unique
    private final Reference2ObjectOpenHashMap<Object, Identifier> tailwind$professionIds = new Reference2ObjectOpenHashMap<>();
    @Unique
    private final Reference2ObjectOpenHashMap<Object, Identifier> tailwind$levelIds = new Reference2ObjectOpenHashMap<>();
    @Unique
    private int tailwind$cacheLevel = -1;

    @WrapWithCondition(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/layers/VillagerProfessionLayer;renderColoredCutoutModel(Lnet/minecraft/client/model/Model;Lnet/minecraft/resources/Identifier;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;II)V",
                    ordinal = 2))
    private boolean tailwind$levelBadge(Model<?> model, Identifier texture, PoseStack poseStack, SubmitNodeCollector collector,
                                       int light, LivingEntityRenderState state, int color, int order) {
        double d = Layers.effectiveDistSq(state);
        if (d >= 0 && d >= DetailState.smallSq) {
            Layers.SKIPPED.inc();
            return false;
        }
        return true;
    }

    @WrapOperation(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/layers/VillagerProfessionLayer;getIdentifier(Ljava/lang/String;Lnet/minecraft/core/Holder;)Lnet/minecraft/resources/Identifier;"))
    private Identifier tailwind$holderTexture(VillagerProfessionLayer<?, ?> self, String kind, Holder<?> holder, Operation<Identifier> original) {
        if (!DetailState.villagerTextureCache) {
            return original.call(self, kind, holder);
        }
        Reference2ObjectOpenHashMap<Object, Identifier> map = "type".equals(kind) ? tailwind$typeIds : tailwind$professionIds;
        Identifier id = map.get(holder);
        if (id == null) {
            id = original.call(self, kind, holder);
            tailwind$put(map, holder, id);
        }
        return id;
    }

    @WrapOperation(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/layers/VillagerProfessionLayer;getIdentifier(Ljava/lang/String;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/resources/Identifier;"))
    private Identifier tailwind$levelTexture(VillagerProfessionLayer<?, ?> self, String kind, Identifier level, Operation<Identifier> original) {
        if (!DetailState.villagerTextureCache) {
            return original.call(self, kind, level);
        }
        Identifier id = tailwind$levelIds.get(level);
        if (id == null) {
            id = original.call(self, kind, level);
            tailwind$put(tailwind$levelIds, level, id);
        }
        return id;
    }

    /** Adds a cache entry; a new world (new registries, new holders) starts with empty caches. */
    @Unique
    private void tailwind$put(Reference2ObjectOpenHashMap<Object, Identifier> map, Object key, Identifier id) {
        int level = Detail.levelGeneration();
        if (level != tailwind$cacheLevel) {
            tailwind$typeIds.clear();
            tailwind$professionIds.clear();
            tailwind$levelIds.clear();
            tailwind$cacheLevel = level;
        }
        if (map.size() < 256) {
            map.put(key, id);
        }
    }
}
