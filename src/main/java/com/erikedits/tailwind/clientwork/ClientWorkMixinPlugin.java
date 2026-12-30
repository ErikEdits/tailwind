package com.erikedits.tailwind.clientwork;

import com.erikedits.tailwind.mixin.TailwindMixinPlugin;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.io.InputStream;
import java.util.List;
import java.util.Set;

/**
 * Mixin plugin of tailwind.clientwork.mixins.json: the shared compat_/no_ rules of {@link TailwindMixinPlugin},
 * plus the diagnostic probe mixins ({@code mixin.clientwork.probe.*}) are only applied in test builds or when
 * the game is started with {@code -Dtailwind.probe=true}. Normal players get none of the timing hooks. The
 * LambDynamicLights compat mixin is only applied when LambDynamicLights still has the field and method it uses.
 */
public final class ClientWorkMixinPlugin implements IMixinConfigPlugin {
    private static final String PROBE_PACKAGE = ".mixin.clientwork.probe.";

    private final TailwindMixinPlugin shared = new TailwindMixinPlugin();
    private boolean probes;

    @Override
    public void onLoad(String mixinPackage) {
        shared.onLoad(mixinPackage);
        probes = Boolean.getBoolean("tailwind.probe")
                || ClientWorkMixinPlugin.class.getClassLoader().getResource("com/erikedits/tailwind/test/TestDriver.class") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return shared.getRefMapperConfig();
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!probes && mixinClassName.contains(PROBE_PACKAGE)) {
            return false;
        }
        if (!shared.shouldApplyMixin(targetClassName, mixinClassName)) {
            return false;
        }
        if (mixinClassName.endsWith(".LambDynLightsMixin")) {
            return hasMembers(targetClassName, "dynamicLightSources", "Ljava/util/Set;", "removeLightSource",
                    "(Ldev/lambdaurora/lambdynlights/engine/source/EntityDynamicLightSourceBehavior;)V");
        }
        return true;
    }

    /** Reads the target class as it is in its jar (untransformed) and looks for a field and a method. */
    private static boolean hasMembers(String className, String field, String fieldDesc, String method, String methodDesc) {
        try (InputStream in = ClientWorkMixinPlugin.class.getClassLoader().getResourceAsStream(className.replace('.', '/') + ".class")) {
            if (in == null) {
                return false;
            }
            ClassNode node = new ClassNode();
            new ClassReader(in.readAllBytes()).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            boolean hasField = false, hasMethod = false;
            for (FieldNode f : node.fields) {
                hasField |= f.name.equals(field) && f.desc.equals(fieldDesc);
            }
            for (MethodNode m : node.methods) {
                hasMethod |= m.name.equals(method) && m.desc.equals(methodDesc);
            }
            return hasField && hasMethod;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        shared.acceptTargets(myTargets, otherTargets);
    }

    @Override
    public List<String> getMixins() {
        return shared.getMixins();
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        shared.preApply(targetClassName, targetClass, mixinClassName, mixinInfo);
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        shared.postApply(targetClassName, targetClass, mixinClassName, mixinInfo);
    }
}
