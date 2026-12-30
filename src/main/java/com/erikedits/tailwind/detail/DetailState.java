package com.erikedits.tailwind.detail;

import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.DetailSettings;
import com.erikedits.tailwind.config.TailwindConfig;

/**
 * Values derived from the "detail" settings, read on the hot path (render thread). Refreshed by a config
 * listener; every field is a plain read. "Sq" values are squared distances in blocks.
 */
public final class DetailState {
    /** Squared distances meaning "never": larger than any distance an entity can be drawn at. */
    public static final double NEVER = Double.POSITIVE_INFINITY;

    // shadows
    public static boolean shadowsActive;
    public static double shadowSq;
    public static double shadowFadeStartSq;
    public static double itemShadowSq;
    public static double itemShadowFadeStartSq;
    public static int maxShadows;

    // name tags
    public static boolean nameTagsActive;
    public static double nameTagSq;
    public static double playerNameTagSq;
    public static int maxNameTags;

    // far layers
    public static boolean layersActive;
    public static double equipmentSq;
    public static double overlaySq;
    public static double smallSq;
    public static boolean layersOnPlayers;
    /** Bumped on every settings change, so cached per-renderer values are recomputed. */
    public static int generation;

    // other
    public static boolean villagerTextureCache;
    public static boolean fastSort;
    public static boolean itemStatePool;

    private DetailState() {
    }

    static void refresh(TailwindConfig cfg) {
        DetailSettings s = cfg.detail;
        boolean on = cfg.general.enabled;

        shadowSq = s.shadowDistance >= 16 ? NEVER : sq(s.shadowDistance);
        shadowFadeStartSq = shadowSq * 0.5625; // fade over the last quarter of the distance
        itemShadowSq = s.itemShadowDistance >= 16 ? NEVER : sq(s.itemShadowDistance);
        itemShadowFadeStartSq = itemShadowSq * 0.5625;
        maxShadows = Math.max(0, s.maxShadows);
        shadowsActive = on && (shadowSq != NEVER || itemShadowSq != NEVER || maxShadows > 0);

        nameTagSq = s.nameTagDistance >= 64 ? NEVER : sq(s.nameTagDistance);
        playerNameTagSq = s.playerNameTagDistance >= 64 ? NEVER : sq(s.playerNameTagDistance);
        maxNameTags = Math.max(0, s.maxNameTags);
        nameTagsActive = on && (nameTagSq != NEVER || playerNameTagSq != NEVER || maxNameTags > 0);

        equipmentSq = s.farEquipmentDistance >= 128 ? NEVER : sq(s.farEquipmentDistance);
        overlaySq = s.farOverlayDistance >= 128 ? NEVER : sq(s.farOverlayDistance);
        smallSq = s.farSmallDetailDistance >= 128 ? NEVER : sq(s.farSmallDetailDistance);
        layersOnPlayers = s.farDetailOnPlayers;
        layersActive = on && (equipmentSq != NEVER || overlaySq != NEVER || smallSq != NEVER);

        villagerTextureCache = on && s.cacheVillagerTextures;
        fastSort = on && s.fastTranslucentSort && !Compat.SODIUM;
        itemStatePool = on && s.recycleItemStates;
        generation++;
    }

    private static double sq(double blocks) {
        return blocks * blocks;
    }

    /** Called once from Detail.init. */
    static void init() {
        Config.onChange(DetailState::refresh);
    }
}
