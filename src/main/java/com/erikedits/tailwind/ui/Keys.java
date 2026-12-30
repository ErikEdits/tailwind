package com.erikedits.tailwind.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;

/**
 * Tailwind key bindings, added to {@code Options.keyMappings} by the ui Options mixin (no Fabric API needed;
 * with Fabric API both lists simply get appended). They show up in Controls under their own "Tailwind" category
 * and are saved in options.txt like vanilla keys.
 *
 * Defaults: F7 toggles Tailwind (instant A/B check), F8 opens the settings. Vanilla 1.21.11 uses neither key on
 * its own (F3+key debug combos use letters/digits, F1–F6 and F11 are taken), and none of the mods in the
 * author's profile bind them.
 */
public final class Keys {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("tailwind", "main"));
    public static final KeyMapping TOGGLE = new KeyMapping("key.tailwind.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, CATEGORY, 0);
    public static final KeyMapping SETTINGS = new KeyMapping("key.tailwind.settings", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, CATEGORY, 1);

    private static final KeyMapping[] ALL = {TOGGLE, SETTINGS};

    private Keys() {
    }

    /** The given list plus the Tailwind keys (each only once). */
    public static KeyMapping[] appendTo(KeyMapping[] keys) {
        int missing = 0;
        for (KeyMapping k : ALL) {
            if (!contains(keys, k)) {
                missing++;
            }
        }
        if (missing == 0) {
            return keys;
        }
        KeyMapping[] out = Arrays.copyOf(keys, keys.length + missing);
        int i = keys.length;
        for (KeyMapping k : ALL) {
            if (!contains(keys, k)) {
                out[i++] = k;
            }
        }
        return out;
    }

    private static boolean contains(KeyMapping[] keys, KeyMapping k) {
        for (KeyMapping x : keys) {
            if (x == k) {
                return true;
            }
        }
        return false;
    }
}
