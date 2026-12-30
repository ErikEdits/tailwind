package com.erikedits.tailwind.config;

/**
 * Settings section "baked" (lang keys tailwind.option.baked.&lt;field&gt;).
 * Area "baked": block entities baked into the chunk mesh (chests, shulker boxes, beds ...).
 *
 * A baked block entity is drawn as part of the terrain mesh (like a normal block) instead of by its block entity
 * renderer every frame. Chests and shulker boxes switch back to the renderer while their lid moves.
 * Every change takes effect at once: the sections with such block entities are rebuilt.
 */
public final class BakedSettings {
    /** Master switch of this section. */
    @Option(group = "baked")
    public boolean enabled = true;

    /** Chests, trapped chests, ender chests and copper chests (single and double). */
    @Option
    public boolean chests = true;

    /** Shulker boxes (all colours). */
    @Option
    public boolean shulkerBoxes = true;

    /** Beds (all colours); they never move, so they are always baked. */
    @Option
    public boolean beds = true;

    /** Sign boards (standing, wall and hanging signs); the text is still drawn by the sign renderer. */
    @Option
    public boolean signs = true;

    /**
     * Lids that open closer than this to the camera are animated (the chest switches to the block entity renderer
     * while the lid moves). Farther away the lid stays closed and nothing is rebuilt. 64 = as far as vanilla draws
     * chests at all.
     */
    @Option(min = 8, max = 64, step = 4, unit = "blocks")
    public int animationDistance = 64;

    /**
     * Baked block entities get the same per-side brightness as the block entity renderer (entity lighting), so
     * nothing changes when a lid opens. Off = normal block shading (sides a bit brighter).
     */
    @Option
    public boolean matchEntityShading = true;

    /**
     * With Entity Texture Features / Entity Model Features: a type whose texture or model a resource pack
     * changes for those mods (random/emissive textures, custom models) stays with its block entity renderer.
     */
    @Option
    public boolean respectCustomPacks = true;
}
