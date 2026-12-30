package com.erikedits.tailwind.config;

/**
 * Settings section "items" (config file key, lang keys tailwind.option.items.&lt;field&gt;).
 * Area "items": dropped items, XP orbs, item frames, maps, display entities.
 *
 * Distances are in blocks from the camera; 0 always means "off" (vanilla behaviour). Everything within
 * {@code com.erikedits.tailwind.items.ItemFilters#FULL_DETAIL} blocks is always drawn like vanilla.
 * Read them on the hot path through {@code com.erikedits.tailwind.items.ItemView} (cached squares), not here.
 */
public final class ItemSettings {
    // ---- dropped items

    /** Per block and item kind: at most this many dropped items are drawn (piles at hoppers, kill chambers). */
    @Option(min = 0, max = 64, step = 1, unit = "count", special = 0, group = "items_dropped")
    public int clumpLimit = 8;

    /** Dropped items farther away than this are not drawn (vanilla: 24 to 40 blocks, depending on settings). */
    @Option(min = 0, max = 96, step = 2, unit = "blocks", special = 0)
    public int dropDistance = 32;

    /** At most this many dropped items per frame, the nearest ones win. 0 = no limit. */
    @Option(min = 0, max = 8000, step = 100, unit = "count", special = 0)
    public int dropBudget = 0;

    // ---- cheaper item models (dropped items, items in frames)

    /** A stack is drawn as up to 5 copies; beyond this distance at most 2, beyond twice the distance 1. */
    @Option(min = 0, max = 64, step = 2, unit = "blocks", special = 0, group = "items_models")
    public int stackCopiesDistance = 16;

    /** Flat items (sprites) beyond this distance are drawn without their 1-pixel edge faces: front and back only. */
    @Option(min = 0, max = 64, step = 2, unit = "blocks", special = 0)
    public int flatDistance = 16;

    /** Enchantment glint of dropped and framed items is left out beyond this distance. */
    @Option(min = 0, max = 64, step = 2, unit = "blocks", special = 0)
    public int glintDistance = 24;

    /**
     * Items whose texture has no see-through pixels are drawn like block items (cutout) instead of being
     * depth-sorted every frame. Looks the same; off while an Iris shader pack is active.
     */
    @Option(group = "items_render")
    public boolean cutoutItems = true;

    /**
     * Item faces are written with reused temporary objects instead of new ones per face (less garbage, fewer
     * garbage-collection stutters). Same values; mostly matters without Sodium.
     */
    @Option
    public boolean reuseQuadMemory = true;

    // ---- experience orbs

    /** Per block: at most this many XP orbs are drawn. */
    @Option(min = 0, max = 64, step = 1, unit = "count", special = 0, group = "items_xp")
    public int orbClumpLimit = 6;

    /** XP orbs farther away than this are not drawn (vanilla: 48 to 80 blocks). */
    @Option(min = 0, max = 128, step = 4, unit = "blocks", special = 0)
    public int orbDistance = 48;

    // ---- item frames (the frame itself is always drawn)

    /** The item inside an item frame is drawn only up to this distance (vanilla: whole render distance). */
    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0, group = "items_frames")
    public int frameItemDistance = 48;

    /** A map inside an item frame is drawn only up to this distance (vanilla: whole render distance). */
    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int mapDistance = 64;

    // ---- display entities (servers use them for decorations and holograms; off by default)

    /** Item displays farther away than this are not drawn. 0 = as the server set it. */
    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0, group = "items_displays")
    public int itemDisplayDistance = 0;

    /** Block displays farther away than this are not drawn. 0 = as the server set it. */
    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int blockDisplayDistance = 0;

    /** Text displays (holograms) farther away than this are not drawn. 0 = as the server set it. */
    @Option(min = 0, max = 256, step = 4, unit = "blocks", special = 0)
    public int textDisplayDistance = 0;
}
