package com.erikedits.tailwind.items;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.ItemSettings;

/**
 * The item settings as the hot paths need them: squared distances (Double.MAX_VALUE = no limit), read once per
 * frame from the config (so every change, also one made without {@code Config.save()}, takes effect on the
 * next frame), plus the "cheap model" state of the item model being resolved right now.
 *
 * Render thread only.
 */
public final class ItemView {
    /** Within this distance (blocks) every dropped item and XP orb is drawn, whatever the limits say. */
    public static final double FULL_DETAIL = 4.0;
    public static final double FULL_DETAIL_SQ = FULL_DETAIL * FULL_DETAIL;
    /** Up to this distance (blocks) piles keep twice the per-block limit. */
    public static final double CLUMP_NEAR = 12.0;
    public static final double CLUMP_NEAR_SQ = CLUMP_NEAR * CLUMP_NEAR;

    private static final double NONE = Double.MAX_VALUE;

    // ---- per frame (see refresh)
    static boolean on;
    static int clumpLimit;
    static int orbClumpLimit;
    static int budget;
    static double dropSq = NONE;
    static double orbSq = NONE;
    static double itemDisplaySq = NONE;
    static double blockDisplaySq = NONE;
    static double textDisplaySq = NONE;
    static double copies2Sq = NONE;
    static double copies1Sq = NONE;
    static double flatSq = NONE;
    static double glintSq = NONE;
    static double frameItemSq = NONE;
    static double mapSq = NONE;
    static boolean cutout;

    // ---- the item model being resolved now (set around ItemModelResolver calls of item entities and frames)
    private static boolean flatNow;
    private static boolean noGlintNow;
    private static Thread modelThread;

    private ItemView() {
    }

    /** Once per frame, before the entities are looked at (EntityGate.beginFrame). */
    static void refresh() {
        ItemSettings s = Config.get().items;
        on = Config.enabled();
        clumpLimit = on ? s.clumpLimit : 0;
        orbClumpLimit = on ? s.orbClumpLimit : 0;
        budget = on ? s.dropBudget : 0;
        dropSq = sq(s.dropDistance);
        orbSq = sq(s.orbDistance);
        itemDisplaySq = sq(s.itemDisplayDistance);
        blockDisplaySq = sq(s.blockDisplayDistance);
        textDisplaySq = sq(s.textDisplayDistance);
        copies2Sq = sq(s.stackCopiesDistance);
        copies1Sq = sq(2 * s.stackCopiesDistance);
        flatSq = sq(s.flatDistance);
        glintSq = sq(s.glintDistance);
        frameItemSq = sq(s.frameItemDistance);
        mapSq = sq(s.mapDistance);
        cutout = on && s.cutoutItems && !ShaderPacks.inUse();
        QuadScratch.on = on && s.reuseQuadMemory;
    }

    private static double sq(int blocks) {
        if (!on || blocks <= 0) {
            return NONE;
        }
        double b = Math.max(blocks, FULL_DETAIL);
        return b * b;
    }

    // ---- model detail

    /** Most model copies a dropped stack may show at this distance (vanilla: 1 to 5 by stack size). */
    public static int maxCopies(double distSq) {
        if (distSq > copies1Sq) {
            return 1;
        }
        return distSq > copies2Sq ? 2 : Integer.MAX_VALUE;
    }

    /**
     * Called right before the item model of a dropped item or framed item is resolved.
     * @return true when a cheaper model is wanted (then {@link #endModel()} must follow)
     */
    public static boolean beginModel(double distSq) {
        boolean flat = distSq > flatSq;
        boolean noGlint = distSq > glintSq;
        if (!flat && !noGlint) {
            return false;
        }
        flatNow = flat;
        noGlintNow = noGlint;
        modelThread = Thread.currentThread();
        return true;
    }

    public static void endModel() {
        flatNow = false;
        noGlintNow = false;
        modelThread = null;
    }

    /** True inside beginModel/endModel on the same thread when edge faces of flat items may be left out. */
    public static boolean flatNow() {
        return flatNow && modelThread == Thread.currentThread();
    }

    /** True inside beginModel/endModel on the same thread when the enchantment glint may be left out. */
    public static boolean noGlintNow() {
        return noGlintNow && modelThread == Thread.currentThread();
    }

    /** Master switch, as of this frame. */
    public static boolean enabled() {
        return on;
    }

    /** True when opaque item models may use the cutout render type (see CutoutItems). */
    public static boolean cutoutOn() {
        return cutout;
    }

    // ---- item frames

    public static boolean frameItemFar(double distSq) {
        return distSq > frameItemSq;
    }

    public static boolean mapFar(double distSq) {
        return distSq > mapSq;
    }
}
