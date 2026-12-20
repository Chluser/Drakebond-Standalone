package ru.drakebond.worldgen;

import java.util.Arrays;

/** Pure grading: all heights are the first free block above the sampled terrain. */
public final class ApproachGrade {
    public static final int MAX_ROWS = 40;
    private static final int MIN_ROWS = 14;
    private static final int MAX_EXPOSED_HEIGHT = 14;

    private ApproachGrade() {}

    static int[] fit(int threshold, int[] center, int[] clearance, boolean[] ground) {
        if (center.length <= MAX_ROWS + 1 || clearance.length != center.length || ground.length != center.length)
            throw new IllegalArgumentException("Need terrain samples through the lower landing");
        // Favor one rise per two blocks. A steeper stair is still better than excavating a slope.
        for (int run : new int[]{2, 1}) {
            for (int end = MIN_ROWS; end <= MAX_ROWS; end++) {
                if (!ground[end] || !ground[end + 1] ||
                        center[end + 1] < center[end] || center[end + 1] > center[end] + 1) continue;
                int[] profile = fitEnd(threshold, center, clearance, end, run);
                if (profile != null) return profile;
            }
        }
        return null;
    }

    private static int[] fitEnd(int threshold, int[] center, int[] clearance, int end, int run) {
        // A low landing has a narrow, open center; edges are never cut back.
        int[] required = new int[end + 1];
        required[end] = center[end];
        for (int i = end - 1; i >= 1; i--)
            required[i] = Math.max(clearance[i], required[i + 1]);
        if (required[1] > threshold) return null;
        int previous = threshold;
        for (int i = 1; i <= end; i++) {
            int target = Math.max(required[i], threshold - (i - 1) / run);
            int next = Math.max(previous - 1, target);
            if (next > previous || next - center[i] > MAX_EXPOSED_HEIGHT) return null;
            required[i] = next;
            previous = next;
        }
        if (required[end] != center[end]) return null;
        return Arrays.copyOfRange(required, 1, required.length);
    }
}
