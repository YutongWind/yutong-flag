package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FlagRenderDistanceTest {
    @Test
    void includesFlagsUpToAndOnTheDefaultRadiusAndRejectsThoseBeyond() {
        assertTrue(FlagRenderDistance.isWithin(0, 0, 0, 32));
        assertTrue(FlagRenderDistance.isWithin(32, 0, 0, 32));
        assertTrue(FlagRenderDistance.isWithin(-32, 0, 0, 32));
        assertTrue(FlagRenderDistance.isWithin(0, 32, 0, 32));
        assertTrue(FlagRenderDistance.isWithin(0, 0, -32, 32));
        assertFalse(FlagRenderDistance.isWithin(Math.nextUp(32.0D), 0, 0, 32));
        assertFalse(FlagRenderDistance.isWithin(0, -32.01D, 0, 32));
        assertFalse(FlagRenderDistance.isWithin(0, 0, 32.01D, 32));
    }

    @Test
    void measuresStraightLineDistanceAcrossAllThreeAxes() {
        assertTrue(FlagRenderDistance.isWithin(16, 16, 16, 32));
        assertFalse(FlagRenderDistance.isWithin(16, 24, 16, 32));
        assertTrue(FlagRenderDistance.isWithin(-640, 480, 0, 1024));
        assertFalse(FlagRenderDistance.isWithin(-640, 800, 0, 1024));
        assertTrue(FlagRenderDistance.isWithin(0.5, -0.25, 0.125, 1));
        assertFalse(FlagRenderDistance.isWithin(0.5, -0.25, 0.125, 0));
    }

    @Test
    void zeroOrNegativeConfigurationDisablesTheDistantPassEvenAtTheCamera() {
        assertFalse(FlagRenderDistance.isWithin(0, 0, 0, 0));
        assertFalse(FlagRenderDistance.isWithin(0, 0, 0, -1));
        assertFalse(FlagRenderDistance.isWithin(1, 2, 3, -32));
    }

    @Test
    void rejectsNonFiniteAndOverflowingCameraOffsets() {
        double[] invalid = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1.0E308D};
        for (double value : invalid) {
            assertFalse(FlagRenderDistance.isWithin(value, 0, 0, 1024));
            assertFalse(FlagRenderDistance.isWithin(0, value, 0, 1024));
            assertFalse(FlagRenderDistance.isWithin(0, 0, value, 1024));
        }
        assertFalse(FlagRenderDistance.isWithin(Double.MAX_VALUE / 4, 0, 0, 1024));
    }
}
