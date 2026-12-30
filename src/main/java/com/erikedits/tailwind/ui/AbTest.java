package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * "Does it help?" in numbers: FPS with Tailwind on and off at the same spot.
 *
 *  - After the toggle key: the FPS of the last seconds before the switch is compared with the FPS a moment
 *    after it, and both are shown in the action bar ("ON 143 FPS · OFF 61 FPS").
 *  - The "Measure" button on the status page runs a short automatic test (off, then on) without touching the
 *    saved settings.
 *
 * FPS samples are frames counted over real time once per second, taken only while the game window is focused
 * and no screen other than the Tailwind screen is open (a menu or Dynamic FPS in the background would distort them).
 */
public final class AbTest {
    private static final int SAMPLES = 3;
    private static final long SETTLE_MS = 1200;
    private static final long AUTO_MEASURE_MS = 4000;

    /** Per-second FPS samples with the Tailwind state they were taken in. */
    private static final double[] RING = new double[8];
    private static final boolean[] RING_ON = new boolean[8];
    private static int ringSize;
    private static int ringPos;
    private static long sampleStart;
    private static long sampleFrames;
    private static boolean sampleValid;

    // manual toggle comparison
    private static boolean pending;
    private static boolean pendingBeforeOn;
    private static double pendingBefore;
    private static long pendingSince;
    private static double pendingSum;
    private static int pendingCount;

    // automatic test
    private enum Phase { NONE, OFF_SETTLE, OFF_MEASURE, ON_SETTLE, ON_MEASURE }

    private static Phase phase = Phase.NONE;
    private static long phaseStart;
    private static long phaseFrames;
    private static double autoOff;
    private static boolean autoRestore;

    // last result for F3 and the screen
    private static double lastOn = -1;
    private static double lastOff = -1;
    private static long lastAt;
    private static boolean lastAtLimit;

    private AbTest() {
    }

    public static boolean running() {
        return phase != Phase.NONE;
    }

    public static boolean hasResult() {
        return lastOn > 0 && lastOff > 0;
    }

    public static double lastOn() {
        return lastOn;
    }

    public static double lastOff() {
        return lastOff;
    }

    public static long lastAtMillis() {
        return lastAt;
    }

    /** Short text for F3 / screen, e.g. "ON 143 · OFF 61 FPS (+134%)", or null. */
    public static String resultLine() {
        if (!hasResult()) {
            return null;
        }
        return Texts.get("tailwind.ab.short", "ON %1$s · OFF %2$s FPS (%3$s)")
                .replace("%1$s", fps(lastOn)).replace("%2$s", fps(lastOff)).replace("%3$s", Texts.percentChange(lastOff, lastOn));
    }

    public static MutableComponent result() {
        if (!hasResult()) {
            return Texts.ui("tailwind.ab.none").withStyle(ChatFormatting.GRAY);
        }
        MutableComponent c = Texts.ui("tailwind.ab.result", fps(lastOn), fps(lastOff), Texts.percentChange(lastOff, lastOn));
        if (lastAtLimit) {
            c.append(" ").append(Texts.ui("tailwind.ab.limit").withStyle(ChatFormatting.GOLD));
        }
        return c;
    }

    private static String fps(double v) {
        return Long.toString(Math.round(v));
    }

    // ---- per tick

    static void tick(Minecraft mc) {
        long now = System.nanoTime();
        boolean valid = measurable(mc);
        if (!valid) {
            sampleValid = false;
            if (pending && mc.screen != null && !(mc.screen instanceof TailwindScreen)) {
                pending = false;
            }
            if (phase != Phase.NONE) {
                cancelAuto(Texts.ui("tailwind.ab.cancelled").withStyle(ChatFormatting.RED));
            }
        }
        if (phase != Phase.NONE) {
            tickAuto(now);
            return;
        }
        if (!valid) {
            return;
        }
        if (!sampleValid) {
            sampleValid = true;
            sampleStart = now;
            sampleFrames = Stats.frame();
            return;
        }
        long dt = now - sampleStart;
        if (dt < 1_000_000_000L) {
            return;
        }
        double fps = (Stats.frame() - sampleFrames) * 1e9 / dt;
        sampleStart = now;
        sampleFrames = Stats.frame();
        boolean on = Config.enabled();
        RING[ringPos] = fps;
        RING_ON[ringPos] = on;
        ringPos = (ringPos + 1) % RING.length;
        ringSize = Math.min(ringSize + 1, RING.length);

        if (pending && on != pendingBeforeOn && System.currentTimeMillis() - pendingSince >= SETTLE_MS) {
            pendingSum += fps;
            pendingCount++;
            if (pendingCount >= SAMPLES) {
                finishManual(pendingSum / pendingCount);
            }
        }
    }

    private static boolean measurable(Minecraft mc) {
        return mc.level != null && focused(mc) && (mc.screen == null || mc.screen instanceof TailwindScreen)
                && !AfkBoost.active();
    }

    private static boolean focused(Minecraft mc) {
        return mc.isWindowActive() || ignoreFocusForTest;
    }

    /** Test builds: the hidden test window never has the focus. */
    public static volatile boolean ignoreFocusForTest;

