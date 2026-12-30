package com.erikedits.tailwind.config;

import com.erikedits.tailwind.Tailwind;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Loads and saves config/tailwind.json and hands out the current settings.
 *
 * Hot path: {@code Config.get().items.someField}. The object is replaced only by {@link #load()} and
 * {@link #resetToDefaults()}; the screen changes fields in place and then calls {@link #save()}.
 * Anything that caches derived values (squared distances, lookup tables) registers a listener with
 * {@link #onChange(Consumer)}; it runs after every load, reset and save.
 */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeSpecialFloatingPointValues().create();
    private static final List<Consumer<TailwindConfig>> LISTENERS = new ArrayList<>();

    private static volatile TailwindConfig current = new TailwindConfig();

    private Config() {
    }

    public static TailwindConfig get() {
        return current;
    }

    /** True when the master switch is on. Every feature checks this together with its own setting. */
    public static boolean enabled() {
        return current.general.enabled;
    }

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("tailwind.json");
    }

    public static synchronized void load() {
        Path file = file();
        TailwindConfig loaded = null;
        // the mod was called FarmFPS before 1.1.0 went public: keep those settings (the old file is left as it is)
        Path old = file.resolveSibling("farm" + "fps.json");
        if (!Files.exists(file) && Files.exists(old)) {
            try {
                Files.copy(old, file);
                Tailwind.LOG.info("Tailwind: took over the settings from config/{}", old.getFileName());
            } catch (IOException e) {
                Tailwind.LOG.warn("Tailwind: could not take over config/{}: {}", old.getFileName(), e.toString());
            }
        }
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
                loaded = GSON.fromJson(json, TailwindConfig.class);
            } catch (Exception e) {
                Tailwind.LOG.warn("Tailwind: config/tailwind.json could not be read ({}), using the defaults; the broken file is kept as tailwind.json.broken", e.toString());
                try {
                    Files.copy(file, file.resolveSibling("tailwind.json.broken"), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                }
            }
        }
        if (loaded == null) {
            loaded = new TailwindConfig();
        }
        fillMissingSections(loaded);
        clamp(loaded);
        current = loaded;
        save();
    }

    public static synchronized void save() {
        Path file = file();
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling("tailwind.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(current, w);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Tailwind.LOG.warn("Tailwind: could not save config/tailwind.json: {}", e.toString());
        }
        fire();
    }

    /**
     * Runs the change listeners without writing the file: for temporary changes (AFK boost, A/B test) that must
     * take effect at once but never end up on disk.
     */
    public static synchronized void applyWithoutSaving() {
        fire();
    }

    public static synchronized void resetToDefaults() {
        current = new TailwindConfig();
        save();
    }

    /** Called after every load, reset and save (on the thread that changed the settings). */
    public static synchronized void onChange(Consumer<TailwindConfig> listener) {
        LISTENERS.add(listener);
        listener.accept(current);
    }

    private static void fire() {
        for (Consumer<TailwindConfig> l : List.copyOf(LISTENERS)) {
            try {
                l.accept(current);
            } catch (Throwable t) {
                Tailwind.LOG.error("Tailwind: config listener failed", t);
            }
        }
    }

    /** A section missing from the file (older version) comes back with its defaults. */
    private static void fillMissingSections(TailwindConfig cfg) {
        for (Field f : TailwindConfig.class.getFields()) {
            try {
                if (f.get(cfg) == null) {
                    f.set(cfg, f.getType().getDeclaredConstructor().newInstance());
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Keeps numbers inside their @Option range, so a hand-edited file cannot break anything. */
    public static void clamp(TailwindConfig cfg) {
        for (Field sf : TailwindConfig.class.getFields()) {
            try {
                Object section = sf.get(cfg);
                Object defaults = sf.getType().getDeclaredConstructor().newInstance();
                for (Field f : sf.getType().getFields()) {
                    Option o = f.getAnnotation(Option.class);
                    if (o == null || Modifier.isStatic(f.getModifiers()) || o.max() <= o.min()) {
                        if (o != null && f.getType().isEnum() && f.get(section) == null) {
                            f.set(section, f.get(defaults));
                        }
                        continue;
                    }
                    if (f.getType() == int.class) {
                        int v = f.getInt(section);
                        f.setInt(section, (int) Math.max(o.min(), Math.min(o.max(), v)));
                    } else if (f.getType() == double.class) {
                        double v = f.getDouble(section);
                        if (Double.isNaN(v)) {
                            v = f.getDouble(defaults);
                        }
                        f.setDouble(section, Math.max(o.min(), Math.min(o.max(), v)));
                    } else if (f.getType() == float.class) {
                        float v = f.getFloat(section);
                        if (Float.isNaN(v)) {
                            v = f.getFloat(defaults);
                        }
                        f.setFloat(section, (float) Math.max(o.min(), Math.min(o.max(), v)));
                    }
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
