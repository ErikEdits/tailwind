package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.GeneralSettings;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Tailwind block in the F3 screen (1.21.11 debug entry "tailwind", shown with the overlay by default; F3+F6
 * can set it to always/never like any vanilla entry). Shows on/off, preset, AFK boost, the last A/B result,
 * the counters that are not zero and the mods Tailwind steps aside for.
 *
 * Cheap: the lines are rebuilt at most every 500 ms and handed out as the same list in between; nothing is
 * allocated in the frames in between.
 */
public final class FarmDebugEntry implements DebugScreenEntry {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("tailwind", "tailwind");
    private static final long REBUILD_NANOS = 500_000_000L;
    private static final int COMPACT_LINE_WIDTH = 64;

    private static List<String> lines = List.of();
    private static long builtAt;
    private static boolean dirty = true;
    private static Language labelsFor;
    private static final Map<Stats.Counter, String> LABELS = new IdentityHashMap<>();
    private static String steppedAside;

    /** Rebuild on the next frame (settings changed). */
    public static void invalidate() {
        dirty = true;
    }

    @Override
    public void display(DebugScreenDisplayer out, @Nullable Level level, @Nullable LevelChunk clientChunk, @Nullable LevelChunk serverChunk) {
        long now = System.nanoTime();
        if (dirty || now - builtAt > REBUILD_NANOS) {
            lines = build();
            builtAt = now;
            dirty = false;
        }
        if (!lines.isEmpty()) {
            out.addToGroup(ID, lines);
        }
    }

    /** Also with reduced debug info (servers that hide coordinates): nothing here gives away where the player is. */
    @Override
    public boolean isAllowed(boolean reducedDebugInfo) {
        return true;
    }

    /** The current lines (tests). */
    public static List<String> currentLines() {
        return build();
    }

    private static List<String> build() {
        GeneralSettings.DebugInfo mode = Config.get().general.debugInfo;
        if (mode == GeneralSettings.DebugInfo.OFF) {
            return List.of();
        }
        Language lang = Language.getInstance();
        if (lang != labelsFor) {
            LABELS.clear();
            labelsFor = lang;
            steppedAside = null;
        }
        List<String> out = new ArrayList<>();

        // headline
        StringBuilder head = new StringBuilder();
        head.append(ChatFormatting.GOLD).append("[Tailwind] ").append(ChatFormatting.RESET);
        if (Config.enabled()) {
            head.append(ChatFormatting.GREEN).append(Texts.get("tailwind.debug.on", "ON")).append(ChatFormatting.RESET);
            if (AfkBoost.active()) {
                head.append(" · ").append(ChatFormatting.AQUA).append(Texts.get("tailwind.debug.afk", "AFK boost"))
                        .append(": ").append(Ui.presetName(AfkBoost.activePreset()).getString()).append(ChatFormatting.RESET);
            } else {
                Presets.Preset p = Presets.active();
                head.append(" · ").append(p == null ? Texts.get("tailwind.preset.custom", "Custom") : Ui.presetName(p.name()).getString());
            }
        } else {
            head.append(ChatFormatting.RED).append(Texts.get("tailwind.debug.off", "OFF (vanilla)")).append(ChatFormatting.RESET);
        }
        out.add(head.toString());
        String ab = AbTest.resultLine();
        if (ab != null) {
            out.add(Texts.get("tailwind.debug.ab", "A/B") + ": " + ab);
        }

        // counters
        List<Stats.Counter> all = Stats.all();
        if (mode == GeneralSettings.DebugInfo.FULL) {
            for (Stats.Counter c : all) {
                out.add(label(c) + ": " + (c.gauge ? Texts.compact(c.lastFrame())
                        : Texts.compact(c.lastFrame()) + Texts.get("tailwind.debug.per_frame", "/f") + ", " + Texts.compact(c.perSecond()) + Texts.get("tailwind.debug.per_second", "/s")));
            }
        } else {
            StringBuilder line = new StringBuilder();
            for (Stats.Counter c : all) {
                long v = c.gauge ? c.lastFrame() : c.perSecond();
                if (v == 0) {
                    continue;
                }
                String part = label(c) + " " + Texts.compact(v) + (c.gauge ? "" : Texts.get("tailwind.debug.per_second", "/s"));
                if (!line.isEmpty() && line.length() + 3 + part.length() > COMPACT_LINE_WIDTH) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                if (!line.isEmpty()) {
                    line.append(" · ");
                }
                line.append(part);
            }
            if (!line.isEmpty()) {
                out.add(line.toString());
            }
        }

        // other mods
        if (steppedAside == null) {
            steppedAside = CompatNotes.steppedAsideNames();
        }
        if (!steppedAside.isEmpty()) {
            out.add(ChatFormatting.GRAY + Texts.get("tailwind.debug.steps_aside", "Steps aside for") + ": " + steppedAside);
        }
        return List.copyOf(out);
    }

    private static String label(Stats.Counter c) {
        String l = LABELS.get(c);
        if (l == null) {
            l = Texts.get("tailwind.stat." + c.id, c.id);
            LABELS.put(c, l);
        }
        return l;
    }
}
