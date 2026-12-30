package com.erikedits.tailwind.redstone;

import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;

/**
 * Vanilla side of the rebuild throttle (only used without Sodium).
 *
 * Vanilla keeps a dirty flag per render section and LevelRenderer.compileSections rebuilds every visible dirty
 * section each frame. A busy section simply reports "not dirty" to that loop until its interval is over; the flag
 * itself stays set, so the rebuild can never get lost. Busy sections are also never built synchronously inside the
 * frame (the "nearby" chunk builder setting), they go to the worker threads like everything else.
 */
public final class VanillaRebuilds {
    private static int waitingThisFrame;
    /** The section the compile loop is looking at right now, when it must not be built synchronously. */
    private static SectionRenderDispatcher.RenderSection forceAsync;

    private VanillaRebuilds() {
    }

    public static void beginCompile() {
        waitingThisFrame = 0;
        forceAsync = null;
    }

    public static void endCompile() {
        RebuildThrottle.WAITING.set(waitingThisFrame);
        forceAsync = null;
    }

    /**
     * compileSections asks section.isDirty(): {@code dirty} is the real answer, the result is what the loop sees.
     */
    public static boolean isDirty(SectionRenderDispatcher.RenderSection section, boolean dirty) {
        if (!dirty) {
            return false;
        }
        RebuildThrottle.State s = ((RebuildThrottle.Holder) section).tailwind$throttle();
        if (section.getSectionMesh() == CompiledSectionMesh.UNCOMPILED || section.isDirtyFromPlayer()) {
            forceAsync = null;
            RebuildThrottle.passed(s, System.nanoTime());
            return true;
        }
        long now = System.nanoTime();
        BlockPos o = section.getRenderOrigin();
        if (RebuildThrottle.shouldHold(s, o.getX(), o.getY(), o.getZ(), now)) {
            if (!s.held) {
                s.held = true;
                RebuildThrottle.HELD.inc();
            }
            waitingThisFrame++;
            return false;
        }
        forceAsync = RebuildThrottle.busy(s) ? section : null;
        RebuildThrottle.passed(s, now);
        RebuildThrottle.REBUILDS.inc();
        return true;
    }

    /** True = build this section on the worker threads although vanilla wanted it in the frame. */
    public static boolean buildAsync(SectionRenderDispatcher.RenderSection section) {
        return forceAsync == section;
    }
}
