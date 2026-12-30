package com.erikedits.tailwind.mixin.blockentities;

import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Box test without making an AABB (-2 inside, -1 intersecting, otherwise outside). */
@Mixin(Frustum.class)
public interface FrustumAccessor {
    @Invoker("cubeInFrustum")
    int tailwind$cubeInFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
}