    /** Called right after the toggle key switched Tailwind. */
    static void onToggled(boolean nowOn) {
        if (!Config.get().general.toggleCompare) {
            pending = false;
            return;
        }
        // average of the last samples taken in the old state
        double sum = 0;
        int n = 0;
        for (int i = 1; i <= ringSize && n < SAMPLES; i++) {
            int idx = (ringPos - i + RING.length) % RING.length;
            if (RING_ON[idx] == nowOn) {
                break;
            }
            sum += RING[idx];
            n++;
        }
        sampleValid = false; // start a fresh sample in the new state
        if (n == 0) {
            pending = false;
            return;
        }
        pending = true;
        pendingBeforeOn = !nowOn;
        pendingBefore = sum / n;
        pendingSince = System.currentTimeMillis();
        pendingSum = 0;
        pendingCount = 0;
    }

    private static void finishManual(double after) {
        pending = false;
        double on = pendingBeforeOn ? pendingBefore : after;
        double off = pendingBeforeOn ? after : pendingBefore;
        store(on, off);
        Ui.actionBar(Component.literal("Tailwind: ").withStyle(ChatFormatting.GOLD).append(result().withStyle(ChatFormatting.WHITE)));
    }

    private static void store(double on, double off) {
        lastOn = on;
        lastOff = off;
        lastAt = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        int limit = mc.options.framerateLimit().get();
        double cap = limit >= 260 ? Double.MAX_VALUE : limit;
        if (mc.options.enableVsync().get()) {
            cap = Math.min(cap, Math.max(30, mc.getWindow().getRefreshRate()));
        }
        // both close to the frame limit: the limit, not Tailwind, decides the number
        double max = Math.max(on, off);
        lastAtLimit = cap < Double.MAX_VALUE && max >= 0.93 * cap && Math.abs(on - off) < 0.07 * max;
    }

    // ---- automatic test

    /** Starts the automatic test (off, then on). Returns false when it cannot run right now. */
    public static boolean startAuto() {
        Minecraft mc = Minecraft.getInstance();
        if (phase != Phase.NONE || mc.level == null || !focused(mc) || !Config.enabled()) {
            return false;
        }
        AfkBoost.end(false);
        pending = false;
        autoRestore = true;
        Config.get().general.enabled = false;
        Ui.applyWithoutSaving();
        begin(Phase.OFF_SETTLE);
        return true;
    }

    public static float autoProgress() {
        long t = (System.nanoTime() - phaseStart) / 1_000_000L;
        float total = 2 * (SETTLE_MS + AUTO_MEASURE_MS);
        float done = switch (phase) {
            case NONE -> 0;
            case OFF_SETTLE -> t;
            case OFF_MEASURE -> SETTLE_MS + t;
            case ON_SETTLE -> SETTLE_MS + AUTO_MEASURE_MS + t;
            case ON_MEASURE -> 2 * SETTLE_MS + AUTO_MEASURE_MS + t;
        };
        return Math.min(1f, done / total);
    }

    /** "Measuring without Tailwind…" while the automatic test runs, else null. */
    public static Component autoStatus() {
        return switch (phase) {
            case NONE -> null;
            case OFF_SETTLE, OFF_MEASURE -> Texts.ui("tailwind.ab.measuring_off");
            case ON_SETTLE, ON_MEASURE -> Texts.ui("tailwind.ab.measuring_on");
        };
    }

    private static void begin(Phase p) {
        phase = p;
        phaseStart = System.nanoTime();
        phaseFrames = Stats.frame();
    }

    private static void tickAuto(long now) {
        long ms = (now - phaseStart) / 1_000_000L;
        switch (phase) {
            case OFF_SETTLE -> {
                if (ms >= SETTLE_MS) {
                    begin(Phase.OFF_MEASURE);
                }
            }
            case OFF_MEASURE -> {
                if (ms >= AUTO_MEASURE_MS) {
                    autoOff = (Stats.frame() - phaseFrames) * 1e9 / (now - phaseStart);
                    Config.get().general.enabled = true;
                    Ui.applyWithoutSaving();
                    begin(Phase.ON_SETTLE);
                }
            }
            case ON_SETTLE -> {
                if (ms >= SETTLE_MS) {
                    begin(Phase.ON_MEASURE);
                }
            }
            case ON_MEASURE -> {
                if (ms >= AUTO_MEASURE_MS) {
                    double on = (Stats.frame() - phaseFrames) * 1e9 / (now - phaseStart);
                    phase = Phase.NONE;
                    autoRestore = false;
                    store(on, autoOff);
                }
            }
            default -> {
            }
        }
    }

    /** Stops a running automatic test and switches Tailwind back on (the saved state). */
    public static void cancelAuto(Component why) {
        if (phase == Phase.NONE) {
            return;
        }
        phase = Phase.NONE;
        if (autoRestore) {
            autoRestore = false;
            Config.get().general.enabled = true;
            Ui.applyWithoutSaving();
        }
        if (why != null) {
            Ui.actionBar(why);
        }
    }

    /** Test hook: sets a result directly. */
    public static void setResultForTest(double on, double off) {
        lastOn = on;
        lastOff = off;
        lastAt = System.currentTimeMillis();
        lastAtLimit = false;
    }
}
