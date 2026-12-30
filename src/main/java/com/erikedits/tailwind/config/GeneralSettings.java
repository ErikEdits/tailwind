package com.erikedits.tailwind.config;

/**
 * Settings section "general" (lang keys tailwind.option.general.&lt;field&gt;).
 * Area "ui": everything after the master switch.
 */
public final class GeneralSettings {
    /** Master switch: when false every Tailwind feature behaves like vanilla. */
    @Option
    public boolean enabled = true;

    // ---- AFK boost: a stronger preset while the game is focused but nobody touches it

    /** After {@link #afkMinutes} without any key, mouse or scroll input, apply {@link #afkPreset} until the next input. */
    @Option(group = "afk")
    public boolean afkBoost = false;

    @Option(min = 1, max = 30, step = 1, unit = "minutes", group = "afk")
    public int afkMinutes = 5;

    @Option(group = "afk")
    public AfkPreset afkPreset = AfkPreset.MAX_FPS;

    // ---- feedback: how Tailwind shows what it does

    /** What the Tailwind lines in the F3 screen show. */
    @Option(group = "feedback")
    public DebugInfo debugInfo = DebugInfo.COMPACT;

    /** After the toggle key: measure the FPS before and after and show both in the action bar. */
    @Option(group = "feedback")
    public boolean toggleCompare = true;

    /** Presets the AFK boost can use (file names in assets/tailwind/presets, lower case). */
    public enum AfkPreset {
        FARM,
        MAX_FPS
    }

    public enum DebugInfo {
        OFF,
        COMPACT,
        FULL
    }
}
