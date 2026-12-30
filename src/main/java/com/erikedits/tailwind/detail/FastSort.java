package com.erikedits.tailwind.detail;

import com.erikedits.tailwind.stats.Stats;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.ByteBuffer;
import java.util.Arrays;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/**
 * Faster sorting of see-through quads before they are drawn.
 *
 * Every generated item model (all dropped items, items in hands and frames) uses a translucent render type
 * that sorts all its quads back to front every frame. Vanilla does that with a comparator merge sort
 * (IntArrays.mergeSort with a lambda calling Floats.compare). Here the distances are turned into integer keys
 * with the exact ordering of Float.compare (NaN, -0.0 included) and sorted with a stable LSD radix sort, so the
 * resulting order is exactly the vanilla one, ties included. Only the two vanilla sortings (perspective and
 * orthographic) on the render thread are handled; anything else goes to vanilla. Sodium has its own fast sort,
 * so this is off with Sodium.
 */
public final class FastSort {
    static final Stats.Counter QUADS = Stats.counter("detail.sort_quads");

    /** Test only: compare every fast sort with the vanilla sort of the same buffer. */
    public static volatile boolean verify;
    public static long verifiedBatches;
    public static long verifyMismatches;

    private static final Vector3f ORIGIN = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Vector3f SCRATCH = new Vector3f();
    private static final int SMALL = 48;

    // scratch, render thread only
    private static int[] keys = new int[1024];
    private static int[] perm = new int[1024];
    private static int[] keys2 = new int[1024];
    private static int[] perm2 = new int[1024];
    private static final int[] HIST = new int[4 * 256];

    private FastSort() {
    }

    /** Added to MeshData by a mixin. */
    public interface SortableMesh {
        /** Sets the private MeshData.indexBuffer, like sortQuads does. */
        void tailwind$setIndexBuffer(ByteBufferBuilder.Result result);

        /** The order vanilla's own sort gives for this mesh (verify mode only). */
        int[] tailwind$vanillaOrder(VertexSorting sorting);
    }

    /**
     * Sorts the quads of the mesh like MeshData.sortQuads does and stores the index buffer.
     * Returns false when nothing was done (the caller then runs vanilla).
     */
    public static boolean sortQuads(MeshData mesh, ByteBufferBuilder target, VertexSorting sorting) {
        boolean ortho;
        if (sorting == VertexSorting.DISTANCE_TO_ORIGIN) {
            ortho = false;
        } else if (sorting == VertexSorting.ORTHOGRAPHIC_Z) {
            ortho = true;
        } else {
            return false;
        }
        MeshData.DrawState ds = mesh.drawState();
        if (ds.mode() != VertexFormat.Mode.QUADS || !RenderSystem.isOnRenderThread()) {
            return false;
        }
        VertexFormat format = ds.format();
        int stride = format.getVertexSize();
        if (format.getOffset(VertexFormatElement.POSITION) != 0 || (stride & 3) != 0) {
            return false; // vanilla reads these with float indexing; leave odd layouts to it
        }
        int n = ds.vertexCount() / 4;
        if (n <= 0) {
            return false;
        }
        ByteBuffer vb = mesh.vertexBuffer();
        if (vb.remaining() < (long) n * 4L * stride) {
            return false;
        }
        ensure(n);
        int[] k = keys;
        long p = MemoryUtil.memAddress(vb);
        long quadStride = 4L * stride;
        long v2 = 2L * stride;
        for (int i = 0; i < n; i++) {
            // same arithmetic as MeshData.unpackQuadCentroids + VertexSorting.byDistance
            float cx = (MemoryUtil.memGetFloat(p) + MemoryUtil.memGetFloat(p + v2)) / 2.0F;
            float cy = (MemoryUtil.memGetFloat(p + 4L) + MemoryUtil.memGetFloat(p + v2 + 4L)) / 2.0F;
            float cz = (MemoryUtil.memGetFloat(p + 8L) + MemoryUtil.memGetFloat(p + v2 + 8L)) / 2.0F;
            float d = ortho ? -cz : ORIGIN.distanceSquared(SCRATCH.set(cx, cy, cz));
            k[i] = key(d);
            p += quadStride;
        }
        int[] order = sortKeys(n, k, perm, keys2, perm2, HIST);

        if (verify) {
            int[] want = ((SortableMesh) (Object) mesh).tailwind$vanillaOrder(sorting);
            verifiedBatches++;
            if (want.length != n || !Arrays.equals(want, 0, n, order, 0, n)) {
                verifyMismatches++;
            }
        }

        VertexFormat.IndexType it = ds.indexType();
        long ptr = target.reserve(n * 6 * it.bytes);
        if (it == VertexFormat.IndexType.SHORT) {
            for (int i = 0; i < n; i++) {
                int q = order[i] * 4;
                MemoryUtil.memPutShort(ptr, (short) q);
                MemoryUtil.memPutShort(ptr + 2L, (short) (q + 1));
                MemoryUtil.memPutShort(ptr + 4L, (short) (q + 2));
                MemoryUtil.memPutShort(ptr + 6L, (short) (q + 2));
                MemoryUtil.memPutShort(ptr + 8L, (short) (q + 3));
                MemoryUtil.memPutShort(ptr + 10L, (short) q);
                ptr += 12L;
            }
        } else {
            for (int i = 0; i < n; i++) {
                int q = order[i] * 4;
                MemoryUtil.memPutInt(ptr, q);
                MemoryUtil.memPutInt(ptr + 4L, q + 1);
                MemoryUtil.memPutInt(ptr + 8L, q + 2);
                MemoryUtil.memPutInt(ptr + 12L, q + 2);
                MemoryUtil.memPutInt(ptr + 16L, q + 3);
                MemoryUtil.memPutInt(ptr + 20L, q);
                ptr += 24L;
            }
        }
        ((SortableMesh) (Object) mesh).tailwind$setIndexBuffer(target.build());
        QUADS.add(n);
        return true;
    }

