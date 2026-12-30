package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.ui.ConfigModel.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/**
 * Every UI text goes through here: a missing lang key never shows up as a raw key or crashes, it falls back
 * to readable text made from the field/group/section name ("crowdLimit" becomes "Crowd limit").
 */
public final class Texts {
    private Texts() {
    }

    public static boolean has(String key) {
        return Language.getInstance().has(key);
    }

    /** The translation, or the fallback when the key is missing. */
    public static String get(String key, String fallback) {
        return Language.getInstance().getOrDefault(key, fallback);
    }

    public static MutableComponent tr(String key, String fallback, Object... args) {
        return Component.translatableWithFallback(key, fallback, args);
    }

    /** UI text that must exist in lang-src/ui (falls back to the last key part, humanized). */
    public static MutableComponent ui(String key, Object... args) {
        return Component.translatableWithFallback(key, humanize(key.substring(key.lastIndexOf('.') + 1)), args);
    }

    // ---- names

    public static MutableComponent section(String sectionKey) {
        return tr("tailwind.section." + sectionKey, humanize(sectionKey));
    }

    public static MutableComponent group(String group) {
        return tr("tailwind.group." + group, humanize(group));
    }

    public static MutableComponent label(Setting s) {
        return tr(s.langKey, humanize(s.name));
    }

    /** The explanation, or null when there is none. */
    public static Component tooltip(Setting s) {
        String key = s.langKey + ".tooltip";
        return has(key) ? Component.translatable(key) : null;
    }

    public static MutableComponent enumValue(Setting s, Enum<?> value) {
        String v = value.name().toLowerCase(Locale.ROOT);
        return tr(s.langKey + "." + v, humanize(v));
    }

    public static Component enumTooltip(Setting s, Enum<?> value) {
        String key = s.langKey + "." + value.name().toLowerCase(Locale.ROOT) + ".tooltip";
        return has(key) ? Component.translatable(key) : null;
    }

    public static MutableComponent onOff(boolean on) {
        return on ? CommonComponents.OPTION_ON.copy().withStyle(ChatFormatting.GREEN) : CommonComponents.OPTION_OFF.copy().withStyle(ChatFormatting.RED);
    }

    /** Value text for a setting: "ON", "48 blocks", "No limit", "Max FPS". */
    public static MutableComponent value(Setting s, Object value) {
        if (value instanceof Boolean b) {
            return onOff(b);
        }
        if (value instanceof Enum<?> e) {
            return enumValue(s, e);
        }
        if (value instanceof Number n) {
            double d = n.doubleValue();
            if (s.isSpecial(d)) {
                return tr(s.langKey + ".special", get("options.off", "Off"));
            }
            return Component.literal(unit(s.option.unit(), s.formatNumber(d)));
        }
        return Component.literal(String.valueOf(value));
    }

    /** "48" + unit "blocks" → "48 blocks" (lang tailwind.unit.&lt;unit&gt; with %s for the number). */
    public static String unit(String unit, String number) {
        if (unit == null || unit.isEmpty()) {
            return number;
        }
        String pattern = get("tailwind.unit." + unit, "%s " + unit.replace('_', ' '));
        return pattern.contains("%s") ? pattern.replace("%s", number) : number + " " + pattern;
    }

    // ---- formatting

    /** "crowdLimit" / "crowd_limit" / "max_fps" → "Crowd limit" / "Max fps". */
    public static String humanize(String id) {
        if (id == null || id.isEmpty()) {
            return "";
        }
        StringBuilder b = new StringBuilder(id.length() + 4);
        char prev = 0;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (c == '_' || c == '-' || c == '.') {
                if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') {
                    b.append(' ');
                }
            } else if (Character.isUpperCase(c) && i > 0 && (Character.isLowerCase(prev) || Character.isDigit(prev))) {
                b.append(' ').append(Character.toLowerCase(c));
            } else if (Character.isDigit(c) && i > 0 && Character.isLetter(prev)) {
                b.append(' ').append(c);
            } else {
                b.append(b.length() == 0 ? c : Character.toLowerCase(c));
            }
            prev = c;
        }
        String s = b.toString().trim();
        return s.isEmpty() ? id : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** 950 → "950", 12345 → "12.3k", 4_500_000 → "4.5M". Allocates; call it when caches are rebuilt only. */
    public static String compact(long v) {
        long a = Math.abs(v);
        if (a < 1000) {
            return Long.toString(v);
        }
        if (a < 10_000) {
            return oneDecimal(v / 1000.0) + "k";
        }
        if (a < 1_000_000) {
            return (v / 1000) + "k";
        }
        if (a < 10_000_000) {
            return oneDecimal(v / 1_000_000.0) + "M";
        }
        return (v / 1_000_000) + "M";
    }

    private static String oneDecimal(double d) {
        long tenths = Math.round(d * 10);
        long whole = tenths / 10;
        long frac = Math.abs(tenths % 10);
        return frac == 0 ? Long.toString(whole) : whole + "." + frac;
    }

    /** "+134%" / "-12%" (rounded), relative change from a to b. */
    public static String percentChange(double from, double to) {
        if (from <= 0) {
            return "";
        }
        long p = Math.round((to - from) * 100.0 / from);
        return (p > 0 ? "+" : "") + p + "%";
    }
}
