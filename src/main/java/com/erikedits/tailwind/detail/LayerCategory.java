package com.erikedits.tailwind.detail;

/** Added to every RenderLayer by the detail mixin: the layer's group (see {@link Layers}), computed once. */
public interface LayerCategory {
    byte tailwind$category();
}
