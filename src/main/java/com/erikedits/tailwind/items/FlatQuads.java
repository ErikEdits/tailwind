package com.erikedits.tailwind.items;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cheap far version of flat ("generated", sprite style) item models.
 *
 * Vanilla turns every item sprite into a 1/16 block thick plate: one front and one back quad plus one small
 * quad for every pixel edge (often 60 to 250 of them for drops like bones, string, arrows, rotten flesh).
 * From some distance on those edge quads are smaller than a pixel; the far version keeps only the front and
 * back quads (NORTH/SOUTH), which is 2 instead of up to ~250 quads per copy.
 *
 * Only models whose every vertex lies inside a 1/16 thick slab are touched; block items, 3D resource pack
 * models and anything else come back unchanged. Results are cached per model quad list (identity).
 * Render thread only.
 */
public final class FlatQuads {
    private static final float MAX_THICKNESS = 1.0F / 16.0F + 0.001F;
    private static final int MAX_CACHED = 8192;

    private static final Reference2ObjectOpenHashMap<List<BakedQuad>, List<BakedQuad>> CACHE = new Reference2ObjectOpenHashMap<>();

    private FlatQuads() {
    }

    /** The far version of a model's quad list, or the list itself when it is not a flat item model. */
    public static List<BakedQuad> far(List<BakedQuad> quads) {
        List<BakedQuad> r = CACHE.get(quads);
        if (r == null) {
            if (CACHE.size() >= MAX_CACHED) {
                CACHE.clear();
            }
            r = compute(quads);
            CACHE.put(quads, r);
        }
        return r;
    }

    public static void clear() {
        CACHE.clear();
    }

    static List<BakedQuad> compute(List<BakedQuad> quads) {
        int n = quads.size();
        if (n <= 2) {
            return quads;
        }
        float minZ = Float.POSITIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        int faces = 0;
        for (int i = 0; i < n; i++) {
            BakedQuad q = quads.get(i);
            for (int v = 0; v < 4; v++) {
                float z = q.position(v).z();
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);
            }
            if (q.direction() == Direction.NORTH || q.direction() == Direction.SOUTH) {
                faces++;
            }
        }
        if (faces == 0 || faces == n || maxZ - minZ > MAX_THICKNESS) {
            return quads;
        }
        List<BakedQuad> out = new ArrayList<>(faces);
        for (int i = 0; i < n; i++) {
            BakedQuad q = quads.get(i);
            if (q.direction() == Direction.NORTH || q.direction() == Direction.SOUTH) {
                out.add(q);
            }
        }
        return Collections.unmodifiableList(out);
    }
}
