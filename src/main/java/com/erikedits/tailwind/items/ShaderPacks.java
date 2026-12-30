package com.erikedits.tailwind.items;

import com.erikedits.tailwind.compat.Compat;
import net.irisshaders.iris.api.v0.IrisApi;

/** Whether an Iris shader pack draws the world (then item render types are left exactly as they are). */
final class ShaderPacks {
    private ShaderPacks() {
    }

    static boolean inUse() {
        return Compat.IRIS && Inner.inUse();
    }

    private static final class Inner {
        static boolean inUse() {
            try {
                return IrisApi.getInstance().isShaderPackInUse();
            } catch (Throwable t) {
                return true;
            }
        }
    }
}
