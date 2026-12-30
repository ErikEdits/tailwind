package com.erikedits.tailwind.stats;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Numbers for the F3 screen and the benchmark: how much Tailwind skipped.
 *
 * Get a counter once (static final field), then count on the hot path:
 * <pre>
 *   static final Stats.Counter SKIPPED = Stats.counter("entities.crowd_skipped");
 *   ...
 *   SKIPPED.inc();
 * </pre>
 * {@link Counter#inc()} / {@link Counter#add(long)} are plain field writes: call them only on the render
 * (main) thread. From other threads (chunk builders) use {@link Counter#incAtomic()}.
 *
 * Kinds:
 *  - counter: counts per frame; {@link Counter#lastFrame()} is the last finished frame, {@link Counter#perSecond()}
 *    the sum over the last full second.
 *  - gauge: a level that is set, not counted (e.g. "sections waiting"); {@link Counter#lastFrame()} is the value.
 *
 * Ids: "&lt;area&gt;.&lt;what&gt;", lang key for the F3 label: tailwind.stat.&lt;id&gt;.
 */
public final class Stats {
    private static final Map<String, Counter> BY_ID = new LinkedHashMap<>();
    private static volatile List<Counter> all = List.of();

    private static long frames;
    private static long secondStart = System.nanoTime();
    private static long framesThisSecond;
    private static volatile int fps;
    private static volatile double frameMillis;
    private static long lastFrameNanos = System.nanoTime();

    private Stats() {
    }

    public static synchronized Counter counter(String id) {
        return get(id, false);
    }

    public static synchronized Counter gauge(String id) {
        return get(id, true);
    }

    private static Counter get(String id, boolean gauge) {
        Counter c = BY_ID.get(id);
        if (c == null) {
            c = new Counter(id, gauge);
            BY_ID.put(id, c);
            all = Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
        }
        return c;
    }

    /** Every counter and gauge, in the order they were made. */
    public static List<Counter> all() {
        return all;
    }

    /** Number of frames rendered since the start (render thread). Good for "re-check every N frames". */
    public static long frame() {
        return frames;
    }

    /** Frames in the last full second, as Tailwind measured it. */
    public static int fps() {
        return fps;
    }

    /** Length of the last frame in milliseconds. */
    public static double frameMillis() {
        return frameMillis;
    }

    /** Called once per rendered frame by the core mixin, after the frame is drawn. */
    public static void endFrame() {
        long now = System.nanoTime();
        frameMillis = (now - lastFrameNanos) / 1_000_000.0;
        lastFrameNanos = now;
        frames++;
        framesThisSecond++;
        boolean newSecond = now - secondStart >= 1_000_000_000L;
        for (Counter c : all) {
            c.endFrame(newSecond);
        }
        if (newSecond) {
            fps = (int) framesThisSecond;
            framesThisSecond = 0;
            secondStart = now;
        }
    }

    public static final class Counter {
        public final String id;
        public final boolean gauge;
        private long value;
        private final AtomicLong atomic = new AtomicLong();
        private volatile long lastFrame;
        private long secondSum;
        private volatile long perSecond;

        private Counter(String id, boolean gauge) {
            this.id = id;
            this.gauge = gauge;
        }

        /** +1 (render thread only). */
        public void inc() {
            value++;
        }

        /** +n (render thread only). */
        public void add(long n) {
            value += n;
        }

        /** Gauge value (render thread only). */
        public void set(long v) {
            value = v;
        }

        /** +1 from any thread. */
        public void incAtomic() {
            atomic.incrementAndGet();
        }

        /** +n from any thread. */
        public void addAtomic(long n) {
            atomic.addAndGet(n);
        }

        public long lastFrame() {
            return lastFrame;
        }

        public long perSecond() {
            return perSecond;
        }

        private void endFrame(boolean newSecond) {
            long v = value + atomic.getAndSet(0);
            if (gauge) {
                lastFrame = v;
                value = v;
                if (newSecond) {
                    perSecond = v;
                }
                return;
            }
            lastFrame = v;
            value = 0;
            secondSum += v;
            if (newSecond) {
                perSecond = secondSum;
                secondSum = 0;
            }
        }
    }
}
