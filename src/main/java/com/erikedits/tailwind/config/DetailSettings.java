package com.erikedits.tailwind.config;

/**
 * Settings section "detail" (config file key, lang keys tailwind.option.detail.&lt;field&gt;).
 * Area "detail": shadows, name tags, layers/equipment at distance, animation LOD, far-entity client work.
 *
 * Add public fields with an @{@link Option} annotation and a default value. Read them on the hot path
 * as Config.get().detail.field (plain field reads, no locking).
 *
 * Distances are in blocks from the camera. Every feature only ever removes work for things that are far away;
 * everything closer than the set distance is drawn exactly like vanilla.
 */
public final class DetailSettings {
    // ---- shadows

    /** Mob shadows fade out and stop at this distance (vanilla: they fade out until 16 blocks). 16 = vanilla. */
    @Option(group = "detail_shadows", min = 0, max = 16, step = 1, unit = "blocks", special = 16)
    public int shadowDistance = 16;

    /** Same for dropped items and experience orbs. 16 = vanilla. */
    @Option(min = 0, max = 16, step = 1, unit = "blocks", special = 16)
    public int itemShadowDistance = 16;

    /** At most this many shadows per frame, the nearest ones win. 0 = no limit. */
    @Option(min = 0, max = 512, step = 8, unit = "count", special = 0)
    public int maxShadows = 0;

    // ---- name tags

    /** Name tags of mobs, armor stands and other non-player entities end at this distance. 64 = vanilla. */
    @Option(group = "detail_nametags", min = 4, max = 64, step = 2, unit = "blocks", special = 64)
    public int nameTagDistance = 24;

    /** Name tags of other players end at this distance. 64 = vanilla. */
    @Option(min = 4, max = 64, step = 2, unit = "blocks", special = 64)
    public int playerNameTagDistance = 64;

    /** At most this many name tags per frame, the nearest ones win. 0 = no limit. */
    @Option(min = 0, max = 256, step = 4, unit = "count", special = 0)
    public int maxNameTags = 48;

    // ---- extra model layers of far entities

    /** Beyond this distance mobs are drawn without held items, armor, saddles, carried blocks and heads. 128 = always draw. */
    @Option(group = "detail_far", min = 8, max = 128, step = 4, unit = "blocks", special = 128)
    public int farEquipmentDistance = 48;

    /** Beyond this distance mobs are drawn without overlay passes: villager outfits, golem cracks, glowing eyes, drowned/stray clothes, horse markings. 128 = always draw. */
    @Option(min = 8, max = 128, step = 4, unit = "blocks", special = 128)
    public int farOverlayDistance = 64;

    /** Beyond this distance tiny details are skipped: villager level badges, collars, mooshroom mushrooms, the iron golem's flower. 128 = always draw. */
    @Option(min = 8, max = 128, step = 4, unit = "blocks", special = 128)
    public int farSmallDetailDistance = 32;

    /** Also apply the three distances above to other players and armor stands (off: they always keep everything). */
    @Option
    public boolean farDetailOnPlayers = false;

    // ---- free savings

    /** Remembers per villager type/profession which texture to use instead of building the texture name 3 times per villager and frame. No visible change. */
    @Option(group = "detail_cpu")
    public boolean cacheVillagerTextures = true;

    /** Sorts see-through item quads (all dropped/held items) with a radix sort instead of a comparator merge sort. Same order, no visible change. Off with Sodium, which has its own fast sort. */
    @Option(group = "detail_cpu")
    public boolean fastTranslucentSort = true;

    /** Reuses the item parts of entity render states (held items, heads, dropped items) instead of making new ones for every entity in every frame. Less garbage, fewer GC stutters. No visible change. */
    @Option(group = "detail_cpu")
    public boolean recycleItemStates = true;
}
