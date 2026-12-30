package com.erikedits.tailwind.items;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.HashSet;
import java.util.Set;

/**
 * Cheaper item bounding boxes.
 *
 * Vanilla computes the bounding box of every dropped item (and shelf item) every frame by transforming every
 * distinct vertex position of its model; a flat sprite item has hundreds of them (one quad per pixel edge).
 * When the 8 corners of the model's box are themselves vertices of the model (true for every flat item and
 * every full-block model), the box of the transformed corners is exactly the box of all transformed vertices
 * (a linear map takes its extremes at the corners of the hull), so 8 points are enough.
 */
public final class BoxCorners {
    private BoxCorners() {
    }

    /** The 8 corners when they are all among the points, else the points themselves. */
    public static Vector3fc[] reduce(Vector3fc[] points) {
        if (points.length <= 8) {
            return points;
        }
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for (Vector3fc p : points) {
            minX = Math.min(minX, p.x());
            minY = Math.min(minY, p.y());
            minZ = Math.min(minZ, p.z());
            maxX = Math.max(maxX, p.x());
            maxY = Math.max(maxY, p.y());
            maxZ = Math.max(maxZ, p.z());
        }
        Vector3fc[] corners = new Vector3fc[8];
        Set<Vector3fc> set = new HashSet<>(points.length * 2);
        for (Vector3fc p : points) {
            set.add(p);
        }
        for (int i = 0; i < 8; i++) {
            Vector3f c = new Vector3f((i & 1) == 0 ? minX : maxX, (i & 2) == 0 ? minY : maxY, (i & 4) == 0 ? minZ : maxZ);
            if (!set.contains(c)) {
                return points;
            }
            corners[i] = c;
        }
        return corners;
    }
}
