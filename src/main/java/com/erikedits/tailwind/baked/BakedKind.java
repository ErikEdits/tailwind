package com.erikedits.tailwind.baked;

/** The block entity types that can be baked. Each has its own setting. */
public enum BakedKind {
    /** Chest, trapped chest, ender chest, copper chests (all oxidation stages, waxed or not). */
    CHEST(true, false),
    SHULKER_BOX(true, false),
    BED(false, false),
    /** Sign boards (standing, wall and hanging signs of every wood); the text stays with the renderer. */
    SIGN(false, true);

    /** True = has a lid that opens (switches to the block entity renderer while it moves). */
    public final boolean hasLid;
    /** True = only the model is baked; the renderer still draws the rest (sign text), so it stays in the list. */
    public final boolean keepsRenderer;

    BakedKind(boolean hasLid, boolean keepsRenderer) {
        this.hasLid = hasLid;
        this.keepsRenderer = keepsRenderer;
    }

    static final BakedKind[] VALUES = values();
}
