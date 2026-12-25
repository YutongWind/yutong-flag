package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagMotionTest {
    private static final double MAX_DISTANCE = 64.0;
    private static final double MIN_TIME = 0.1;
    private static final double MAX_TIME = 600.0;

    private static Optional<FlagMotion.MovePlan> plan(boolean up, double distance, double time) {
        return FlagMotion.planMove(up, 70.0, distance, time, MAX_DISTANCE, MIN_TIME, MAX_TIME);
    }

    @Test
    void plansUpwardAndDownwardMovesFromCurrentHeight() {
        FlagMotion.MovePlan up = plan(true, 5.0, 10.0).orElseThrow();
        assertEquals(75.0, up.targetY());
        assertEquals(0.5, up.moveSpeed());
        assertEquals(200, up.totalTicks());

        FlagMotion.MovePlan down = plan(false, 2.5, 1.0).orElseThrow();
        assertEquals(67.5, down.targetY());
        assertEquals(2.5, down.moveSpeed());
        assertEquals(20, down.totalTicks());
    }

    @Test
    void acceptsInclusiveRangeEndpoints() {
        assertTrue(plan(true, 0.0, 0.1).isPresent());
        assertTrue(plan(true, 64.0, 600.0).isPresent());
        assertTrue(plan(false, 64.0, 0.1).isPresent());
    }

    @Test
    void rejectsOutOfRangeAndNonFiniteNumbers() {
        assertTrue(plan(true, -0.01, 10.0).isEmpty());
        assertTrue(plan(true, 64.01, 10.0).isEmpty());
        assertTrue(plan(true, 5.0, 0.099).isEmpty());
        assertTrue(plan(true, 5.0, 600.01).isEmpty());
        assertTrue(plan(true, Double.NaN, 10.0).isEmpty());
        assertTrue(plan(true, Double.POSITIVE_INFINITY, 10.0).isEmpty());
        assertTrue(plan(true, 5.0, Double.NaN).isEmpty());
        assertTrue(FlagMotion.planMove(true, 70.0, 5.0, 10.0, MAX_DISTANCE, 11.0, 10.0).isEmpty());
    }

    @Test
    void stepReachesTargetExactlyAndStopsOnFinalTick() {
        FlagMotion.MovePlan move = plan(true, 5.0, 10.0).orElseThrow();
        double y = 70.0;
        int remaining = move.totalTicks();
        double speed = move.moveSpeed();
        int ticks = 0;
        FlagMotion.StepResult result;
        do {
            result = FlagMotion.step(y, move.targetY(), speed, remaining);
            y = result.newY();
            remaining = result.remainingTicks();
            speed = result.moveSpeed();
            ticks++;
            assertTrue(ticks <= move.totalTicks(), "movement must not exceed its planned duration");
        } while (result.moving());
        assertEquals(200, ticks);
        assertEquals(75.0, y);
        assertEquals(0, remaining);
        assertEquals(0.0, speed);
        assertFalse(result.moving());
    }

    @Test
    void stepSnapsWithoutOvershootForTinyAndLargeDeltas() {
        FlagMotion.MovePlan tiny = plan(false, 0.001, 0.1).orElseThrow();
        double tinyY = 70.0;
        int tinyTicks = 0;
        FlagMotion.StepResult tinyResult;
        do {
            tinyResult = FlagMotion.step(tinyY, tiny.targetY(), tiny.moveSpeed(), tiny.totalTicks() - tinyTicks);
            tinyY = tinyResult.newY();
            tinyTicks++;
            assertTrue(tinyY >= tiny.targetY(), "a downward move must never overshoot");
            assertTrue(tinyTicks <= tiny.totalTicks(), "a tiny move must still finish on schedule");
        } while (tinyResult.moving());
        assertEquals(tiny.targetY(), tinyY);
        assertEquals(tiny.totalTicks(), tinyTicks);

        FlagMotion.MovePlan large = plan(false, 64.0, 0.1).orElseThrow();
        double largeY = 70.0;
        int largeTicks = 0;
        FlagMotion.StepResult largeResult;
        do {
            largeResult = FlagMotion.step(largeY, large.targetY(), large.moveSpeed(), large.totalTicks() - largeTicks);
            largeY = largeResult.newY();
            largeTicks++;
            assertTrue(largeY >= large.targetY(), "a large downward step must not overshoot");
            assertTrue(largeTicks <= large.totalTicks(), "a large move must still finish on schedule");
        } while (largeResult.moving());
        assertEquals(large.targetY(), largeY);
        assertEquals(large.totalTicks(), largeTicks);
    }

    @Test
    void zeroDistanceCompletesAtCurrentHeight() {
        FlagMotion.MovePlan zero = plan(true, 0.0, 0.1).orElseThrow();
        assertEquals(70.0, zero.targetY());
        assertEquals(2, zero.totalTicks());
        FlagMotion.StepResult first = FlagMotion.step(70.0, zero.targetY(), 0.0, 2);
        assertTrue(first.moving());
        assertEquals(70.0, first.newY());
        FlagMotion.StepResult last = FlagMotion.step(first.newY(), zero.targetY(), first.moveSpeed(),
                first.remainingTicks());
        assertFalse(last.moving());
        assertEquals(70.0, last.newY());
    }

    @Test
    void inconsistentSavedRemainingTicksStopsSafely() {
        FlagMotion.StepResult result = FlagMotion.step(72.0, 70.0, -1.0, 0);
        assertFalse(result.moving());
        assertEquals(72.0, result.newY());
        assertEquals(0.0, result.moveSpeed());
        assertEquals(0, result.remainingTicks());
    }

    @Test
    void everyServerTickAdvancesByAnEqualDistanceForFractionalDurations() {
        double[][] cases = {
                {5.0, 1.01, 20.0},   // rounds down: the old final-tick snap was larger
                {5.0, 1.04, 21.0},   // rounds up: the old final-tick snap was smaller
                {0.001, 0.1, 2.0},
                {64.0, 0.1, 2.0},
                {5.0, 600.0, 12000.0}
        };
        for (double[] sample : cases) {
            FlagMotion.MovePlan move = plan(true, sample[0], sample[1]).orElseThrow();
            assertEquals((int) sample[2], move.totalTicks());
            double expectedStep = sample[0] / move.totalTicks();
            double y = 70.0;
            for (int tick = 0; tick < move.totalTicks(); tick++) {
                int remaining = move.totalTicks() - tick;
                FlagMotion.StepResult result = FlagMotion.step(y, move.targetY(), move.moveSpeed(), remaining);
                double step = result.newY() - y;
                assertEquals(expectedStep, step, 1.0e-11, "uniform step at tick " + tick);
                assertEquals(remaining - 1, result.remainingTicks());
                if (remaining == 1) {
                    assertFalse(result.moving());
                    assertEquals(0.0, result.moveSpeed());
                } else {
                    assertTrue(result.moving());
                    assertEquals(move.moveSpeed(), result.moveSpeed());
                }
                y = result.newY();
            }
            assertEquals(move.targetY(), y);
        }
    }

    @Test
    void renderSamplingIsLinearInFractionalTicksAndClampedToItsSegment() {
        assertEquals(70.0, FlagMotion.sampleY(70.0, 75.0, 200, 0.0));
        assertEquals(71.25, FlagMotion.sampleY(70.0, 75.0, 200, 50.0), 1.0e-12);
        assertEquals(71.5625, FlagMotion.sampleY(70.0, 75.0, 200, 62.5), 1.0e-12);
        assertEquals(74.975, FlagMotion.sampleY(70.0, 75.0, 200, 199.0), 1.0e-12);
        assertEquals(75.0, FlagMotion.sampleY(70.0, 75.0, 200, 200.0));
        assertEquals(75.0, FlagMotion.sampleY(70.0, 75.0, 200, 999.0));
        assertEquals(70.0, FlagMotion.sampleY(70.0, 75.0, 200, -1.0));
        assertEquals(67.5, FlagMotion.sampleY(70.0, 65.0, 20, 10.0), 1.0e-12);
        assertEquals(75.0, FlagMotion.sampleY(Double.NaN, 75.0, 200, 0.0));
    }
}
