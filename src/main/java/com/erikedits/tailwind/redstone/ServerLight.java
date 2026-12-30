package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.mixin.redstone.DataLayerAccessor;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.DataLayer;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * Light update packets from the server (ClientPacketListener.readSectionList).
 *
 * Vanilla rebuilds all 27 sections around every light section the server sends. On a redstone farm the server sends
 * light for every lamp/torch that switches, usually the same values the client's own light engine has already
 * computed from the block change (and the client engine has already rebuilt exactly the sections next to the
 * changed blocks). So: compare the new data with what the client has;
 *  - same  -&gt; nothing to rebuild
 *  - changed -&gt; rebuild only the sections that touch the changed blocks (plus one block around, which is what smooth
 *    lighting reads), exactly like the client's own light engine does
 *  - no client data to compare -&gt; vanilla behaviour.
 */
public final class ServerLight {
    public static final Stats.Counter UNCHANGED = Stats.counter("redstone.light_unchanged");
    public static final Stats.Counter TRIMMED = Stats.counter("redstone.light_trimmed");

    static boolean active;

    /** Result of the last compare: -1 = unknown (vanilla), 0 = same data, else 1 + packed box. */
    private static int lastResult = -1;
    private static long lastSection;

    private static final byte[][] FILLED = new byte[16][];

    private ServerLight() {
    }

    public static boolean active() {
        return active;
    }

    /**
     * Before the new light data of section (x, y, z) is queued: compare it with what the client has now.
     * @param current the client's current data (queued or visible), may be null
     */
    public static void compare(long sectionPos, @Nullable DataLayer incoming, @Nullable DataLayer current) {
        lastSection = sectionPos;
        lastResult = incoming == null || current == null ? -1 : diff(incoming, current);
    }

    /**
     * Instead of level.setSectionDirtyWithNeighbors(x, y, z) for a section whose data was compared just before.
     * True = handled (nothing or fewer sections marked); false = do what vanilla does.
     */
    public static boolean markDirty(ClientLevel level, int x, int y, int z, long sectionPos) {
        int r = lastResult;
        lastResult = -1;
        if (r < 0 || sectionPos != lastSection) {
            return false;
        }
        if (r == 0) {
            UNCHANGED.inc();
            return true;
        }
        int box = r - 1;
        int minX = box & 15, maxX = (box >> 4) & 15;
        int minY = (box >> 8) & 15, maxY = (box >> 12) & 15;
        int minZ = (box >> 16) & 15, maxZ = (box >> 20) & 15;
        int x0 = minX == 0 ? x - 1 : x, x1 = maxX == 15 ? x + 1 : x;
        int y0 = minY == 0 ? y - 1 : y, y1 = maxY == 15 ? y + 1 : y;
        int z0 = minZ == 0 ? z - 1 : z, z1 = maxZ == 15 ? z + 1 : z;
        if (x1 - x0 == 2 && y1 - y0 == 2 && z1 - z0 == 2) {
            return false; // the same 27 sections as vanilla
        }
        TRIMMED.inc();
        level.setSectionRangeDirty(x0, y0, z0, x1, y1, z1);
        return true;
    }

    /** 0 = same light, else 1 + box of the changed blocks (4 bits each: minX maxX minY maxY minZ maxZ). */
    static int diff(DataLayer incoming, DataLayer current) {
        byte[] a = data(incoming);
        byte[] b = data(current);
        if (a == b) {
            return 0;
        }
        int i = Arrays.mismatch(a, b);
        if (i < 0) {
            return 0;
        }
        int minX = 15, maxX = 0, minY = 15, maxY = 0, minZ = 15, maxZ = 0;
        for (; i < 2048; i++) {
            int d = (a[i] ^ b[i]) & 0xFF;
            if (d == 0) {
                continue;
            }
            int y = i >> 7;
            int z = (i >> 3) & 15;
            int x = (i & 7) << 1;
            int xl = (d & 0x0F) != 0 ? x : x + 1;
            int xh = (d & 0xF0) != 0 ? x + 1 : x;
            if (xl < minX) minX = xl;
            if (xh > maxX) maxX = xh;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
            if (z < minZ) minZ = z;
            if (z > maxZ) maxZ = z;
        }
        return 1 + (minX | maxX << 4 | minY << 8 | maxY << 12 | minZ << 16 | maxZ << 20);
    }

    /** The nibble bytes of a layer without changing the layer (a layer without array is filled with one value). */
    private static byte[] data(DataLayer layer) {
        DataLayerAccessor acc = (DataLayerAccessor) layer;
        byte[] d = acc.tailwind$data();
        if (d != null) {
            return d;
        }
        int v = acc.tailwind$defaultValue() & 15;
        byte[] f = FILLED[v];
        if (f == null) {
            f = new byte[2048];
            Arrays.fill(f, (byte) (v | v << 4));
            FILLED[v] = f;
        }
        return f;
    }
}
