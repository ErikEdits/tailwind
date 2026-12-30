package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.TailwindConfig;
import com.erikedits.tailwind.config.Option;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Reflection view of the settings: every public section field of {@link TailwindConfig} and every public
 * {@link Option} field in it, in declaration order. The settings screen, the presets and the AFK boost all
 * work on this model, so a field another area adds shows up everywhere without any UI code.
 *
 * Values are always read from and written to {@link Config#get()} at the moment of use (the config object
 * is replaced by "defaults" and by a reload, so nothing here holds on to a section instance).
 */
public final class ConfigModel {
    private static final Map<String, Section> EXTRA = new LinkedHashMap<>();
    private static volatile List<Section> sections;

    private ConfigModel() {
    }

    /** All sections (with or without options), in screen order. */
    public static List<Section> sections() {
        List<Section> s = sections;
        if (s == null) {
            s = build();
            sections = s;
        }
        return s;
    }

    public static Section section(String key) {
        for (Section s : sections()) {
            if (s.key.equals(key)) {
                return s;
            }
        }
        return null;
    }

    /** "section.field" → option, or null. */
    public static Setting find(String path) {
        int dot = path.indexOf('.');
        if (dot <= 0) {
            return null;
        }
        Section s = section(path.substring(0, dot));
        return s == null ? null : s.setting(path.substring(dot + 1));
    }

    /**
     * Adds a section that is not a field of {@link TailwindConfig} (test builds use this for sample settings).
     * The supplier hands out the live instance; it is not saved with config/tailwind.json.
     */
    public static synchronized void registerExtraSection(String key, Class<?> type, Supplier<Object> instance) {
        EXTRA.put(key, new Section(key, type, null, instance));
        sections = null;
    }

    private static synchronized List<Section> build() {
        List<Section> out = new ArrayList<>();
        for (Field f : TailwindConfig.class.getDeclaredFields()) {
            int m = f.getModifiers();
            if (!Modifier.isPublic(m) || Modifier.isStatic(m)) {
                continue;
            }
            out.add(new Section(f.getName(), f.getType(), f, null));
        }
        out.addAll(EXTRA.values());
        return Collections.unmodifiableList(out);
    }

    // ---- sections

    public static final class Section {
        public final String key;
        public final Class<?> type;
        private final Field field;
        private final Supplier<Object> extra;
        public final List<Setting> settings;

        Section(String key, Class<?> type, Field field, Supplier<Object> extra) {
            this.key = key;
            this.type = type;
            this.field = field;
            this.extra = extra;
            List<Setting> list = new ArrayList<>();
            for (Field f : type.getDeclaredFields()) {
                int m = f.getModifiers();
                Option o = f.getAnnotation(Option.class);
                if (o == null || !Modifier.isPublic(m) || Modifier.isStatic(m) || Modifier.isFinal(m)) {
                    continue;
                }
                Setting.Kind kind = Setting.kindOf(f.getType(), o);
                if (kind == null) {
                    Tailwind.LOG.warn("Tailwind: setting {}.{} has a type the settings screen cannot show ({})", key, f.getName(), f.getType().getSimpleName());
                    continue;
                }
                list.add(new Setting(this, f, o, kind));
            }
            this.settings = Collections.unmodifiableList(list);
        }

