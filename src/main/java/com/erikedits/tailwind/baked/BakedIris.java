package com.erikedits.tailwind.baked;

import net.irisshaders.iris.api.v0.IrisApi;

/**
 * Iris: while a shader pack is on, baked quads use normal block shading (the pack lights the terrain itself;
 * the entity-light tint would darken the sides twice). Only touched when Iris is installed.
 */
final class BakedIris {
    private BakedIris() {
    }

    static boolean shadersOn() {
        try {
            return IrisApi.getInstance().isShaderPackInUse();
        } catch (Throwable t) {
            return false;
        }
    }
}
