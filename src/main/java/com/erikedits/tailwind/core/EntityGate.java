package com.erikedits.tailwind.core;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.compat.IrisCompat;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;

/**
 * The one place where Tailwind decides to not draw an entity in a frame.
 *
 * Vanilla (and Sodium, which does not replace this part) asks EntityRenderDispatcher.shouldRender for every
 * entity in the world each frame. Only when vanilla says "draw it" (in view, in range, section visible) the
 * registered filters are asked, in their order, until one says skip. A skipped entity costs nothing more:
 * no render state, no model, no shadow, no name tag.
 *
 * Never skipped, whatever a filter says: the camera entity, the local player, anything the player rides or
 * that rides the player, the entity under the crosshair, and everything while the master switch is off.
 *
 * Filters are called on the render thread. Iris draws entities a second time for its shadow map; then the
 * decision of the main pass is reused (filters are not asked again), so shadows match what is drawn.
 */
public final class EntityGate {
    /** Order slots: cheap checks first, expensive last. */
    public static final int ORDER_DISTANCE = 100;
    public static final int ORDER_CROWD = 200;
    public static final int ORDER_BUDGET = 300;
    public static final int ORDER_OCCLUSION = 400;

    public interface Filter {
        /** Once per frame before the first entity (camera position of this frame). */
        default void beginFrame(Vec3 camera) {
        }

        /**
         * True = do not draw this entity in this frame. Only called for entities vanilla would draw.
         * @param distSq squared distance from the camera to the entity position (x, y, z)
         */
        boolean skip(Entity entity, double distSq);
    }

    private record Entry(String id, int order, Filter filter, Stats.Counter counter) {
    }

    private static Entry[] entries = new Entry[0];
    private static final Stats.Counter CONSIDERED = Stats.counter("core.entities_considered");
    private static final Stats.Counter SKIPPED = Stats.counter("core.entities_skipped");

    private static double camX, camY, camZ;
    private static Entity crosshair;
    private static long frame;

    private EntityGate() {
    }

    /**
     * Adds a filter. id = "&lt;area&gt;.&lt;what&gt;" (also the stat id of its skip counter, lang key tailwind.stat.&lt;id&gt;).
     */
    public static synchronized void register(String id, int order, Filter filter) {
        Entry[] next = Arrays.copyOf(entries, entries.length + 1);
        next[entries.length] = new Entry(id, order, filter, Stats.counter(id));
        Arrays.sort(next, Comparator.comparingInt(Entry::order));
        entries = next;
    }

    // ---- called by the core mixins

    public static void beginFrame(Camera camera, Entity crosshairEntity) {
        if (IrisCompat.shadowPass()) {
            return;
        }
        frame++;
        Vec3 pos = camera.position();
        camX = pos.x;
        camY = pos.y;
        camZ = pos.z;
        crosshair = crosshairEntity;
        for (Entry e : entries) {
            try {
                e.filter.beginFrame(pos);
            } catch (Throwable t) {
                fail(e, t);
            }
        }
    }

    /** True when vanilla's "draw it" should be turned into "skip it". */
    public static boolean skip(Entity entity) {
        Mark mark = (Mark) entity;
        if (IrisCompat.shadowPass()) {
            return mark.tailwind$skippedFrame() >= frame - 1 && mark.tailwind$skippedFrame() != 0;
        }
        CONSIDERED.inc();
        if (!Config.enabled() || entries.length == 0 || protectedEntity(entity)) {
            return false;
        }
        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        for (Entry e : entries) {
            boolean skip;
            try {
                skip = e.filter.skip(entity, distSq);
            } catch (Throwable t) {
                fail(e, t);
                continue;
            }
            if (skip) {
                e.counter.inc();
                SKIPPED.inc();
                mark.tailwind$setSkippedFrame(frame);
                return true;
            }
        }
        return false;
    }

    /** Entities that are always drawn. */
    public static boolean protectedEntity(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        Entity player = mc.player;
        if (entity == player || entity == crosshair || entity == mc.getCameraEntity()) {
            return true;
        }
        if (player != null && (entity.hasIndirectPassenger(player) || player.hasIndirectPassenger(entity))) {
            return true;
        }
        return false;
    }

    private static synchronized void fail(Entry e, Throwable t) {
        Tailwind.LOG.error("Tailwind: entity filter {} failed and is switched off", e.id, t);
        entries = Arrays.stream(entries).filter(x -> x != e).toArray(Entry[]::new);
    }

    /** Added to every Entity by the core mixin. */
    public interface Mark {
        long tailwind$skippedFrame();

        void tailwind$setSkippedFrame(long frame);
    }
}
