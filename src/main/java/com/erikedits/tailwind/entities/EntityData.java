package com.erikedits.tailwind.entities;

/**
 * Per-entity state of the entities area, added to every Entity by mixin.entities.EntityDataMixin.
 * Plain fields, read and written on the main/render thread only.
 */
public interface EntityData {
    /** Cached {@link Kind} + 1 (0 = not classified yet). */
    byte tailwind$kind();

    void tailwind$setKind(byte kind);

    /** Registry id of the entity type, set together with the kind. */
    int tailwind$typeId();

    void tailwind$setTypeId(int id);

    /** Crowd limiter round in which this entity was chosen to be hidden. */
    long tailwind$crowdRound();

    void tailwind$setCrowdRound(long round);

    /** Crowd cell (packed cell coordinates) the entity was last put into, for the cell hysteresis. */
    long tailwind$cell();

    /** Generation of {@link #tailwind$cell()} (changes with the cell size); 0 = none. */
    int tailwind$cellGen();

    void tailwind$setCell(long cell, int gen);

    /** Camera epoch of the last occlusion test (0 = never tested). */
    int tailwind$occEpoch();

    /** Frame of the last occlusion test. */
    long tailwind$occFrame();

    boolean tailwind$occVisible();

    void tailwind$setOcc(int epoch, long frame, boolean visible);

    /** Number of client ticks in a row that were reduced by the tick throttle. */
    int tailwind$lightTicks();

    void tailwind$setLightTicks(int ticks);

    /** Frame (Stats.frame()) in which the entity was last turned into a render state, i.e. drawn. */
    long tailwind$drawnFrame();

    void tailwind$setDrawnFrame(long frame);

    /** True while this dropped item glows as a LambDynamicLights light source (for the distance hysteresis). */
    boolean tailwind$itemLit();

    void tailwind$setItemLit(boolean lit);
}
