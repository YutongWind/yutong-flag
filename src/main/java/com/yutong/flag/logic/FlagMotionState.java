package com.yutong.flag.logic;

/** Complete authoritative motion state captured for undo of reset or movement. */
public record FlagMotionState(double y, double targetY, double speed, int ticksRemaining, boolean moving, double defaultY) {
    public FlagMotionState {
        if (!Double.isFinite(y) || !Double.isFinite(targetY) || !Double.isFinite(speed)
                || !Double.isFinite(defaultY) || ticksRemaining < 0) {
            throw new IllegalArgumentException("invalid motion state");
        }
    }
}
