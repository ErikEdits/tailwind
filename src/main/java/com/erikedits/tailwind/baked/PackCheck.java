package com.erikedits.tailwind.baked;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.compat.Compat;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.HashSet;
import java.util.Set;

/**
 * Finds resource packs that customise chests, shulker boxes or beds for Entity Texture Features (random or
 * emissive textures, .properties) or Entity Model Features (custom .jem models). The baked model would show the
 * plain texture / vanilla shape there, so such a type stays with its block entity renderer (setting
 * baked.respectCustomPacks). Without ETF / EMF those files do nothing and are ignored.
 */
final class PackCheck {
    private PackCheck() {
    }

    static boolean[] check(ResourceManager rm) {
        boolean[] out = new boolean[BakedKind.VALUES.length];
        if (!Compat.ETF && !Compat.EMF) {
            return out;
        }
        Set<String> vanillaNames = new HashSet<>();
        for (Material m : BakedSprites.materials()) {
            String p = m.texture().getPath();
            vanillaNames.add(p.substring(p.lastIndexOf('/') + 1));
        }
        vanillaNames.add("spark"); // shulker bullet, lives in the shulker folder
        String[] dirs = {"chest", "shulker", "bed", "signs"};
        BakedKind[] kinds = {BakedKind.CHEST, BakedKind.SHULKER_BOX, BakedKind.BED, BakedKind.SIGN};
        for (int i = 0; i < dirs.length; i++) {
            String why = null;
            if (Compat.ETF) {
                why = etf(rm, dirs[i], vanillaNames);
            }
            if (why == null && Compat.EMF) {
                why = emf(rm, kinds[i]);
            }
            if (why != null) {
                out[kinds[i].ordinal()] = true;
                Tailwind.LOG.info("Tailwind: {} are not baked because a resource pack customises them for ETF/EMF ({})",
                        kinds[i].name().toLowerCase(), why);
            }
        }
        return out;
    }

    private static String etf(ResourceManager rm, String dir, Set<String> vanillaNames) {
        for (Identifier id : rm.listResources("textures/entity/" + dir, p -> true).keySet()) {
            String path = id.getPath();
            String name = path.substring(path.lastIndexOf('/') + 1);
            if (name.endsWith(".properties")) {
                return id.toString();
            }
            if (name.endsWith(".png") && !vanillaNames.contains(name.substring(0, name.length() - 4))) {
                return id.toString(); // numbered random variant (normal2.png) or emissive layer (normal_e.png)
            }
        }
        for (String base : new String[]{"optifine/random/entity/", "optifine/mob/", "etf/random/entity/"}) {
            var found = rm.listResources(base + dir, p -> true);
            if (!found.isEmpty()) {
                return found.keySet().iterator().next().toString();
            }
        }
        return null;
    }

    private static String emf(ResourceManager rm, BakedKind kind) {
        for (String base : new String[]{"optifine/cem", "emf/cem"}) {
            for (Identifier id : rm.listResources(base, p -> p.getPath().endsWith(".jem")).keySet()) {
                String path = id.getPath();
                String name = path.substring(path.lastIndexOf('/') + 1, path.length() - 4).replaceAll("\\d+$", "");
                if (matches(kind, name)) {
                    return id.toString();
                }
            }
        }
        return null;
    }

    private static boolean matches(BakedKind kind, String name) {
        return switch (kind) {
            case CHEST -> name.equals("chest") || name.equals("chest_large") || name.equals("trapped_chest")
                    || name.equals("trapped_chest_large") || name.equals("ender_chest") || name.startsWith("christmas_chest")
                    || (name.startsWith("copper") && name.contains("chest"));
            case SHULKER_BOX -> name.equals("shulker_box");
            case BED -> name.equals("bed") || name.startsWith("bed_");
            case SIGN -> name.contains("sign");
        };
    }
}
