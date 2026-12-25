package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagWaveDetentsTest {
    @Test
    void fourFixedLevelsAreDistinctAndSpanStillToStrong() {
        assertEquals(4, FlagWaveDetents.COUNT);
        assertEquals(0.0F, FlagWaveDetents.valueAt(0));
        assertEquals(0.5F, FlagWaveDetents.valueAt(1));
        assertEquals(1.0F, FlagWaveDetents.valueAt(2));
        assertEquals(2.0F, FlagWaveDetents.valueAt(3));
        for (int i = 1; i < FlagWaveDetents.COUNT; i++) {
            assertTrue(FlagWaveDetents.valueAt(i) > FlagWaveDetents.valueAt(i - 1));
            assertTrue(FlagWaveDetents.labelKey(i).matches("[a-z0-9_.]+"));
            assertTrue(!FlagWaveDetents.labelKey(i).equals(FlagWaveDetents.labelKey(i - 1)));
        }
    }

    @Test
    void pointerPositionsAlwaysSnapToAWholeNotchIncludingBothEndpoints() {
        double[] expectedPositions = {0.0D, 1.0D / 3.0D, 2.0D / 3.0D, 1.0D};
        for (int i = 0; i < FlagWaveDetents.COUNT; i++) {
            assertEquals(expectedPositions[i], FlagWaveDetents.position(i), 1.0E-12D);
            assertEquals(i, FlagWaveDetents.indexAt(expectedPositions[i]));
            assertEquals(FlagWaveDetents.valueAt(i), FlagWaveDetents.valueAt(FlagWaveDetents.indexAt(expectedPositions[i])));
        }
        // Each interval between notches chooses the nearer stop; exact midpoints round right.
        double halfSpacing = 1.0D / 6.0D;
        for (int i = 0; i < FlagWaveDetents.COUNT; i++) {
            double center = FlagWaveDetents.position(i);
            for (double offset : new double[]{-halfSpacing * 0.98D, -halfSpacing * 0.49D, 0.0D,
                    halfSpacing * 0.49D, halfSpacing * 0.98D}) {
                double sample = Math.max(0.0D, Math.min(1.0D, center + offset));
                int snapped = FlagWaveDetents.indexAt(sample);
                assertTrue(Math.abs(FlagWaveDetents.position(snapped) - sample) <= halfSpacing + 1.0E-12D);
            }
        }
        assertEquals(0, FlagWaveDetents.indexAt(-50.0D));
        assertEquals(3, FlagWaveDetents.indexAt(50.0D));
        assertEquals(FlagWaveDetents.DEFAULT_INDEX, FlagWaveDetents.indexAt(Double.NaN));
        assertEquals(FlagWaveDetents.DEFAULT_INDEX, FlagWaveDetents.indexAt(Double.POSITIVE_INFINITY));
        assertEquals(0, FlagWaveDetents.indexAt(0.166D));
        assertEquals(1, FlagWaveDetents.indexAt(0.167D));
        assertEquals(2, FlagWaveDetents.indexAt(0.5D));
        assertEquals(3, FlagWaveDetents.indexAt(0.834D));
        assertEquals(3, FlagWaveDetents.indexAt(0.850D));
    }

    @Test
    void legacyAmplitudeChoosesNearestNotchAndNeverEscapesTheFourValues() {
        assertEquals(0, FlagWaveDetents.nearestIndex(0.0F));
        assertEquals(1, FlagWaveDetents.nearestIndex(0.5F));
        assertEquals(2, FlagWaveDetents.nearestIndex(1.0F));
        assertEquals(3, FlagWaveDetents.nearestIndex(2.0F));
        assertEquals(0, FlagWaveDetents.nearestIndex(-3.0F));
        assertEquals(0, FlagWaveDetents.nearestIndex(0.24F));
        assertEquals(1, FlagWaveDetents.nearestIndex(0.25F));
        assertEquals(1, FlagWaveDetents.nearestIndex(0.74F));
        assertEquals(2, FlagWaveDetents.nearestIndex(0.75F));
        assertEquals(2, FlagWaveDetents.nearestIndex(1.49F));
        assertEquals(3, FlagWaveDetents.nearestIndex(1.5F));
        assertEquals(3, FlagWaveDetents.nearestIndex(4.0F));
        assertEquals(FlagWaveDetents.DEFAULT_INDEX, FlagWaveDetents.nearestIndex(Float.NaN));
        assertEquals(FlagWaveDetents.DEFAULT_INDEX, FlagWaveDetents.nearestIndex(Float.NEGATIVE_INFINITY));
        for (float legacy : new float[]{-100.0F, -0.0F, 0.1F, 0.33F, 0.75F, 1.5F, 3.99F, 100.0F}) {
            int index = FlagWaveDetents.nearestIndex(legacy);
            assertTrue(index >= 0 && index < FlagWaveDetents.COUNT);
            float chosen = FlagWaveDetents.valueAt(index);
            assertTrue(Math.abs(chosen - legacy) <= Math.abs(FlagWaveDetents.valueAt(
                    Math.max(0, index - 1)) - legacy));
            assertTrue(Math.abs(chosen - legacy) <= Math.abs(FlagWaveDetents.valueAt(
                    Math.min(3, index + 1)) - legacy));
        }
    }

    @Test
    void outOfRangeIndicesAreClampedAndNonFiniteStoredValuesUseStandard() {
        assertEquals(0, FlagWaveDetents.clampIndex(-5));
        assertEquals(3, FlagWaveDetents.clampIndex(5));
        assertEquals(0.0F, FlagWaveDetents.valueAt(-5));
        assertEquals(2.0F, FlagWaveDetents.valueAt(5));
        assertEquals(1.0D, FlagWaveDetents.position(99));
        int standard = FlagWaveDetents.DEFAULT_INDEX;
        assertEquals(1.0F, FlagWaveDetents.valueAt(standard));
        assertEquals(FlagWaveDetents.DEFAULT_INDEX, FlagWaveDetents.nearestIndex(Float.POSITIVE_INFINITY));
        for (int i = -4; i < 8; i++) {
            assertEquals("gui.yutong_flag.wave_level." + switch (FlagWaveDetents.clampIndex(i)) {
                case 0 -> "still";
                case 1 -> "breeze";
                case 2 -> "standard";
                default -> "strong";
            }, FlagWaveDetents.labelKey(i));
        }
    }
}
