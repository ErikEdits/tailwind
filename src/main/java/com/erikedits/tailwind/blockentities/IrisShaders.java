package com.erikedits.tailwind.blockentities;

import com.erikedits.tailwind.compat.Compat;
import net.irisshaders.iris.api.v0.IrisApi;

/** Whether an Iris shader pack is on. Only touches Iris classes when Iris is installed. */
final class IrisShaders {
    private IrisShaders() {
    }

    static boolean inUse() {
        return Compat.IRIS && Inner.inUse();
    }

    private static final class Inner {
        static boolean inUse() {
            try {
                return IrisApi.getInstance().isShaderPackInUse();
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
