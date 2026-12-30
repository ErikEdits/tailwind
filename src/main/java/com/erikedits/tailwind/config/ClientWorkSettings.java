package com.erikedits.tailwind.config;

/**
 * Settings section "clientWork" (lang keys tailwind.option.clientWork.&lt;field&gt;).
 * Area "clientwork": main-thread client work outside drawing (packets, sounds, texture animation,
 * world ticking, chunk loading stutter ...).
 */
public final class ClientWorkSettings {
    /**
     * Vanilla stops the game for every new sound until the sound thread has made an OpenAL source for it.
     * With this on the source is made on the sound thread while the game goes on. Same sounds, no waiting.
     */
    @Option(group = "clientwork_sounds")
    public boolean asyncSoundStart = true;

    /**
     * Skips the collision check vanilla runs every tick for each server-moved entity even when the entity did not
     * move by itself (then the check cannot change anything). Exactly the same positions.
     */
    @Option(group = "clientwork_ticking")
    public boolean idleInterpolation = true;

    /**
     * Dropped items that are not drawn and that the server keeps up to date anyway (floating in water, where the
     * server sends every move, or lying still on the ground) skip their client physics. The server's positions
     * still arrive; as soon as an item is drawn it gets the full vanilla tick again.
     */
    @Option(group = "clientwork_items")
    public boolean undrawnItemTicks = true;

    /**
     * Skips the search for entities an item, XP orb or other moving entity could bump into while there is no
     * such entity (boat, shulker, happy ghast ...) in the world at all. Then the search can only find nothing.
     * Exactly the same movement. Lithium does this itself; with Lithium installed this setting is not used.
     */
    @Option(group = "clientwork_items")
    public boolean skipEmptyEntityCollisions = true;

    /**
     * LambDynamicLights only: it walks through all its light sources for every particle that dies, even when the
     * particle never was a light source. Every glowing dropped item is a light source, so with thousands of sea
     * pickles in a farm that is millions of steps per tick. This answers "not a light source" with one lookup.
     * Same lights.
     */
    @Option(group = "clientwork_items")
    public boolean quickLightRemove = true;

    /**
     * LambDynamicLights only: dropped items light up their surroundings only up to this distance from the camera.
     * Every glowing item that moves (a sea pickle in a water stream) makes LambDynamicLights rebuild the chunk
     * sections around it every tick, and every glowing item is part of its light lookup. Farther items do not
     * light up blocks (their own look is unchanged). 0 = every item, LambDynamicLights' own behaviour.
     */
    @Option(group = "clientwork_items", min = 0, max = 64, step = 4, unit = "blocks", special = 0)
    public int itemLightDistance = 16;
}
