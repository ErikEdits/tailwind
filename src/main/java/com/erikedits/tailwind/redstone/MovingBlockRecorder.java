package com.erikedits.tailwind.redstone;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.LinkedHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.ARGB;

/**
 * Records what the game's own block renderer (vanilla, Fabric's Indigo or Sodium) writes for one moving block that
 * was drawn with an identity pose, so it can be written again later with another pose (see {@link MovingBlockCache}).
 *
 * Stored per vertex exactly the values the renderer handed over: position, colour, texture, overlay, light, normal.
 */
public class MovingBlockRecorder implements VertexConsumer {
    // segments: the render type and the end vertex of every run of vertices that went into one buffer
    RenderType[] segType = new RenderType[4];
    int[] segEnd = new int[4];
    int segments;

    float[] pos = new float[3 * 64];
    int[] color = new int[64];
    float[] uv = new float[2 * 64];
    int[] overlay = new int[64];
    int[] light = new int[64];
    float[] normal = new float[3 * 64];
    int vertices;
    /** Something was written that cannot be replayed (unknown call): do not cache this block. */
    boolean broken;

    /** The buffer source the renderer gets: every getBuffer starts (or continues) a segment of this recorder. */
    final MultiBufferSource.BufferSource source = new Source(this);

    void reset() {
        segments = 0;
        vertices = 0;
        broken = false;
    }

    VertexConsumer begin(RenderType type) {
        if (segments > 0 && segType[segments - 1] == type && segEnd[segments - 1] == vertices) {
            return this; // same buffer again, no vertex in between
        }
        if (segments == segType.length) {
            segType = Arrays.copyOf(segType, segments * 2);
            segEnd = Arrays.copyOf(segEnd, segments * 2);
        }
        segType[segments] = type;
        segEnd[segments] = vertices;
        segments++;
        return this;
    }

    private void grow() {
        int cap = color.length * 2;
        pos = Arrays.copyOf(pos, cap * 3);
        color = Arrays.copyOf(color, cap);
        uv = Arrays.copyOf(uv, cap * 2);
        overlay = Arrays.copyOf(overlay, cap);
        light = Arrays.copyOf(light, cap);
        normal = Arrays.copyOf(normal, cap * 3);
    }

    /** Starts a vertex with all values at the defaults a fresh buffer would have. */
    final void newVertex(float x, float y, float z) {
        if (segments == 0) {
            broken = true; // a vertex without a buffer: cannot happen through getBuffer
            begin(null);
        }
        if (vertices == color.length) {
            grow();
        }
        int i = vertices++;
        pos[i * 3] = x;
        pos[i * 3 + 1] = y;
        pos[i * 3 + 2] = z;
        color[i] = -1;
        uv[i * 2] = 0;
        uv[i * 2 + 1] = 0;
        overlay[i] = 0;
        light[i] = 0;
        normal[i * 3] = 0;
        normal[i * 3 + 1] = 0;
        normal[i * 3 + 2] = 0;
        segEnd[segments - 1] = vertices;
    }

    private int last() {
        if (vertices == 0) {
            broken = true;
            return -1;
        }
        return vertices - 1;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        newVertex(x, y, z);
        return this;
    }

    @Override
    public void addVertex(float x, float y, float z, int argb, float u, float v, int overlayCoords, int lightCoords,
                          float nx, float ny, float nz) {
        newVertex(x, y, z);
        int i = vertices - 1;
        color[i] = argb;
        uv[i * 2] = u;
        uv[i * 2 + 1] = v;
        overlay[i] = overlayCoords;
        light[i] = lightCoords;
        normal[i * 3] = nx;
        normal[i * 3 + 1] = ny;
        normal[i * 3 + 2] = nz;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        int i = last();
        if (i >= 0) {
            color[i] = ARGB.color(a, r, g, b);
        }
        return this;
    }

    @Override
    public VertexConsumer setColor(int argb) {
        int i = last();
        if (i >= 0) {
            color[i] = argb;
        }
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        int i = last();
        if (i >= 0) {
            uv[i * 2] = u;
            uv[i * 2 + 1] = v;
        }
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        int i = last();
        if (i >= 0) {
            overlay[i] = (u & 0xFFFF) | (v & 0xFFFF) << 16;
        }
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        int i = last();
        if (i >= 0) {
            light[i] = (u & 0xFFFF) | (v & 0xFFFF) << 16;
        }
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        int i = last();
        if (i >= 0) {
            normal[i * 3] = x;
            normal[i * 3 + 1] = y;
            normal[i * 3 + 2] = z;
        }
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
        broken = true; // lines are no block model
        return this;
    }

    /** The buffer source handed to the renderer while recording. */
    private static final class Source extends MultiBufferSource.BufferSource {
        private final MovingBlockRecorder recorder;

        Source(MovingBlockRecorder recorder) {
            super(null, new LinkedHashMap<>());
            this.recorder = recorder;
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return recorder.begin(type);
        }

        @Override
        public void endLastBatch() {
        }

        @Override
        public void endBatch() {
        }

        @Override
        public void endBatch(RenderType type) {
        }
    }
}
