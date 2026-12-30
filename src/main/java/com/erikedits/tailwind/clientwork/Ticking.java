package com.erikedits.tailwind.clientwork;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Minecraft;

/** Client world ticking that is not drawing: interpolation of server-moved entities, random display ticks. */
public final class Ticking {
    public static final Stats.Counter IDLE_INTERPOLATION_SKIPPED = Stats.counter("clientwork.interpolation_checks_skipped");

    private static volatile boolean idleInterpolation;

    private Ticking() {
    }

    public static void init() {
        Config.onChange(cfg -> idleInterpolation = cfg.general.enabled && cfg.clientWork.idleInterpolation);
    }

    /** Only on the render thread: the integrated server must count nothing and behave exactly like vanilla. */
    public static boolean idleInterpolation() {
        return idleInterpolation && Minecraft.getInstance().isSameThread();
    }
}
