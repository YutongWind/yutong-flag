package com.yutong.flag.logic;

/**
 * The four fixed positions of the console's flutter-amplitude slider.
 *
 * <p>Only the GUI is quantised. The stored amplitude remains a float so worlds
 * written by r10 (including a value set with {@code /flag wave}) still load;
 * opening the console maps such a value to its nearest notch.</p>
 */
public final class FlagWaveDetents {
    public static final int COUNT = 4;
    public static final int DEFAULT_INDEX = 2;
    private static final float[] VALUES = {0.0F, 0.5F, 1.0F, 2.0F};
    private static final String[] LABEL_KEYS = {
            "gui.yutong_flag.wave_level.still",
            "gui.yutong_flag.wave_level.breeze",
            "gui.yutong_flag.wave_level.standard",
            "gui.yutong_flag.wave_level.strong"
    };

    private FlagWaveDetents() {
    }

    public static float valueAt(int index) {
        return VALUES[clampIndex(index)];
    }

    public static int clampIndex(int index) {
        return Math.max(0, Math.min(COUNT - 1, index));
    }

    /** Nearest notch; equal distances choose the stronger level. Non-finite input falls back to standard. */
    public static int nearestIndex(float amplitude) {
        if (!Float.isFinite(amplitude)) {
            return DEFAULT_INDEX;
        }
        int nearest = 0;
        float bestDistance = Math.abs(amplitude - VALUES[0]);
        for (int i = 1; i < COUNT; i++) {
            float distance = Math.abs(amplitude - VALUES[i]);
            if (distance <= bestDistance) {
                nearest = i;
                bestDistance = distance;
            }
        }
        return nearest;
    }

    /** Position from zero (left/hold) to one (right/strong), snapped to a whole notch. */
    public static int indexAt(double position) {
        if (!Double.isFinite(position)) {
            return DEFAULT_INDEX;
        }
        double clamped = Math.max(0.0D, Math.min(1.0D, position));
        return (int) Math.round(clamped * (COUNT - 1));
    }

    public static double position(int index) {
        return clampIndex(index) / (double) (COUNT - 1);
    }

    public static String labelKey(int index) {
        return LABEL_KEYS[clampIndex(index)];
    }
}
