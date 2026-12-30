package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.Tailwind;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkUpdateTypes;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;

/**
 * Sodium side of the rebuild throttle (only loaded when Sodium is there).
 *
 * Sodium turns every dirty section into a "pending update" right away ({@code RenderSectionManager.scheduleRebuild});
 * each new pending update also makes Sodium walk the whole visibility graph again in the next frame. A busy section
 * is therefore held back before it becomes pending: the section is put into {@link #pending} (Sodium's cache of the
 * copied section data is still cleared at once, so neighbouring sections never mesh against old blocks), and on the
 * first client tick after its interval it is handed to Sodium as a normal rebuild. All held sections that are due
 * go to Sodium in the same tick, so they cost one graph update together instead of one per change.
 */
public final class SodiumRebuilds {
    /** The manager the pending sections belong to (a new one is made on every renderer reload). */
    private static Object manager;
    private static final ObjectArrayList<RenderSection> pending = new ObjectArrayList<>();
    /** System.nanoTime() of the last flush; holding stops when the flush has not run for a while. */
    private static long lastFlush = System.nanoTime();
    /** Longest time without a flush before nothing is held any more (the client tick runs 20 times a second). */
    private static final long FLUSH_TIMEOUT = 1_000_000_000L;
    /** Set when the flush failed: from then on every rebuild goes straight to Sodium. */
    private static boolean broken;

    /** Implemented by the RenderSectionManager mixin. */
    public interface Manager {
        /** Sodium's own "this section needs a rebuild" (no camera-distance "important" upgrade). */
        boolean tailwind$requestRebuild(RenderSection section);
    }

    private SodiumRebuilds() {
    }

    /**
     * Called from RenderSectionManager.scheduleRebuild right before Sodium marks {@code section} for a rebuild.
     * True = Sodium must not mark it now (we hold it back and hand it over later).
     */
    public static boolean hold(Object mgr, RenderSection section, int updateType, boolean playerChanged) {
        RebuildThrottle.State s = ((RebuildThrottle.Holder) section).tailwind$throttle();
        RebuildThrottle.onDirty(s);
        if (!RebuildThrottle.active()) {
            return false;
        }
        if (mgr != manager) {
            // renderer reloaded: the old sections are gone
            clear();
            manager = mgr;
        }
        if (playerChanged || ChunkUpdateTypes.isImportant(updateType) || s.urgent) {
            // goes through now; a held rebuild of this section is part of it
            return false;
        }
        if (ChunkUpdateTypes.isRebuild(section.getPendingUpdate())) {
            return false; // already waiting for a rebuild inside Sodium: this change joins it for free
        }
        if (s.held) {
            return true; // joins the held rebuild
        }
        long now = System.nanoTime();
        if (broken || now - lastFlush > FLUSH_TIMEOUT) {
            return false; // nobody would hand a held section over: never hold without a running flush
        }
        if (!RebuildThrottle.shouldHold(s, section.getOriginX(), section.getOriginY(), section.getOriginZ(), now)) {
            return false;
        }
        s.held = true;
        pending.add(section);
        RebuildThrottle.HELD.inc();
        return true;
    }

    /** Sodium accepted a rebuild request for the section (true = a new rebuild, not one that was already waiting). */
    public static void accepted(RenderSection section, boolean newRebuild) {
        RebuildThrottle.State s = ((RebuildThrottle.Holder) section).tailwind$throttle();
        if (newRebuild) {
            RebuildThrottle.passed(s, System.nanoTime());
            RebuildThrottle.REBUILDS.inc();
        } else {
            s.urgent = false;
            s.held = false;
        }
    }

    /** Every client tick: hand all held sections whose interval is over to Sodium. */
    static void tick() {
        try {
            flush(false);
        } catch (Throwable t) {
            // never leave sections behind: stop holding and give everything to Sodium right away
            broken = true;
            Tailwind.LOG.error("Tailwind: redstone rebuild flush failed, rebuild throttling is off for Sodium", t);
            flushAll();
        }
    }

    private static void flushAll() {
        try {
            flush(true);
        } catch (Throwable t) {
            Tailwind.LOG.error("Tailwind: could not hand the held sections to Sodium", t);
            pending.clear();
            RebuildThrottle.WAITING.set(0);
        }
    }

    private static void flush(boolean all) {
        long now = System.nanoTime();
        lastFlush = now;
        int n = pending.size();
        if (n == 0) {
            RebuildThrottle.WAITING.set(0);
            return;
        }
        Manager mgr = manager instanceof Manager m ? m : null;
        // fastutil: a list made with new ObjectArrayList<>() is backed by an Object[], not a RenderSection[]
        Object[] a = pending.elements();
        int kept = 0;
        for (int i = 0; i < n; i++) {
            RenderSection section = (RenderSection) a[i];
            RebuildThrottle.State s = ((RebuildThrottle.Holder) section).tailwind$throttle();
            if (!s.held || section.isDisposed() || mgr == null) {
                s.held = false;
                continue; // already rebuilt by an instant change, or gone
            }
            if (all || RebuildThrottle.due(s, now)) {
                s.held = false;
                boolean fresh = mgr.tailwind$requestRebuild(section);
                if (fresh) {
                    RebuildThrottle.passed(s, now);
                    RebuildThrottle.REBUILDS.inc();
                }
                continue;
            }
            a[kept++] = section;
        }
        for (int i = kept; i < n; i++) {
            a[i] = null;
        }
        pending.size(kept);
        RebuildThrottle.WAITING.set(kept);
    }

    static void clear() {
        for (int i = 0, n = pending.size(); i < n; i++) {
            ((RebuildThrottle.Holder) pending.get(i)).tailwind$throttle().held = false;
        }
        pending.clear();
        manager = null;
        RebuildThrottle.WAITING.set(0);
    }

    /** For the test: sections currently held back. */
    public static int waiting() {
        return pending.size();
    }
}
