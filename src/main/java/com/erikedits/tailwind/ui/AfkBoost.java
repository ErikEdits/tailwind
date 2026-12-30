package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.GeneralSettings;
import com.erikedits.tailwind.ui.ConfigModel.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.Map;

/**
 * AFK boost: after {@code general.afkMinutes} without any key, mouse button, scroll or mouse movement in the
 * game window, the chosen preset is applied for the time being. The first input puts the user's own settings
 * back. The boosted values are never written to config/tailwind.json (listeners run, the file is untouched).
 *
 * Input comes from vanilla's own idle tracker (FramerateLimitTracker.onInputReceived, see the ui mixin), so it
 * counts exactly what vanilla's "inactivity FPS limit: AFK" counts. Dynamic FPS (lower FPS in the background)
 * works on top of this; the boost is meant for a focused but idle game at the farm.
 */
public final class AfkBoost {
    private static volatile long lastInputMillis = System.currentTimeMillis();
    private static Map<Setting, Object> saved;
    private static String activePreset;
    private static long activeSince;

    private AfkBoost() {
    }

    /** Any input (called from the input mixin on the render thread). Cheap when the boost is not active. */
    public static void onInput() {
        lastInputMillis = System.currentTimeMillis();
        if (saved != null) {
            end(true);
        }
    }

    public static boolean active() {
        return saved != null;
    }

    public static String activePreset() {
        return activePreset;
    }

    public static long activeSinceMillis() {
        return activeSince;
    }

    public static long idleMillis() {
        return System.currentTimeMillis() - lastInputMillis;
    }

    /** Test hook: pretend the last input was this long ago. */
    public static void setIdleForTest(long millis) {
        lastInputMillis = System.currentTimeMillis() - millis;
    }

    /** Client tick. */
    static void tick(Minecraft mc) {
        GeneralSettings g = Config.get().general;
        if (saved != null) {
            // something outside "input" changed the situation: give the settings back
            if (!g.afkBoost || mc.level == null || mc.screen instanceof TailwindScreen) {
                end(false);
            }
            return;
        }
        if (!g.afkBoost || !Config.enabled() || mc.level == null || mc.player == null || mc.screen instanceof TailwindScreen
                || AbTest.running()) {
            return;
        }
        if (idleMillis() >= g.afkMinutes * 60_000L) {
            begin(mc, g.afkPreset.name().toLowerCase(Locale.ROOT));
        }
    }

    private static void begin(Minecraft mc, String preset) {
        if (Presets.get(preset) == null) {
            return;
        }
        saved = ConfigModel.snapshot();
        activePreset = preset;
        activeSince = System.currentTimeMillis();
        boolean afkBoost = Config.get().general.afkBoost;
        Presets.apply(preset);
        // the boost must never switch itself off or change what the user picked for it
        Config.get().general.afkBoost = afkBoost;
        Config.get().general.enabled = true;
        Ui.applyWithoutSaving();
        Tailwind.LOG.info("Tailwind: AFK boost on (preset {})", preset);
        Ui.actionBar(Texts.ui("tailwind.afk.on", Ui.presetName(preset)).withStyle(ChatFormatting.GOLD));
    }

    /** Puts the user's settings back (on input, world change, or when the boost is switched off). */
    public static void end(boolean byInput) {
        Map<Setting, Object> s = saved;
        if (s == null) {
            return;
        }
        saved = null;
        String preset = activePreset;
        activePreset = null;
        ConfigModel.restore(s);
        Ui.applyWithoutSaving();
        long minutes = Math.max(0, (System.currentTimeMillis() - activeSince) / 60_000L);
        Tailwind.LOG.info("Tailwind: AFK boost off after {} min", minutes);
        if (byInput && Minecraft.getInstance().level != null) {
            Ui.actionBar(Texts.ui("tailwind.afk.off", Ui.presetName(preset)).withStyle(ChatFormatting.GRAY));
        }
    }
}
