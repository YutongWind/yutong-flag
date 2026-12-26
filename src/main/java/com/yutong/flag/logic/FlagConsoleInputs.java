package com.yutong.flag.logic;

/**
 * Last successful manual motion command, shared by every console looking at one core.
 * These are inputs to the next manual move, not the live flag position or a redstone rule.
 */
public record FlagConsoleInputs(double distance, double duration, boolean up) {
    public static final double DEFAULT_DISTANCE = 5.0D;
    public static final double DEFAULT_DURATION = 10.0D;
    public static final FlagConsoleInputs DEFAULT = new FlagConsoleInputs(DEFAULT_DISTANCE, DEFAULT_DURATION, true);

    public FlagConsoleInputs {
        distance = Double.isFinite(distance) ? distance : DEFAULT_DISTANCE;
        duration = Double.isFinite(duration) ? duration : DEFAULT_DURATION;
    }
}
