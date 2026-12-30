package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.ui.ConfigModel.Section;
import com.erikedits.tailwind.ui.ConfigModel.Setting;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Named presets from {@code assets/tailwind/presets/<name>.json} in the jar. A preset file maps
 * {@code "section.field"} to a value; keys starting with "_" are notes ("_order" sorts the buttons):
 * <pre>
 *   { "_order": 3, "_comment": "...", "entities.crowdLimit": 16, "particles.mode": "reduced" }
 * </pre>
 * Applying a preset first puts every feature section (all sections except "general") back to its defaults
 * and then sets the listed values, so the result does not depend on what was set before. "general" settings
 * (master switch, AFK boost, F3 info) are kept unless the file lists them. Unknown keys are ignored with one
 * log line (settings of other areas may come later).
 *
 * Names and descriptions: tailwind.preset.&lt;name&gt; and tailwind.preset.&lt;name&gt;.tooltip.
 */
public final class Presets {
    /** Built-in names in button order, used when a file has no "_order". */
    private static final List<String> KNOWN = List.of("vanilla_like", "balanced", "farm", "max_fps");
    private static final Set<String> WARNED = new HashSet<>();
    private static volatile List<Preset> loaded;

    private Presets() {
    }

    public record Preset(String name, int order, Map<String, JsonElement> values) {
        /** The value this preset gives a setting (its listed value, else the setting's default for feature sections). */
        Object target(Setting s) {
            JsonElement e = values.get(s.path);
            if (e != null) {
                Object v = s.coerce(toJava(e));
                if (v != null) {
                    return v;
                }
            }
            return touches(s) ? s.defaultValue() : null;
        }

        /** True for settings this preset sets: feature sections always, "general" only when listed. */
        boolean touches(Setting s) {
            return !s.section.key.equals("general") || values.containsKey(s.path);
        }
    }

    public static List<Preset> all() {
        List<Preset> l = loaded;
        if (l == null) {
            l = load();
            loaded = l;
        }
        return l;
    }

    public static Preset get(String name) {
        for (Preset p : all()) {
            if (p.name.equals(name)) {
                return p;
            }
        }
        return null;
    }

    /** Applies the preset to the live config (in place). The caller saves (or, for the AFK boost, does not). */
    public static boolean apply(String name) {
        Preset p = get(name);
        if (p == null) {
            Tailwind.LOG.warn("Tailwind: preset {} not found", name);
            return false;
        }
        for (Section section : ConfigModel.sections()) {
            if (!section.persistent()) {
                continue;
            }
            for (Setting s : section.settings) {
                Object v = p.target(s);
                if (v != null) {
                    s.set(v);
                }
            }
        }
        return true;
    }

    /** The preset the current settings match exactly, or null ("custom"). */
    public static Preset active() {
        // several can match while preset files are still (nearly) empty: then the one listing the fewest values,
        // and "balanced" (= the defaults) before the others
        Preset best = null;
        for (Preset p : all()) {
            if (!matches(p)) {
                continue;
            }
            if (best == null || p.values.size() < best.values.size()
                    || (p.values.size() == best.values.size() && p.name.equals("balanced"))) {
                best = p;
            }
        }
        return best;
    }

    public static boolean matches(Preset p) {
        for (Section section : ConfigModel.sections()) {
            if (!section.persistent()) {
                continue;
            }
            for (Setting s : section.settings) {
                Object v = p.target(s);
                if (v != null && !Setting.valueEquals(s.get(), v)) {
                    return false;
                }
            }
        }
        return true;
    }

    // ---- loading

    private static synchronized List<Preset> load() {
        Map<String, Preset> found = new LinkedHashMap<>();
        for (String name : listNames()) {
            Preset p = read(name);
            if (p != null) {
                found.put(name, p);
            }
        }
        List<Preset> list = new ArrayList<>(found.values());
        list.sort(Comparator.comparingInt(Preset::order).thenComparing(Preset::name));
        Tailwind.LOG.info("Tailwind: presets {}", list.stream().map(Preset::name).toList());
        return Collections.unmodifiableList(list);
    }

    /** File names in assets/tailwind/presets (the mod jar, or the build folder in a dev client). */
    private static List<String> listNames() {
        List<String> names = new ArrayList<>();
        Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer(Tailwind.MOD_ID);
        if (mod.isPresent()) {
            for (Path root : mod.get().getRootPaths()) {
                Path dir = root.resolve("assets/tailwind/presets");
                if (!Files.isDirectory(dir)) {
                    continue;
                }
                try (Stream<Path> files = Files.list(dir)) {
                    files.map(f -> f.getFileName().toString())
                            .filter(n -> n.endsWith(".json"))
                            .map(n -> n.substring(0, n.length() - 5))
                            .filter(n -> !names.contains(n))
                            .forEach(names::add);
                } catch (Exception e) {
                    Tailwind.LOG.warn("Tailwind: could not list presets in {}: {}", dir, e.toString());
                }
            }
        }
        for (String k : KNOWN) {
            if (!names.contains(k)) {
                names.add(k);
            }
        }
        return names;
    }

    private static Preset read(String name) {
        String res = "/assets/tailwind/presets/" + name + ".json";
        try (InputStream in = Presets.class.getResourceAsStream(res)) {
            if (in == null) {
                return null;
            }
            try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
                int order = KNOWN.contains(name) ? KNOWN.indexOf(name) : 100;
                Map<String, JsonElement> values = new LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> e : json.entrySet()) {
                    String key = e.getKey();
                    if (key.startsWith("_")) {
                        if (key.equals("_order") && e.getValue().isJsonPrimitive()) {
                            order = e.getValue().getAsInt();
                        }
                        continue;
                    }
                    Setting s = ConfigModel.find(key);
                    if (s == null) {
                        warnOnce("preset " + name + ": unknown setting " + key + " (ignored)");
                        continue;
                    }
                    if (s.coerce(toJava(e.getValue())) == null) {
                        warnOnce("preset " + name + ": value " + e.getValue() + " does not fit " + key + " (ignored)");
                        continue;
                    }
                    values.put(key, e.getValue());
                }
                return new Preset(name, order, Collections.unmodifiableMap(values));
            }
        } catch (Exception e) {
            Tailwind.LOG.warn("Tailwind: preset {} could not be read: {}", name, e.toString());
            return null;
        }
    }

    private static void warnOnce(String msg) {
        if (WARNED.add(msg)) {
            Tailwind.LOG.info("Tailwind: {}", msg);
        }
    }

    static Object toJava(JsonElement e) {
        if (e == null || !e.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isBoolean()) {
            return p.getAsBoolean();
        }
        if (p.isNumber()) {
            return p.getAsDouble();
        }
        return p.getAsString().toLowerCase(Locale.ROOT);
    }

    /** Forgets the loaded files (tests). */
    static void reload() {
        loaded = null;
    }
}
