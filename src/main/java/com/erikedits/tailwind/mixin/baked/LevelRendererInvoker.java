package com.erikedits.tailwind.mixin.baked;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Rebuild one section, optionally as "caused by the player" (Sodium overwrites this method with its own). */
@Mixin(LevelRenderer.class)
public interface LevelRendererInvoker {
    @Invoker("setSectionDirty")
    void tailwind$setSectionDirty(int x, int y, int z, boolean playerChanged);
}
