package com.erikedits.tailwind.detail;

import com.erikedits.tailwind.compat.IrisCompat;

/**
 * "At most N per frame, the nearest win" without sorting anything during the frame.
 *
 * Every candidate of a frame is recorded with its squared distance. At the end of the frame the N-th smallest
 * distance becomes the cut-off for the next frame (quickselect, no allocation). A candidate is admitted when it
 * is not farther than the cut-off of the previous frame. With a still camera exactly the N nearest are drawn;
 * while moving the set lags one frame behind, which cannot be seen.
 *
 * Render thread only. During Iris' shadow pass nothing is recorded (the same entities come a second time).
 */
final class FrameBudget {
    private float[] dist = new float[512];
    private int count;
    private float cutoffSq = Float.POSITIVE_INFINITY;
    private int limit;

    void setLimit(int limit) {
        this.limit = limit;
        if (limit <= 0) {
            cutoffSq = Float.POSITIVE_INFINITY;
        }
    }

    /** True = this candidate may be drawn in this frame. */
    boolean admit(double distSq) {
        if (limit <= 0) {
            return true;
        }
        float d = (float) distSq;
        if (!IrisCompat.shadowPass()) {
            if (count == dist.length) {
                dist = java.util.Arrays.copyOf(dist, count * 2);
            }
            dist[count++] = d;
        }
        return d <= cutoffSq;
    }

    void endFrame() {
        int n = count;
        count = 0;
        if (limit <= 0 || n <= limit) {
            cutoffSq = Float.POSITIVE_INFINITY;
            return;
        }
        cutoffSq = select(dist, n, limit - 1);
    }

    /** k-th smallest (0-based) of a[0..n), reorders a. */
    static float select(float[] a, int n, int k) {
        int lo = 0;
        int hi = n - 1;
        while (lo < hi) {
            float pivot = a[(lo + hi) >>> 1];
            int i = lo;
            int j = hi;
            while (i <= j) {
                while (a[i] < pivot) {
                    i++;
                }
                while (a[j] > pivot) {
                    j--;
                }
                if (i <= j) {
                    float t = a[i];
                    a[i] = a[j];
                    a[j] = t;
                    i++;
                    j--;
                }
            }
            if (k <= j) {
                hi = j;
            } else if (k >= i) {
                lo = i;
            } else {
                return a[k];
            }
        }
        return a[k];
    }
}
