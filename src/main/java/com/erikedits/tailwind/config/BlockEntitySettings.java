package com.erikedits.tailwind.config;

/**
 * Settings section "blockEntities" (config file key, lang keys tailwind.option.blockEntities.&lt;field&gt;).
 * Area "blockentities": block entity distances and detail (chests, signs, banners, spawners ...).
 *
 * Read on the hot path only through the caches in com.erikedits.tailwind.blockentities (filled by a
 * Config.onChange listener), not field by field.
 *
 * Distances: vanilla draws every block entity up to 64 blocks away, so 64 means "like vanilla".
 */
public final class BlockEntitySettings {
    // ---- distances per kind

    /** Chests, trapped/ender/copper chests and shulker boxes (that are drawn as block entities). */
    @Option(min = 8, max = 64, step = 4, unit = "blocks", special = 64, group = "be_distance")
    public int storageDistance = 64;

    /** Sign boards (wall, standing and hanging signs). */
    @Option(min = 8, max = 64, step = 4, unit = "blocks", special = 64)
    public int signDistance = 48;

    /** Sign text: beyond this the board is drawn without its text (nobody can read it there anyway). */
    @Option(min = 4, max = 64, step = 2, unit = "blocks", special = 64)
    public int signTextDistance = 24;

    @Option(min = 8, max = 64, step = 4, unit = "blocks", special = 64)
    public int bannerDistance = 48;

    /** Mob heads and player heads. */
    @Option(min = 8, max = 64, step = 4, unit = "blocks", special = 64)
    public int headDistance = 48;

    /** Beds (that are drawn as block entities). */
    @Option(min = 8, max = 64, step = 4, unit = "blocks", special = 64)
    public int bedDistance = 48;

    /** The spinning mob inside spawners and trial spawners, and the item in vaults. The cage is a normal block. */
    @Option(min = 8, max = 64, step = 4, unit = "blocks", special = 64)
    public int spawnerDistance = 32;

    /** Bells, lecterns, enchanting tables, campfire items, shelves, decorated pots, suspicious sand/gravel, copper golem statues. */
    @Option(min = 8, max = 64, step = 4, unit = "blocks", special = 64)
    public int decorationDistance = 48;

    /** Conduits. Beacon beams, end portals and end gateways are never changed. */
    @Option(min = 8, max = 64, step = 4, unit = "blocks", special = 64)
    public int conduitDistance = 64;

    // ---- culling

    /**
     * Skip block entities outside the field of view. Vanilla only checks whole 16x16x16 sections.
     * Not used when EntityCulling is installed (it does the same) or while an Iris shader pack is on.
     */
    @Option(group = "be_culling")
    public boolean frustumCulling = true;
}
