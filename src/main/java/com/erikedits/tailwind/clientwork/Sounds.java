package com.erikedits.tailwind.clientwork;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.stats.Stats;

/**
 * Sound work on the main thread.
 *
 * Async sound start: vanilla's SoundEngine.play asks the sound thread for an OpenAL source and waits for the answer
 * (CompletableFuture.join), once per sound. On a farm with hundreds of sounds a second that wait - thread wake-up
 * plus everything already queued on the sound thread - lands on the frame. Tailwind hands back a channel handle at
 * once and lets the sound thread attach the source; every later command for that sound is queued behind it on the
 * same thread, so the sound plays exactly as before. Only for the static pool (short sounds); music and records
 * (streaming pool) keep the vanilla path because the music manager reads the start result.
 */
public final class Sounds {
    public static final Stats.Counter ASYNC_STARTS = Stats.counter("clientwork.sound_async_starts");
    public static final Stats.Counter ASYNC_NO_CHANNEL = Stats.counter("clientwork.sound_no_channel");

    private static volatile boolean async;

    private Sounds() {
    }

    public static void init() {
        Config.onChange(cfg -> async = cfg.general.enabled && cfg.clientWork.asyncSoundStart);
    }

    public static boolean asyncStart() {
        return async;
    }
}
