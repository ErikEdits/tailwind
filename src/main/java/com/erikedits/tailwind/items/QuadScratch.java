package com.erikedits.tailwind.items;

import com.erikedits.tailwind.stats.Stats;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;

/**
 * Reused temporaries for {@code VertexConsumer.putBulkData} (see VertexConsumerMixin). Vanilla makes a new
 * float[4] and int[4] for every quad written through the short overload (every item model quad) and five new
 * vectors per quad in the long one. With thousands of dropped items that is many megabytes of garbage per second,
 * and the collections it causes are a large part of the remaining stutter.
 * <p>
 * Only the render thread uses these objects; other threads (vanilla chunk meshing) allocate as before. The values
 * written are the same, only the objects are reused. A nested call (a consumer that writes more quads from inside
 * {@code addVertex}) finds the objects busy and allocates fresh ones, so it cannot overwrite values still in use.
 */
public final class QuadScratch {
    private static final Stats.Counter REUSED = Stats.counter("items.quad_scratch");

    /** Set once per frame by {@link ItemView#refresh()}. */
    static boolean on = true;

    private static final float[] BRIGHTNESS = new float[4];
    private static final int[] LIGHT = new int[4];
    private static boolean arraysBusy;

    private static final Vector3f NORMAL = new Vector3f();
    private static final Vector3f POSITION = new Vector3f();
    private static boolean vectorsBusy;

    private QuadScratch() {
    }

    /** Claims the two arrays; on true, call {@link #releaseArrays()} in a finally block. */
    public static boolean claimArrays() {
        if (!on || arraysBusy || !RenderSystem.isOnRenderThread()) {
            return false;
        }
        arraysBusy = true;
        return true;
    }

    public static void releaseArrays() {
        arraysBusy = false;
    }

    /** All four entries 1.0, as vanilla's {@code new float[]{1, 1, 1, 1}} (filled again in case a consumer wrote to it). */
    public static float[] brightness() {
        float[] b = BRIGHTNESS;
        b[0] = 1.0F;
        b[1] = 1.0F;
        b[2] = 1.0F;
        b[3] = 1.0F;
        return b;
    }

    /** All four entries {@code light}, as vanilla's {@code new int[]{light, light, light, light}}. */
    public static int[] light(int light) {
        int[] l = LIGHT;
        l[0] = light;
        l[1] = light;
        l[2] = light;
        l[3] = light;
        return l;
    }

    /** Claims the normal and position vectors; on true, call {@link #releaseVectors()} in a finally block. */
    public static boolean claimVectors() {
        if (!on || vectorsBusy || !RenderSystem.isOnRenderThread()) {
            return false;
        }
        vectorsBusy = true;
        REUSED.inc();
        return true;
    }

    public static void releaseVectors() {
        vectorsBusy = false;
    }

    public static Vector3f normal() {
        return NORMAL;
    }

    public static Vector3f position() {
        return POSITION;
    }
}
