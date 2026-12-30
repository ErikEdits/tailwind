package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.Tailwind;
import net.minecraft.locale.Language;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tailwind's own lang files read straight from the jar, for clients without Fabric API (there the mod's assets
 * are not part of the resource manager). Keys a resource pack already provided are left alone.
 */
public final class BundledLang {
    private BundledLang() {
    }

    /** @param languages the language chain vanilla loads, e.g. [en_us, de_de] (later ones win) */
    public static void fill(List<String> languages, Map<String, String> target) {
        Map<String, String> ours = new LinkedHashMap<>();
        for (String code : languages) {
            String res = "/assets/tailwind/lang/" + code.toLowerCase(Locale.ROOT) + ".json";
            try (InputStream in = BundledLang.class.getResourceAsStream(res)) {
                if (in != null) {
                    Language.loadFromJson(in, ours::put);
                }
            } catch (Exception e) {
                Tailwind.LOG.warn("Tailwind: could not read {}: {}", res, e.toString());
            }
        }
        for (Map.Entry<String, String> e : ours.entrySet()) {
            target.putIfAbsent(e.getKey(), e.getValue());
        }
    }
}
