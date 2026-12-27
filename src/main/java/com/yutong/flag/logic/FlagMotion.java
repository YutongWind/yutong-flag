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
     * Advances one server tick by an equal share of the remaining distance.
     * Deriving the step from the remaining distance and ticks, rather than
     * rounding the requested seconds to ticks and snapping a larger last step,
     * keeps every tick at distance / totalTicks. The last tick lands exactly.
     */
    public static StepResult step(double currentY, double targetY, double moveSpeed, int remainingTicks) {
        if (remainingTicks <= 0) {
            // Defensive recovery for an inconsistent saved state: stop where it is.
            return new StepResult(currentY, false, 0.0, 0);
        }
        if (remainingTicks == 1) {
            return new StepResult(targetY, false, 0.0, 0);
        }
        if (moveSpeed == 0.0) {
            return new StepResult(currentY, true, 0.0, remainingTicks - 1);
        }
        double remainingDistance = targetY - currentY;
        if (remainingDistance == 0.0) {
            return new StepResult(targetY, false, 0.0, 0);
        }
        double tickDistance = remainingDistance / remainingTicks;
        double candidate = currentY + tickDistance;
        if (!Double.isFinite(candidate)) {
            return new StepResult(targetY, false, 0.0, 0);
        }
        return new StepResult(candidate, true, moveSpeed, remainingTicks - 1);
    }

    /**
     * Render-only linear sampling of an authoritative plan. {@code elapsedTicks}
     * may be fractional (the render thread's sub-tick time); the result is
     * clamped to the segment's exact start and target.
     */
    public static double sampleY(double startY, double targetY, int totalTicks, double elapsedTicks) {
        return sampleY(startY, targetY, (double) totalTicks, elapsedTicks);
    }

    /**
     * Fractional-duration variant used when a client joins a running move.
     * Quantized network positions only estimate how much time is left; rounding
     * that estimate to whole ticks would visibly shorten or lengthen the tail.
     */
    public static double sampleY(double startY, double targetY, double totalTicks, double elapsedTicks) {
        if (!Double.isFinite(startY) || !Double.isFinite(targetY)) {
            return targetY;
        }
        if (!(totalTicks > 0.0D) || !(elapsedTicks < totalTicks)) {
            return targetY;
        }
        if (elapsedTicks <= 0.0D) {
            return startY;
        }
        double t = elapsedTicks / totalTicks;
        double value = startY + (targetY - startY) * t;
        if (startY <= targetY) {
            return Math.max(startY, Math.min(targetY, value));
        }
        return Math.max(targetY, Math.min(startY, value));
    }
}
