package com.erikedits.tailwind.detail;

import com.erikedits.tailwind.core.Hooks;

/**
 * Start-up of the "detail" area: makes every drawn entity cheaper.
 *
 *  - {@link Shadows}: shadow distance (mobs / items), fade-out, shadows per frame
 *  - {@link NameTags}: name tag distance (non-players / players), name tags per frame
 *  - {@link Layers}: equipment, overlay and small-detail passes of far mobs
 *  - villager texture name cache (mixin.detail.VillagerProfessionLayerMixin)
 *
 * Called once from Tailwind on client start.
 */
public final class Detail {
    private static int levelGeneration;

    private Detail() {
    }

    public static void init() {
        DetailState.init();
        Hooks.onFrameEnd(() -> {
            Shadows.endFrame();
            NameTags.endFrame();
            ItemStatePool.endFrame();
        });
        Hooks.onLevelChange(level -> levelGeneration++);
    }

    /** Changes whenever the client world changes (caches keyed by registry objects start over). */
    public static int levelGeneration() {
        return levelGeneration;
    }
}
