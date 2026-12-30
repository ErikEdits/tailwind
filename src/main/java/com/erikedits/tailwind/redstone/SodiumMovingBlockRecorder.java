package com.erikedits.tailwind.redstone;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * Sodium writes block quads as raw vertex memory ({@link VertexBufferWriter#push}) instead of the VertexConsumer calls.
 * This recorder takes that memory (so Sodium neither falls back to its slow path nor warns about it) and stores the
 * same values the plain recorder stores. Only made when Sodium is installed.
 */
final class SodiumMovingBlockRecorder extends MovingBlockRecorder implements VertexBufferWriter {
    @Override
    public void push(MemoryStack stack, long ptr, int count, VertexFormat format) {
        int stride = format.getVertexSize();
        int posOff = format.contains(VertexFormatElement.POSITION) ? format.getOffset(VertexFormatElement.POSITION) : -1;
        int colorOff = format.contains(VertexFormatElement.COLOR) ? format.getOffset(VertexFormatElement.COLOR) : -1;
        int uvOff = format.contains(VertexFormatElement.UV0) ? format.getOffset(VertexFormatElement.UV0) : -1;
        int overlayOff = format.contains(VertexFormatElement.UV1) ? format.getOffset(VertexFormatElement.UV1) : -1;
        int lightOff = format.contains(VertexFormatElement.UV2) ? format.getOffset(VertexFormatElement.UV2) : -1;
        int normalOff = format.contains(VertexFormatElement.NORMAL) ? format.getOffset(VertexFormatElement.NORMAL) : -1;
        if (posOff < 0) {
            broken = true;
            return;
        }
        for (int v = 0; v < count; v++) {
            long p = ptr + (long) v * stride;
            newVertex(MemoryUtil.memGetFloat(p + posOff), MemoryUtil.memGetFloat(p + posOff + 4),
                    MemoryUtil.memGetFloat(p + posOff + 8));
            int i = vertices - 1;
            if (colorOff >= 0) {
                int abgr = MemoryUtil.memGetInt(p + colorOff);
                // memory order R, G, B, A -> ARGB as the VertexConsumer calls take it
                color[i] = (abgr & 0xFF00FF00) | (abgr & 0xFF) << 16 | (abgr >>> 16 & 0xFF);
            }
            if (uvOff >= 0) {
                uv[i * 2] = MemoryUtil.memGetFloat(p + uvOff);
                uv[i * 2 + 1] = MemoryUtil.memGetFloat(p + uvOff + 4);
            }
            if (overlayOff >= 0) {
                overlay[i] = MemoryUtil.memGetInt(p + overlayOff);
            }
            if (lightOff >= 0) {
                light[i] = MemoryUtil.memGetInt(p + lightOff);
            }
            if (normalOff >= 0) {
                normal[i * 3] = unpackNormal(MemoryUtil.memGetByte(p + normalOff));
                normal[i * 3 + 1] = unpackNormal(MemoryUtil.memGetByte(p + normalOff + 1));
                normal[i * 3 + 2] = unpackNormal(MemoryUtil.memGetByte(p + normalOff + 2));
            }
        }
    }

    /**
     * A float that the vanilla buffer packs back into exactly this byte ((int) (f * 127), rounding toward zero):
     * the middle of the byte's interval instead of its edge, so float rounding cannot fall into the next byte.
     */
    private static float unpackNormal(byte b) {
        if (b == 0) {
            return 0f;
        }
        return (b + (b > 0 ? 0.5f : -0.5f)) / 127f;
    }
}
