package com.erikedits.tailwind.clientwork;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.Map;

/**
 * Diagnostic timing of the main-thread work outside drawing: how long packets (by type), sounds, texture
 * animation, client ticking, random display ticks ... take. The probe mixins are only applied in test builds or
 * with -Dtailwind.probe=true (see ClientWorkMixinPlugin), and even then they do nothing until {@link #on} is set.
 *
 * Render thread only. Phases are measured as begin/end pairs around vanilla calls (see the probe mixins).
 */
public final class Probe {
    /** Master switch of the detailed timing (render thread). */
    public static boolean on;

    public static final int PACKETS = 0;
    public static final int TASKS = 1;
    public static final int TEXTURES = 2;
    public static final int TICK = 3;
    public static final int T_ENTITIES = 4;
    public static final int T_BLOCK_ENTITIES = 5;
    public static final int T_SOUND = 6;
    public static final int T_LEVEL = 7;
    public static final int T_ANIMATE = 8;
    public static final int T_PARTICLES = 9;
    public static final int T_GAME_RENDERER = 10;
    public static final int T_GUI = 11;
    public static final int GPU_ASYNC = 12;
    public static final int SOUND_SOURCE = 13;
    public static final int RENDER = 14;
    public static final int BLIT = 15;
    public static final int DISPLAY = 16;
    public static final int SOUND_PLAY = 17;
    public static final int SOUND_JOIN = 18;
    public static final int LIGHT_POLL = 19;
    public static final int LIGHT_RUN = 20;
    public static final int T_MUSIC = 21;
    public static final int RUN_TICK = 22;

    public static final String[] NAMES = {"packets", "tasks", "textures", "tick", "tick.entities", "tick.blockEntities",
            "tick.sound", "tick.level", "tick.animate", "tick.particles", "tick.gameRenderer", "tick.gui", "gpuAsync",
            "soundSource", "render", "blit", "display", "sound.play", "sound.join", "light.poll", "light.run", "tick.music",
            "runTick"};

    /** Summed nanoseconds and number of calls per phase (render thread). */
    public static final long[] NANOS = new long[NAMES.length];
    public static final long[] CALLS = new long[NAMES.length];
    /** Longest single call per phase since the last {@link #resetMax()}. */
    public static final long[] MAX = new long[NAMES.length];
    private static final long[] START = new long[NAMES.length];

    /** Sounds asked to play: started, started silently, not started (render thread). */
    public static final long[] SOUND_RESULTS = new long[3];

    /** Per packet class: {nanos, count, longest single handler nanos since resetMax}. Bundle sub-packets count on their own. */
    public static final Map<Class<?>, long[]> PACKET_TYPES = new Reference2ObjectOpenHashMap<>();
    private static Thread renderThread;
    /** Packets handled in the longest PACKETS phase since the last {@link #resetMax()}. */
    public static int longestRunPackets;
    private static int runPackets;
    private static int packetDepth;
    private static Class<?> segmentType;
    private static long segmentStart;

    private Probe() {
    }

    public static void begin(int phase) {
        if (on) {
            START[phase] = System.nanoTime();
            if (phase == PACKETS) {
                runPackets = 0;
            }
        }
    }

    public static void end(int phase) {
        if (on) {
            long s = START[phase];
            if (s != 0) {
                long t = System.nanoTime() - s;
                NANOS[phase] += t;
                CALLS[phase]++;
                START[phase] = 0;
                if (t > MAX[phase]) {
                    MAX[phase] = t;
                    if (phase == PACKETS) {
                        longestRunPackets = runPackets;
                    }
                }
            }
        }
    }

    public static void resetMax() {
        java.util.Arrays.fill(MAX, 0);
        longestRunPackets = 0;
        for (long[] v : PACKET_TYPES.values()) {
            v[2] = 0;
        }
    }

    public static void reset() {
        java.util.Arrays.fill(MAX, 0);
        java.util.Arrays.fill(NANOS, 0);
        java.util.Arrays.fill(CALLS, 0);
        java.util.Arrays.fill(START, 0);
        java.util.Arrays.fill(SOUND_RESULTS, 0);
        PACKET_TYPES.clear();
    }

    public static void setRenderThread(Thread t) {
        renderThread = t;
    }

    // ---- packets: time is cut into segments, one per handler; a bundle's sub-packets get their own segments

    /** A queued packet starts being handled (PacketProcessor, render thread). */
    public static void packetStart(Object packet) {
        if (on && Thread.currentThread() == renderThread) {
            if (packetDepth++ == 0) {
                segmentType = packet.getClass();
                segmentStart = System.nanoTime();
            }
        }
    }

    /** A handler passed ensureRunningOnSameThread: from here on the time belongs to this packet. */
    public static void handlerStart(Object packet) {
        if (on && packetDepth > 0 && Thread.currentThread() == renderThread) {
            long now = System.nanoTime();
            close(now);
            segmentType = packet.getClass();
            segmentStart = now;
            runPackets++;
            PACKET_TYPES.computeIfAbsent(segmentType, k -> new long[3])[1]++;
        }
    }

    public static void packetEnd() {
        if (on && packetDepth > 0 && Thread.currentThread() == renderThread) {
            if (--packetDepth == 0) {
                close(System.nanoTime());
                segmentType = null;
            }
        }
    }

    private static void close(long now) {
        if (segmentType != null) {
            long[] v = PACKET_TYPES.computeIfAbsent(segmentType, k -> new long[3]);
            long t = now - segmentStart;
            v[0] += t;
            if (t > v[2]) {
                v[2] = t;
            }
        }
    }
}
