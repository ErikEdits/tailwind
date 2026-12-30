package com.erikedits.tailwind.core;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.compat.IrisCompat;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;

/**
 * The one place where Tailwind decides to not draw a block entity (chest, sign, banner, spawner, moving piston ...)
 * in a frame. Hooked into BlockEntityRenderDispatcher.tryExtractRenderState, which vanilla and Sodium both use,
 * right after vanilla's own checks said "draw it" and before the render state is made.
 *
 * Iris shadow pass: the decision of the main pass is reused, like {@link EntityGate}.
 */
public final class BlockEntityGate {
    public static final int ORDER_DISTANCE = 100;
    public static final int ORDER_DETAIL = 200;
    public static final int ORDER_OCCLUSION = 400;

    public interface Filter {
        default void beginFrame(Vec3 camera) {
        }

        /**
         * True = do not draw this block entity in this frame.
         * @param distSq squared distance from the camera to the block centre
         */
        boolean skip(BlockEntity blockEntity, double distSq);
    }

    private record Entry(String id, int order, Filter filter, Stats.Counter counter) {
    }

    private static Entry[] entries = new Entry[0];
    private static final Stats.Counter CONSIDERED = Stats.counter("core.blockentities_considered");
    private static final Stats.Counter SKIPPED = Stats.counter("core.blockentities_skipped");

    private static double camX, camY, camZ;
    private static long frame;

    private BlockEntityGate() {
    }

    /** Adds a filter. id = "&lt;area&gt;.&lt;what&gt;" (stat id of its skip counter, lang key tailwind.stat.&lt;id&gt;). */
    public static synchronized void register(String id, int order, Filter filter) {
        Entry[] next = Arrays.copyOf(entries, entries.length + 1);
        next[entries.length] = new Entry(id, order, filter, Stats.counter(id));
        Arrays.sort(next, Comparator.comparingInt(Entry::order));
        entries = next;
    }

    public static void beginFrame(Camera camera) {
        if (IrisCompat.shadowPass()) {
            return;
        }
        frame++;
        Vec3 pos = camera.position();
        camX = pos.x;
        camY = pos.y;
        camZ = pos.z;
        for (Entry e : entries) {
            try {
                e.filter.beginFrame(pos);
            } catch (Throwable t) {
                fail(e, t);
            }
        }
    }

    public static boolean skip(BlockEntity be) {
        Mark mark = (Mark) be;
        if (IrisCompat.shadowPass()) {
            long f = mark.tailwind$skippedFrame();
            return f != 0 && f >= frame - 1;
        }
        CONSIDERED.inc();
        if (!Config.enabled() || entries.length == 0) {
            return false;
        }
        BlockPos p = be.getBlockPos();
        double dx = p.getX() + 0.5 - camX;
        double dy = p.getY() + 0.5 - camY;
        double dz = p.getZ() + 0.5 - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        for (Entry e : entries) {
            boolean skip;
            try {
                skip = e.filter.skip(be, distSq);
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

    private static synchronized void fail(Entry e, Throwable t) {
        Tailwind.LOG.error("Tailwind: block entity filter {} failed and is switched off", e.id, t);
        entries = Arrays.stream(entries).filter(x -> x != e).toArray(Entry[]::new);
    }

    /** Added to every BlockEntity by the core mixin. */
    public interface Mark {
        long tailwind$skippedFrame();

        void tailwind$setSkippedFrame(long frame);
    }
}
