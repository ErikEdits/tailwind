package com.erikedits.tailwind.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Shared by every tailwind.*.mixins.json. Applies a mixin only when the mods it is written for are there:
 *
 *   com.erikedits.tailwind.mixin.&lt;area&gt;.compat_sodium.SomeMixin   only with Sodium
 *   com.erikedits.tailwind.mixin.&lt;area&gt;.no_sodium.SomeMixin       only without Sodium
 *
 * Works for any mod id ('-' in an id is written '_' in the package; both spellings are tried).
 * Several rules in one package path all have to hold.
 */
public final class TailwindMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String[] parts = mixinClassName.split("\\.");
        for (int i = 0; i < parts.length - 1; i++) {
            String p = parts[i];
            if (p.startsWith("compat_")) {
                if (!loaded(p.substring("compat_".length()))) {
                    return false;
                }
            } else if (p.startsWith("no_")) {
                if (loaded(p.substring("no_".length()))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean loaded(String id) {
        FabricLoader l = FabricLoader.getInstance();
        return l.isModLoaded(id) || l.isModLoaded(id.replace('_', '-'));
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