    /**
     * Unsigned-ascending key for a distance: ascending unsigned order of the keys is the descending order of
     * Float.compare on the distances (all NaN equal and first, then +Inf ... +0.0, -0.0 ... -Inf).
     */
    public static int key(float d) {
        int b = Float.floatToIntBits(d); // canonical NaN, like Float.compare
        b ^= (b >> 31) & 0x7FFFFFFF;     // signed order == Float.compare order
        return b ^ 0x7FFFFFFF;           // unsigned ascending == signed descending
    }

    /**
     * Test entry: the order vanilla would give for these distances (stable, farthest first), using the same
     * code path as the hook. Returns a new array of length n.
     */
    public static int[] sortDistances(float[] d, int n) {
        // own arrays: the render thread uses the shared scratch at the same time
        int[] k = new int[n];
        for (int i = 0; i < n; i++) {
            k[i] = key(d[i]);
        }
        return Arrays.copyOf(sortKeys(n, k, new int[n], new int[n], new int[n], new int[4 * 256]), n);
    }

    private static void ensure(int n) {
        if (keys.length < n) {
            int c = Math.max(n, keys.length * 2);
            keys = new int[c];
            perm = new int[c];
            keys2 = new int[c];
            perm2 = new int[c];
        }
    }

    /** Stable sort of keys[0..n) (unsigned ascending); returns the permutation array (first n entries valid). */
    private static int[] sortKeys(int n, int[] k, int[] pm, int[] k2, int[] p2, int[] h) {
        for (int i = 0; i < n; i++) {
            pm[i] = i;
        }
        if (n < SMALL) {
            // stable insertion sort
            for (int i = 1; i < n; i++) {
                int key = k[i];
                int idx = pm[i];
                int j = i - 1;
                while (j >= 0 && Integer.compareUnsigned(k[j], key) > 0) {
                    k[j + 1] = k[j];
                    pm[j + 1] = pm[j];
                    j--;
                }
                k[j + 1] = key;
                pm[j + 1] = idx;
            }
            return pm;
        }
        Arrays.fill(h, 0);
        for (int i = 0; i < n; i++) {
            int v = k[i];
            h[v & 0xFF]++;
            h[256 + ((v >>> 8) & 0xFF)]++;
            h[512 + ((v >>> 16) & 0xFF)]++;
            h[768 + (v >>> 24)]++;
        }
        int[] srcK = k;
        int[] srcP = pm;
        int[] dstK = k2;
        int[] dstP = p2;
        for (int pass = 0; pass < 4; pass++) {
            int off = pass << 8;
            int shift = pass << 3;
            // skip a pass where every key has the same byte
            int first = (srcK[0] >>> shift) & 0xFF;
            if (h[off + first] == n) {
                continue;
            }
            int sum = 0;
            for (int b = 0; b < 256; b++) {
                int c = h[off + b];
                h[off + b] = sum;
                sum += c;
            }
            for (int i = 0; i < n; i++) {
                int v = srcK[i];
                int pos = h[off + ((v >>> shift) & 0xFF)]++;
                dstK[pos] = v;
                dstP[pos] = srcP[i];
            }
            int[] t = srcK;
            srcK = dstK;
            dstK = t;
            t = srcP;
            srcP = dstP;
            dstP = t;
        }
        return srcP;
    }
}
