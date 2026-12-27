package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagMotionRenderSamplerTest {
    private static final long TICK_NANOS = 50_000_000L;
    private static final double TOLERANCE = 1.0e-12D;

    private static FlagMotion.MovePlan plan(boolean up, double startY, double distance, double seconds) {
        return FlagMotion.planMove(up, startY, distance, seconds, 64.0D, 0.1D, 600.0D).orElseThrow();
    }

    /** The same 1/4096-grid position sample vanilla sends to remote clients. */
    private static double reportedPosition(double serverY) {
        return Math.round(serverY * 4096.0D) / 4096.0D;
    }

    private static double advanceServer(FlagMotion.MovePlan plan, double startY, int ticks) {
        double y = startY;
        int remaining = plan.totalTicks();
        for (int i = 0; i < ticks; i++) {
            FlagMotion.StepResult step = FlagMotion.step(y, plan.targetY(), plan.moveSpeed(), remaining);
            y = step.newY();
            remaining = step.remainingTicks();
        }
        return y;
    }

    @Test
    void oddDistanceAndOddTickDurationRenderInEqualFrameIncrements() {
        double startY = 70.0D;
        FlagMotion.MovePlan plan = plan(true, startY, 0.015D, 1.05D);
        assertEquals(21, plan.totalTicks());
        double perTick = (plan.targetY() - startY) / plan.totalTicks();
        assertTrue(perTick < 0.002762D, "this is slow enough for vanilla to hold back position packets");

        double serverY = advanceServer(plan, startY, 3);
        double firstReported = reportedPosition(serverY);
        FlagMotionRenderSampler sampler = new FlagMotionRenderSampler();
        double first = sampler.sample(41, true, startY, plan.targetY(), plan.totalTicks(), firstReported, 0L);
        assertEquals(firstReported, first, 0.0D);

        // The first observation may be a rounded position. Preserve the planned
        // speed and the fractional duration left instead of rounding it to ticks.
        double leftTicks = (plan.targetY() - firstReported) / perTick;
        double leftNanos = leftTicks * TICK_NANOS;
        double previous = first;
        for (int frame = 1; frame < 100; frame++) {
            long now = Math.round(leftNanos * frame / 100.0D);
            double actual = sampler.sample(41, true, startY, plan.targetY(), plan.totalTicks(), firstReported, now);
            double expected = firstReported + (plan.targetY() - firstReported) * now / leftNanos;
            assertEquals(expected, actual, TOLERANCE);
            assertTrue(actual > previous, "cloth must move on every rendered frame, not only on position packets");
            previous = actual;
        }
        assertEquals(plan.targetY(), sampler.sample(41, true, startY, plan.targetY(), plan.totalTicks(),
                firstReported, (long) Math.ceil(leftNanos) + 1L), 0.0D);
    }

    @Test
    void frozenAndJumpingPositionPacketsDoNotPauseOrJoltTheRunningPlan() {
        double startY = 70.0D;
        FlagMotion.MovePlan plan = plan(true, startY, 0.021D, 1.05D);
        assertEquals(21, plan.totalTicks());
        double duration = plan.totalTicks() * TICK_NANOS;
        double speed = (plan.targetY() - startY) / duration;
        FlagMotionRenderSampler sampler = new FlagMotionRenderSampler();
        double lastReported = startY;
        double previous = startY;

        for (int frame = 0; frame <= 210; frame++) {
            long now = frame * 5_000_000L;
            if (frame > 0 && frame % 8 == 0) {
                // The transport holds a coordinate, then jumps it by one codec
                // unit when accumulated movement becomes large enough to send.
                lastReported = reportedPosition(startY + speed * now);
            }
            double actual = sampler.sample(9, true, startY, plan.targetY(), plan.totalTicks(), lastReported, now);
            double expected = startY + speed * now;
            assertEquals(Math.min(plan.targetY(), expected), actual, TOLERANCE);
            if (frame > 0) {
                assertTrue(actual > previous, "a frozen packet interval must not freeze the cloth");
            }
            previous = actual;
        }
        assertEquals(plan.targetY(), previous, 0.0D);
    }

    @Test
    void lateJoinStartsAtTheCurrentHeightAndFinishesOnTheRemainingTimeline() {
        double startY = 70.0D;
        FlagMotion.MovePlan plan = plan(true, startY, 7.0D, 0.35D);
        assertEquals(7, plan.totalTicks());
        double current = advanceServer(plan, startY, 3);
        FlagMotionRenderSampler sampler = new FlagMotionRenderSampler();

        assertEquals(current, sampler.sample(12, true, startY, plan.targetY(), plan.totalTicks(), current, 0L), 0.0D);
        assertEquals(75.0D, sampler.sample(12, true, startY, plan.targetY(), plan.totalTicks(), current,
                2L * TICK_NANOS), TOLERANCE);
        assertEquals(77.0D, sampler.sample(12, true, startY, plan.targetY(), plan.totalTicks(), current,
                4L * TICK_NANOS), TOLERANCE);
        assertEquals(77.0D, sampler.sample(12, true, startY, plan.targetY(), plan.totalTicks(), current,
                30L * TICK_NANOS), 0.0D);
    }

    @Test
    void completionStopResetAndANewRevisionEachReplaceTheDisplayedPlan() {
        FlagMotionRenderSampler sampler = new FlagMotionRenderSampler();
        assertEquals(70.0D, sampler.sample(1, true, 70.0D, 73.0D, 3, 70.0D, 0L), 0.0D);
        assertEquals(71.0D, sampler.sample(1, true, 70.0D, 73.0D, 3, 70.9D, TICK_NANOS), TOLERANCE);

        // The completion revision lands exactly on its target even if the last
        // quantized position update is still behind or arrives out of order.
        assertEquals(73.0D, sampler.sample(2, false, 70.0D, 73.0D, 3, 72.8D, 3L * TICK_NANOS), 0.0D);
        assertEquals(73.0D, sampler.sample(2, false, 70.0D, 73.0D, 3, 71.0D, 4L * TICK_NANOS), 0.0D);

        // /flag stop publishes where it actually stopped, not the former target.
        assertEquals(72.5D, sampler.sample(3, false, 70.0D, 72.5D, 3, 72.25D, 5L * TICK_NANOS), 0.0D);
        // Reset skips the rest of any old travel.
        assertEquals(70.0D, sampler.sample(4, false, 70.0D, 70.0D, 0, 71.75D, 6L * TICK_NANOS), 0.0D);

        long reverseStart = 9L * TICK_NANOS;
        assertEquals(70.0D, sampler.sample(5, true, 70.0D, 69.1D, 5, 70.0D, reverseStart), 0.0D);
        assertEquals(69.64D, sampler.sample(5, true, 70.0D, 69.1D, 5, 70.0D, reverseStart + 2L * TICK_NANOS),
                TOLERANCE);
        assertEquals(69.1D, sampler.sample(5, true, 70.0D, 69.1D, 5, 70.0D, reverseStart + 5L * TICK_NANOS),
                TOLERANCE);
    }

    @Test
    void unsynchronizedDefaultsAndInvalidPlansFallBackToTheRealEntityHeight() {
        FlagMotionRenderSampler sampler = new FlagMotionRenderSampler();
        // Revision zero and target zero are accessor defaults before first sync.
        assertEquals(70.0D, sampler.sample(0, false, 0.0D, 0.0D, 0, 70.0D, 0L), 0.0D);
        assertEquals(70.0D, sampler.sample(1, true, 70.0D, 80.0D, 0, 70.0D, 0L), 0.0D);
        assertEquals(70.0D, sampler.sample(2, true, 70.0D, Double.NaN, 5, 70.0D, 0L), 0.0D);
        assertEquals(70.0D, sampler.sample(3, true, Double.NEGATIVE_INFINITY, 80.0D, 5, 70.0D, 0L), 0.0D);
        assertEquals(70.0D, sampler.sample(4, false, 70.0D, Double.POSITIVE_INFINITY, 0, 70.0D, 0L), 0.0D);
        assertEquals(70.5D, sampler.sample(5, false, 70.0D, 70.5D, 0, 70.0D, 0L), 0.0D);
    }

    @Test
    void oddAndEvenDistancesAndDurationsShareTheSameContinuousLaw() {
        double[] distances = {1.0D, 3.0D, 5.0D, 0.015D, 0.021D, 1.37D};
        double[] durations = {0.15D, 0.35D, 0.45D, 1.05D, 3.0D};
        int revision = 1;
        for (boolean up : new boolean[]{true, false}) {
            for (double distance : distances) {
                for (double seconds : durations) {
                    double startY = 70.0D;
                    FlagMotion.MovePlan plan = plan(up, startY, distance, seconds);
                    double perTick = (plan.targetY() - startY) / plan.totalTicks();
                    int alreadyTravelled = Math.max(1, plan.totalTicks() / 3);
                    double observed = reportedPosition(advanceServer(plan, startY, alreadyTravelled));
                    double leftTicks = (plan.targetY() - observed) / perTick;
                    double leftNanos = leftTicks * TICK_NANOS;
                    FlagMotionRenderSampler sampler = new FlagMotionRenderSampler();

                    for (int sample = 0; sample <= 10; sample++) {
                        long now = (long) (leftNanos * sample / 10.0D);
                        double actual = sampler.sample(revision, true, startY, plan.targetY(), plan.totalTicks(),
                                sample == 0 ? observed : startY, now);
                        double expected = observed + (plan.targetY() - observed) * now / leftNanos;
                        assertEquals(expected, actual, TOLERANCE,
                                () -> "distance=" + distance + " duration=" + seconds + " up=" + up);
                    }
                    assertEquals(plan.targetY(), sampler.sample(revision, true, startY, plan.targetY(),
                            plan.totalTicks(), observed, (long) Math.ceil(leftNanos) + 1L), 0.0D);
                    revision++;
                }
            }
        }
    }
}
