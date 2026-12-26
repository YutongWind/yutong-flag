package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PerformanceProbeWindowTest {
    private static final long MS = 1_000_000L;

    @Test
    void frameIntervalsFeedTheCountsAveragesAndSlowThresholds() {
        PerformanceProbeWindow window = new PerformanceProbeWindow();
        assertFalse(window.isStarted());
        assertFalse(window.isDue(100_000_000L));
        long now = 1_000L * MS;
        window.recordSample(now);
        assertTrue(window.isStarted());
        assertEquals(0L, window.samples(), "the first frame only opens the window");

        long[] gaps = {16L, 33L, 49L, 50L, 99L, 100L};
        long sum = 0L;
        for (long gap : gaps) {
            now += gap * MS;
            window.recordSample(now);
            sum += gap;
        }
        assertEquals(gaps.length, window.samples());
        assertEquals(sum * MS, window.sampleTotalNanos());
        assertEquals(sum * (double) MS / gaps.length, window.averageSampleNanos(), 0.001D);
        assertEquals(100L * MS, window.maxSampleNanos());
        assertEquals(5L, window.slowSamples());
        assertEquals(3L, window.verySlowSamples());
        assertEquals(1L, window.severeSamples());
        assertFalse(window.isDue(now + 1L));
        assertTrue(window.isDue(1_000L * MS + PerformanceProbeWindow.DEFAULT_INTERVAL_NANOS),
                "five seconds from the opening frame closes the window");
    }

    @Test
    void workDurationsAreAveragedSeparatelyFromFrameSpacing() {
        PerformanceProbeWindow window = new PerformanceProbeWindow();
        window.recordWork(-1L);
        window.recordWork(0L);
        window.recordWork(2_000_000L);
        window.recordWork(4_000_000L);
        assertEquals(3L, window.workSamples());
        assertEquals(6_000_000L, window.workTotalNanos());
        assertEquals(2_000_000.0D, window.averageWorkNanos(), 0.001D);
        assertEquals(4_000_000L, window.maxWorkNanos());
        assertEquals(0L, window.samples(), "measuring our work does not manufacture a frame interval");
    }

    @Test
    void rollingAndDiscardingCannotLeakAnOldLongIntervalIntoTheNextReport() {
        PerformanceProbeWindow window = new PerformanceProbeWindow(1_000_000_000L);
        window.recordSample(0L);
        window.recordSample(250_000_000L);
        assertFalse(window.isDue(900_000_000L));
        assertTrue(window.isDue(1_000_000_000L));
        window.roll(1_000_000_000L);
        assertTrue(window.isStarted());
        assertEquals(0L, window.samples());
        window.recordSample(1_016_000_000L);
        assertEquals(1L, window.samples());
        assertEquals(16L * MS, window.maxSampleNanos());

        window.discard();
        assertFalse(window.isStarted());
        assertEquals(0L, window.samples());
        assertEquals(0L, window.workSamples());
        window.recordSample(9_000_000_000L);
        assertFalse(window.isDue(9_900_000_000L), "a discarded window starts fresh on its next sample");
        assertTrue(window.isDue(10_000_000_000L));
    }

    @Test
    void outOfOrderClockResetsInsteadOfRecordingANegativeFrame() {
        PerformanceProbeWindow window = new PerformanceProbeWindow();
        window.recordSample(10_000_000L);
        window.recordSample(5_000_000L);
        assertEquals(0L, window.samples());
        assertEquals(0L, window.sampleTotalNanos());
        window.recordSample(6_000_000L);
        assertEquals(1L, window.samples());
        assertEquals(1_000_000L, window.maxSampleNanos());
        assertThrows(IllegalArgumentException.class, () -> new PerformanceProbeWindow(0L));
        assertThrows(IllegalArgumentException.class, () -> new PerformanceProbeWindow(-1L));
    }

    @Test
    void serverTickThresholdsDoNotTreatAnOnScheduleFiftyMillisecondTickAsSlow() {
        PerformanceProbeWindow ticks = new PerformanceProbeWindow(
                PerformanceProbeWindow.DEFAULT_INTERVAL_NANOS, 60_000_000L, 100_000_000L, 250_000_000L);
        long[] gaps = {50L, 51L, 59L, 60L, 99L, 100L, 249L, 250L};
        long now = 0L;
        ticks.recordSample(now);
        for (long gap : gaps) {
            now += gap * MS;
            ticks.recordSample(now);
        }
        assertEquals(gaps.length, ticks.samples());
        assertEquals(5L, ticks.slowSamples(), "60/99/100/249/250 ms are at or above the slow threshold");
        assertEquals(3L, ticks.verySlowSamples(), "100/249/250 ms are at or above the very-slow threshold");
        assertEquals(1L, ticks.severeSamples(), "only 250 ms and above is severe");
        assertThrows(IllegalArgumentException.class,
                () -> new PerformanceProbeWindow(1_000L, 60L, 50L, 100L));
    }
}
