package com.erikedits.tailwind.compat;

import net.irisshaders.iris.api.v0.IrisApi;

/** Iris calls. Only touch this class when {@link Compat#IRIS} is true. */
public final class IrisCompat {
    private IrisCompat() {
    }

    /** True while Iris draws the shadow map (entities and block entities are drawn a second time then). */
    public static boolean shadowPass() {
        return Compat.IRIS && Inner.shadowPass();
    }

    private static final class Inner {
        static boolean shadowPass() {
            try {
                return IrisApi.getInstance().isRenderingShadowPass();
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
