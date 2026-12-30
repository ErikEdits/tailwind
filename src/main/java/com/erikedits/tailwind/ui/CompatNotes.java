package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.compat.Compat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which known client mods are installed and how Tailwind works with them, for the status page and F3.
 *
 * Two kinds of notes:
 *  - a general note per mod (ui lang: tailwind.compat.&lt;modid&gt;),
 *  - "steps aside" notes from the feature areas. An area declares one without any code by adding the lang key
 *    tailwind.compat.&lt;modid&gt;.&lt;area&gt; (e.g. tailwind.compat.entityculling.entities = "Occlusion fallback off:
 *    EntityCulling does this") to its own lang-src, or at runtime with {@link #stepAside(String, Component)}.
 *    Mods with at least one such note are listed in F3 under "steps aside for".
 */
public final class CompatNotes {
    /** Areas whose lang files may hold step-aside notes. */
    private static final String[] AREAS = {"entities", "detail", "items", "redstone", "blockentities", "particles", "baked", "clientwork", "ui"};
    private static final Map<String, List<Component>> RUNTIME = new LinkedHashMap<>();
    /** Mods the design says Tailwind steps aside for (their general note explains what is left to them). */
    private static final java.util.Set<String> DESIGN_STEP_ASIDE = java.util.Set.of("entityculling");

    public record Mod(String id, String name, boolean steppedAside) {
    }

    /** Known mods in display order: mod id → display name. */
    private static final String[][] KNOWN = {
            {"sodium", "Sodium"},
            {"iris", "Iris"},
            {"entityculling", "EntityCulling"},
            {"moreculling", "MoreCulling"},
            {"immediatelyfast", "ImmediatelyFast"},
            {"lithium", "Lithium"},
            {"ferritecore", "FerriteCore"},
            {"entity_texture_features", "ETF"},
            {"entity_model_features", "EMF"},
            {"lambdynlights", "LambDynamicLights"},
            {"dynamic_fps", "Dynamic FPS"},
            {"sodium-extra", "Sodium Extra"},
            {"reeses-sodium-options", "Reese's Sodium Options"},
            {"enhancedblockentities", "Enhanced Block Entities"},
            {"betterblockentities", "Better Block Entities"},
            {"particle_core", "Particle Core"},
            {"skinlayers3d", "3D Skin Layers"},
            {"modmenu", "Mod Menu"},
            {"fabric-api", "Fabric API"},
    };

    private CompatNotes() {
    }

    /** A feature area steps aside for a mod (shown on the status page and in F3). */
    public static synchronized void stepAside(String modId, Component note) {
        RUNTIME.computeIfAbsent(modId, k -> new ArrayList<>()).add(note);
    }

    /** Installed known mods, in display order. */
    public static List<Mod> installed() {
        List<Mod> out = new ArrayList<>();
        for (String[] k : KNOWN) {
            if (Compat.loaded(k[0])) {
                out.add(new Mod(k[0], k[1], DESIGN_STEP_ASIDE.contains(k[0]) || !stepAsideNotes(k[0]).isEmpty()));
            }
        }
        return out;
    }

    public static Component generalNote(String modId) {
        String key = "tailwind.compat." + modId;
        return Texts.has(key) ? Component.translatable(key) : Texts.ui("tailwind.compat.works");
    }

    public static synchronized List<Component> stepAsideNotes(String modId) {
        List<Component> out = new ArrayList<>();
        for (String area : AREAS) {
            String key = "tailwind.compat." + modId + "." + area;
            if (Texts.has(key)) {
                out.add(Component.translatable(key));
            }
        }
        out.addAll(RUNTIME.getOrDefault(modId, Collections.emptyList()));
        return out;
    }

    /** "EntityCulling, Particle Core" or "" — the installed mods Tailwind steps aside for. */
    public static String steppedAsideNames() {
        StringBuilder b = new StringBuilder();
        for (Mod m : installed()) {
            if (m.steppedAside) {
                if (!b.isEmpty()) {
                    b.append(", ");
                }
                b.append(m.name);
            }
        }
        return b.toString();
    }

    /** Number of other mods loaded (everything but Minecraft, Java, the loader and Tailwind itself). */
    public static int otherModCount() {
        int n = 0;
        for (var m : FabricLoader.getInstance().getAllMods()) {
            String id = m.getMetadata().getId();
            if (m.getContainingMod().isEmpty() && !id.equals("minecraft") && !id.equals("java") && !id.equals("fabricloader")
                    && !id.equals("tailwind") && !id.equals("mixinextras")) {
                n++;
            }
        }
        return n;
    }
}
