package com.erikedits.tailwind.core;

import com.erikedits.tailwind.Tailwind;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Simple client events for every area (all on the main/render thread):
 *
 *  - {@link #onClientTick(Runnable)}  after each client tick (20 per second while in a world)
 *  - {@link #onFrameEnd(Runnable)}    after each rendered frame
 *  - {@link #onLevelChange(Consumer)} when the client world changes (join, dimension change, leave = null);
 *                                     clear every cache that holds entities, block entities or positions here
 *
 * Register in your area's init(). Listeners must be cheap; an exception is logged once and the listener removed.
 */
public final class Hooks {
    private static Runnable[] ticks = new Runnable[0];
    private static Runnable[] frames = new Runnable[0];
    private static final List<Consumer<ClientLevel>> LEVEL = new ArrayList<>();

    private Hooks() {
    }

    public static synchronized void onClientTick(Runnable r) {
        ticks = add(ticks, r);
    }

    public static synchronized void onFrameEnd(Runnable r) {
        frames = add(frames, r);
    }

    public static synchronized void onLevelChange(Consumer<ClientLevel> c) {
        LEVEL.add(c);
    }

    // ---- called by the core mixins

    public static void clientTick() {
        Runnable[] a = ticks;
        for (Runnable r : a) {
            try {
                r.run();
            } catch (Throwable t) {
                drop("tick", r, t);
            }
        }
    }

    public static void frameEnd() {
        Runnable[] a = frames;
        for (Runnable r : a) {
            try {
                r.run();
            } catch (Throwable t) {
                drop("frame", r, t);
            }
        }
    }

    public static void levelChange(@Nullable ClientLevel level) {
        for (Consumer<ClientLevel> c : List.copyOf(LEVEL)) {
            try {
                c.accept(level);
            } catch (Throwable t) {
                Tailwind.LOG.error("Tailwind: level change listener failed", t);
            }
        }
    }

    private static synchronized void drop(String kind, Runnable r, Throwable t) {
        Tailwind.LOG.error("Tailwind: {} listener {} failed and is switched off", kind, r, t);
        ticks = remove(ticks, r);
        frames = remove(frames, r);
    }

    private static Runnable[] add(Runnable[] a, Runnable r) {
        Runnable[] b = java.util.Arrays.copyOf(a, a.length + 1);
        b[a.length] = r;
        return b;
    }

    private static Runnable[] remove(Runnable[] a, Runnable r) {
        return java.util.Arrays.stream(a).filter(x -> x != r).toArray(Runnable[]::new);
    }
}
