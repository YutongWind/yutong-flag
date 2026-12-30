package com.yutong.flag.logic;

/** Complete authoritative motion state captured for undo of reset or movement. */
public record FlagMotionState(double y, double targetY, double speed, int ticksRemaining, boolean moving, double defaultY) {
    public FlagMotionState {
        if (!Double.isFinite(y) || !Double.isFinite(targetY) || !Double.isFinite(speed)
                || !Double.isFinite(defaultY) || ticksRemaining < 0) {
            throw new IllegalArgumentException("invalid motion state");
        }
    }

    /** Vertical distance above a flag's own default height, never an absolute world coordinate. */
    public static double relativeHeight(double currentY, double defaultY) {
        if (!Double.isFinite(currentY) || !Double.isFinite(defaultY)) {
            return 0.0D;
        }
        double offset = currentY - defaultY;
        return Double.isFinite(offset) ? offset : 0.0D;
    }

    /** A stationary clone parked at the captured height, with its own pole base as defaultY. */
    public static FlagMotionState settledAtOffset(double defaultY, double offset) {
        if (!Double.isFinite(defaultY) || !Double.isFinite(offset)) {
            throw new IllegalArgumentException("invalid height offset");
        }
        double y = defaultY + offset;
        if (!Double.isFinite(y)) {
            throw new IllegalArgumentException("invalid height offset");
        }
        return new FlagMotionState(y, y, 0.0D, 0, false, defaultY);
    }
}
