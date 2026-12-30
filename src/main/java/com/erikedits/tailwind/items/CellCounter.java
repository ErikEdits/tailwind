package com.erikedits.tailwind.items;

/**
 * Counts per long key within one frame: an open-addressing hash table whose entries belong to a generation.
 * {@link #nextFrame()} starts a new generation in O(1) (old entries count as empty), so there is no clearing
 * and no allocation per frame; the table only grows when more keys than ever before show up in one frame.
 *
 * Render thread only.
 */
final class CellCounter {
    private long[] keys;
    private int[] counts;
    private int[] gens;
    private int mask;
    private int gen = 1;
    private int size;

    CellCounter(int capacity) {
        int cap = Integer.highestOneBit(Math.max(16, capacity) - 1) << 1;
        keys = new long[cap];
        counts = new int[cap];
        gens = new int[cap];
        mask = cap - 1;
    }

    void nextFrame() {
        gen++;
        if (gen == Integer.MAX_VALUE) {
            java.util.Arrays.fill(gens, 0);
            gen = 1;
        }
        size = 0;
    }

    /** Adds one to the key's count and returns the new count (1 for the first time in this frame). */
    int increment(long key) {
        if ((size + 1) * 2 > keys.length) {
            grow();
        }
        int i = mix(key) & mask;
        while (true) {
            if (gens[i] != gen) {
                gens[i] = gen;
                keys[i] = key;
                counts[i] = 1;
                size++;
                return 1;
            }
            if (keys[i] == key) {
                return ++counts[i];
            }
            i = (i + 1) & mask;
        }
    }

    private void grow() {
        long[] oldKeys = keys;
        int[] oldCounts = counts;
        int[] oldGens = gens;
        int cap = oldKeys.length * 2;
        keys = new long[cap];
        counts = new int[cap];
        gens = new int[cap];
        mask = cap - 1;
        for (int j = 0; j < oldKeys.length; j++) {
            if (oldGens[j] == gen) {
                int i = mix(oldKeys[j]) & mask;
                while (gens[i] == gen) {
                    i = (i + 1) & mask;
                }
                gens[i] = gen;
                keys[i] = oldKeys[j];
                counts[i] = oldCounts[j];
            }
        }
    }

    private static int mix(long k) {
        k ^= k >>> 33;
        k *= 0xff51afd7ed558ccdL;
        k ^= k >>> 33;
        return (int) k;
    }

    /** Key of the block cell (like BlockPos.asLong) combined with a kind (item type, orb, ...). */
    static long key(double x, double y, double z, int kind) {
        long bx = (long) Math.floor(x);
        long by = (long) Math.floor(y);
        long bz = (long) Math.floor(z);
        long cell = ((bx & 0x3FFFFFFL) << 38) | ((bz & 0x3FFFFFFL) << 12) | (by & 0xFFFL);
        return cell * 0x9E3779B97F4A7C15L + kind;
    }
}
