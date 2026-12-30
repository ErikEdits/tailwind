package com.erikedits.tailwind.baked;

import net.caffeinemc.mods.sodium.api.blockentity.BlockEntityRenderHandler;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Sodium: baked block entities are kept out of the section's block entity list through Sodium's render predicate
 * API (asked by Sodium's chunk builder right after the block model, see ChunkBuilderMeshingTaskMixin).
 * Only loaded when Sodium is installed.
 */
final class SodiumBaked {
    private SodiumBaked() {
    }

    static void register() {
        BlockEntityRenderHandler h = BlockEntityRenderHandler.instance();
        h.addRenderPredicate(BlockEntityType.CHEST, (getter, pos, be) -> BakeDecision.sodiumKeepBlockEntity(be, pos));
        h.addRenderPredicate(BlockEntityType.TRAPPED_CHEST, (getter, pos, be) -> BakeDecision.sodiumKeepBlockEntity(be, pos));
        h.addRenderPredicate(BlockEntityType.ENDER_CHEST, (getter, pos, be) -> BakeDecision.sodiumKeepBlockEntity(be, pos));
        h.addRenderPredicate(BlockEntityType.SHULKER_BOX, (getter, pos, be) -> BakeDecision.sodiumKeepBlockEntity(be, pos));
        h.addRenderPredicate(BlockEntityType.BED, (getter, pos, be) -> BakeDecision.sodiumKeepBlockEntity(be, pos));
    }
}