        /** The live section object of the current config. */
        public Object instance() {
            if (extra != null) {
                return extra.get();
            }
            try {
                return field.get(Config.get());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        /** A fresh section object with the default values. */
        public Object defaults() {
            try {
                var c = type.getDeclaredConstructor();
                c.setAccessible(true);
                return c.newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Tailwind: section " + key + " has no default constructor", e);
            }
        }

        /** Saved with config/tailwind.json (false for extra test sections). */
        public boolean persistent() {
            return field != null;
        }

        public Setting setting(String name) {
            for (Setting s : settings) {
                if (s.name.equals(name)) {
                    return s;
                }
            }
            return null;
        }

        public boolean isEmpty() {
            return settings.isEmpty();
        }

        public void resetToDefaults() {
            Object d = defaults();
            for (Setting s : settings) {
                s.set(s.read(d));
            }
        }

        public boolean isDefault() {
            for (Setting s : settings) {
                if (!s.isDefault()) {
                    return false;
                }
            }
            return true;
        }
    }

    // ---- single settings

    public static final class Setting {
        public enum Kind { BOOLEAN, INT, LONG, FLOAT, DOUBLE, ENUM, NUMBER_FREE }

        public final Section section;
        public final Field field;
        public final Option option;
        public final Kind kind;
        public final String name;
        /** "section.field", the key used by presets. */
        public final String path;
        /** tailwind.option.&lt;section&gt;.&lt;field&gt; */
        public final String langKey;
        private final Object defaultValue;
        private final int decimals;

        Setting(Section section, Field field, Option option, Kind kind) {
            this.section = section;
            this.field = field;
            this.option = option;
            this.kind = kind;
            this.name = field.getName();
            this.path = section.key + "." + name;
            this.langKey = "tailwind.option." + section.key + "." + name;
            this.defaultValue = read(section.defaults());
            this.decimals = decimalsOf(option.step());
        }

        static Kind kindOf(Class<?> t, Option o) {
            boolean ranged = o.max() > o.min();
            if (t == boolean.class) {
                return Kind.BOOLEAN;
            }
            if (t.isEnum()) {
                return Kind.ENUM;
            }
            if (t == int.class) {
                return ranged ? Kind.INT : Kind.NUMBER_FREE;
            }
            if (t == long.class) {
                return ranged ? Kind.LONG : Kind.NUMBER_FREE;
            }
            if (t == float.class) {
                return ranged ? Kind.FLOAT : Kind.NUMBER_FREE;
            }
            if (t == double.class) {
                return ranged ? Kind.DOUBLE : Kind.NUMBER_FREE;
            }
            return null;
        }

        public boolean isNumeric() {
            return kind == Kind.INT || kind == Kind.LONG || kind == Kind.FLOAT || kind == Kind.DOUBLE || kind == Kind.NUMBER_FREE;
        }

        public boolean isIntegral() {
            Class<?> t = field.getType();
            return t == int.class || t == long.class;
        }

        public String group() {
            return option.group();
        }

        public Object get() {
            return read(section.instance());
        }

        Object read(Object instance) {
            try {
                return field.get(instance);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        /** Sets the value on the live config (numbers are clamped to the range and rounded to the step). */
        public void set(Object value) {
            Object v = coerce(value);
            if (v == null) {
                return;
            }
            try {
                field.set(section.instance(), v);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        public Object defaultValue() {
            return defaultValue;
        }

        public boolean isDefault() {
            return valueEquals(get(), defaultValue);
        }

        public void reset() {
            set(defaultValue);
        }

        public double getNumber() {
            Object v = get();
            return v instanceof Number n ? n.doubleValue() : 0;
        }

        public boolean getBoolean() {
            return Boolean.TRUE.equals(get());
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        public Enum<?>[] enumValues() {
            return ((Class<? extends Enum>) field.getType()).getEnumConstants();
        }

        public boolean hasSpecial() {
            return !Double.isNaN(option.special());
        }

        public boolean isSpecial(double v) {
            return hasSpecial() && Math.abs(v - option.special()) < 1e-9;
        }

        public int decimals() {
            return decimals;
        }

        /**
         * Turns any reasonable input (Boolean, Number, enum, String from a preset file) into the field's type,
         * or null when it does not fit.
         */
        public Object coerce(Object value) {
            if (value == null) {
                return null;
            }
            Class<?> t = field.getType();
            if (t == boolean.class) {
                if (value instanceof Boolean b) {
                    return b;
                }
                if (value instanceof String s && (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false"))) {
                    return Boolean.parseBoolean(s);
                }
                return null;
            }
            if (t.isEnum()) {
                if (t.isInstance(value)) {
                    return value;
                }
                String s = value.toString();
                for (Enum<?> e : enumValues()) {
                    if (e.name().equalsIgnoreCase(s)) {
                        return e;
                    }
                }
                return null;
            }
            double d;
            if (value instanceof Number n) {
                d = n.doubleValue();
            } else if (value instanceof String s) {
                try {
                    d = Double.parseDouble(s.trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            } else {
                return null;
            }
            if (Double.isNaN(d)) {
                return null;
            }
            d = snap(d);
            if (t == int.class) {
                return (int) Math.round(d);
            }
            if (t == long.class) {
                return Math.round(d);
            }
            if (t == float.class) {
                return (float) d;
            }
            return d;
        }

        /** Clamps to [min, max] (the special value is allowed even outside) and rounds to the step. */
        public double snap(double d) {
            if (isSpecial(d)) {
                return option.special();
            }
            double min = option.min();
            double max = option.max();
            if (max > min) {
                d = Math.max(min, Math.min(max, d));
                double step = option.step();
                if (step > 0) {
                    d = min + Math.round((d - min) / step) * step;
                    d = Math.max(min, Math.min(max, d));
                }
            }
            if (isIntegral()) {
                d = Math.round(d);
            } else if (decimals >= 0 && decimals < 10) {
                d = BigDecimal.valueOf(d).setScale(decimals, java.math.RoundingMode.HALF_UP).doubleValue();
            }
            return d;
        }

        /** Plain number text, e.g. "48", "0.75" (no unit). */
        public String formatNumber(double v) {
            if (isIntegral() || decimals == 0) {
                return Long.toString(Math.round(v));
            }
            return BigDecimal.valueOf(v).setScale(Math.max(0, decimals), java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        }

        /** Value text for presets/logs (not translated): numbers plain, enums lower case. */
        public String describe(Object value) {
            if (value instanceof Enum<?> e) {
                return e.name().toLowerCase(Locale.ROOT);
            }
            if (value instanceof Number n) {
                return formatNumber(n.doubleValue());
            }
            return String.valueOf(value);
        }

        @Override
        public String toString() {
            return path;
        }

        public static boolean valueEquals(Object a, Object b) {
            if (a instanceof Number x && b instanceof Number y) {
                return Math.abs(x.doubleValue() - y.doubleValue()) < 1e-9;
            }
            return java.util.Objects.equals(a, b);
        }

        private static int decimalsOf(double step) {
            if (!(step > 0) || Double.isInfinite(step)) {
                return 2;
            }
            int scale = BigDecimal.valueOf(step).stripTrailingZeros().scale();
            return Math.max(0, Math.min(6, scale));
        }
    }

    // ---- snapshots (AFK boost, A/B test, presets)

    /** All option values of all persistent sections. */
    public static Map<Setting, Object> snapshot() {
        Map<Setting, Object> m = new LinkedHashMap<>();
        for (Section s : sections()) {
            if (!s.persistent()) {
                continue;
            }
            for (Setting o : s.settings) {
                m.put(o, o.get());
            }
        }
        return m;
    }

    public static void restore(Map<Setting, Object> snapshot) {
        for (Map.Entry<Setting, Object> e : snapshot.entrySet()) {
            e.getKey().set(e.getValue());
        }
    }
}
