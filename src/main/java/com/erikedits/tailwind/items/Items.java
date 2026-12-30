package com.erikedits.tailwind.items;

import com.erikedits.tailwind.core.Hooks;

/**
 * Start-up of the "items" area. Called once from Tailwind on client start.
 *
 * What it does (all live-toggleable, see config.ItemSettings):
 *  - entity gate filters for dropped items, XP orbs and display entities (ItemFilters: distance, clump, budget)
 *  - cheaper models for far dropped and framed items (fewer stack copies, flat items without edge faces,
 *    no glint far away; mixins ItemEntityRendererMixin, ItemFrameRendererMixin, BlockModelWrapperMixin)
 *  - item frames: framed items and maps only up to a distance (ItemFrameRendererMixin)
 */
public final class Items {
    private Items() {
    }

    public static void init() {
        ItemFilters.register();
        Hooks.onLevelChange(level -> FlatQuads.clear());
    }
}
