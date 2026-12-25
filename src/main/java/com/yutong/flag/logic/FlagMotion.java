package com.yutong.flag.logic;

import java.util.Optional;

/**
 * Pure flag-movement math. No Minecraft types, so it is directly unit-testable.
 */
public final class FlagMotion {
    public static final int TICKS_PER_SECOND = 20;

    private FlagMotion() {
    }

    public record MovePlan(double targetY, double moveSpeed, int totalTicks) {
    }

    public record StepResult(double newY, boolean moving, double moveSpeed, int remainingTicks) {
    }

    public static Optional<MovePlan> planMove(boolean up, double currentY, double distance, double time,
                                              double maxDistance, double minTime, double maxTime) {
        if (!Double.isFinite(currentY) || !Double.isFinite(distance) || !Double.isFinite(time)
                || !Double.isFinite(maxDistance) || !Double.isFinite(minTime) || !Double.isFinite(maxTime)) {
            return Optional.empty();
        }
        if (maxDistance < 0.0 ? distance != 0.0 : distance < 0.0 || distance > maxDistance) {
            return Optional.empty();
        }
        if (time <= 0.0 || minTime < 0.0 || maxTime <= 0.0 || minTime > maxTime
                || time < minTime || time > maxTime) {
            return Optional.empty();
        }
        double rawTicks = time * TICKS_PER_SECOND;
        if (!Double.isFinite(rawTicks) || rawTicks > Integer.MAX_VALUE) {
            return Optional.empty();
        }
        double speed = distance / time;
        double targetY = currentY + (up ? distance : -distance);
        if (!Double.isFinite(speed) || !Double.isFinite(targetY)) {
            return Optional.empty();
        }
        int totalTicks = (int) Math.max(1L, Math.round(rawTicks));
        return Optional.of(new MovePlan(targetY, speed, totalTicks));
    }

    /**
     * Advances one server tick. The final tick snaps exactly to the target so
     * floating-point drift never leaves a flag a fraction of a block away.
     */
    public static StepResult step(double currentY, double targetY, double moveSpeed, int remainingTicks) {
        if (remainingTicks <= 0) {
            // Defensive recovery for an inconsistent saved state: stop where it is.
            return new StepResult(currentY, false, 0.0, 0);
        }
        int remaining = remainingTicks - 1;
        if (moveSpeed == 0.0) {
            return remaining <= 0
                    ? new StepResult(targetY, false, 0.0, 0)
                    : new StepResult(currentY, true, 0.0, remaining);
        }
        double direction = Math.signum(targetY - currentY);
        if (direction == 0.0) {
            return new StepResult(targetY, false, 0.0, 0);
        }
        double candidate = currentY + direction * (Math.abs(moveSpeed) / TICKS_PER_SECOND);
        boolean reached = direction > 0.0 ? candidate >= targetY : candidate <= targetY;
        if (remaining <= 0 || reached) {
            return new StepResult(targetY, false, 0.0, 0);
        }
        return new StepResult(candidate, true, moveSpeed, remaining);
    }
}
