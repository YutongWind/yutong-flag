package com.yutong.flag.logic;

/** Pure limits shared by preview, confirm and command help. */
public final class FlagBatchRules {
    public static final int DEFAULT_RADIUS = 64;
    public static final int MIN_RADIUS = 1;
    public static final int MAX_RADIUS = 256;
    public static final int MAX_LINE_LENGTH = 64;
    public static final int MAX_UNDO_ITEMS = 256;

    private FlagBatchRules() { }

    public static boolean validRadius(int value) { return value >= MIN_RADIUS && value <= MAX_RADIUS; }
    public static boolean validLineLength(int value) { return value >= 1 && value <= MAX_LINE_LENGTH; }

    /** Movement inputs must still form a legal plan under the current server limits. */
    public static boolean validMotionInputs(FlagConsoleInputs inputs, boolean up, double maxDistance,
                                           double minTime, double maxTime) {
        return inputs != null && FlagMotion.planMove(up, 0.0D, inputs.distance(), inputs.duration(),
                maxDistance, minTime, maxTime).isPresent();
    }

    public static int radiusSquared(int radius) { return Math.multiplyExact(radius, radius); }
}
