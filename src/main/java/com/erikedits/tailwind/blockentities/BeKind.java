package com.erikedits.tailwind.blockentities;

import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Kinds of block entities with their own distance setting. The kind of a type is computed once and kept in a
 * field of the BlockEntityType (see BlockEntityTypeMixin), so the per-frame lookup is one field read.
 */
public final class BeKind {
    /** Not touched by this area (moving pistons, beacons, end portals, structure blocks, modded types ...). */
    public static final int NONE = 0;
    public static final int STORAGE = 1;
    public static final int SIGN = 2;
    public static final int BANNER = 3;
    public static final int HEAD = 4;
    public static final int BED = 5;
    public static final int SPAWNER = 6;
    public static final int DECORATION = 7;
    public static final int CONDUIT = 8;
    public static final int COUNT = 9;

    /** Lazily cached kind, added to BlockEntityType by the mixin. */
    public interface Holder {
        int tailwind$kind();

        void tailwind$setKind(int kind);
    }

    private BeKind() {
    }

    public static int of(BlockEntityType<?> type) {
        Holder h = (Holder) type;
        int k = h.tailwind$kind();
        if (k < 0) {
            k = compute(type);
            h.tailwind$setKind(k);
        }
        return k;
    }

    private static int compute(BlockEntityType<?> t) {
        if (t == BlockEntityType.CHEST || t == BlockEntityType.TRAPPED_CHEST || t == BlockEntityType.ENDER_CHEST
                || t == BlockEntityType.SHULKER_BOX) {
            return STORAGE;
        }
        if (t == BlockEntityType.SIGN || t == BlockEntityType.HANGING_SIGN) {
            return SIGN;
        }
        if (t == BlockEntityType.BANNER) {
            return BANNER;
        }
        if (t == BlockEntityType.SKULL) {
            return HEAD;
        }
        if (t == BlockEntityType.BED) {
            return BED;
        }
        if (t == BlockEntityType.MOB_SPAWNER || t == BlockEntityType.TRIAL_SPAWNER || t == BlockEntityType.VAULT) {
            return SPAWNER;
        }
        if (t == BlockEntityType.BELL || t == BlockEntityType.LECTERN || t == BlockEntityType.ENCHANTING_TABLE
                || t == BlockEntityType.CAMPFIRE || t == BlockEntityType.SHELF || t == BlockEntityType.DECORATED_POT
                || t == BlockEntityType.BRUSHABLE_BLOCK || t == BlockEntityType.COPPER_GOLEM_STATUE) {
            return DECORATION;
        }
        if (t == BlockEntityType.CONDUIT) {
            return CONDUIT;
        }
        return NONE;
    }
}
