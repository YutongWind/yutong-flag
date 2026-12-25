package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagWaveAmplitudeTest {
    private static final double WIDTH = 3.0D;
    private static final double HEIGHT = 1.5D;
    private static final double TIME = 0.73D;

    @Test
    void zeroAmplitudeProducesACompletelyStillFlatRectangularCloth() {
        for (double time : new double[]{0.0D, TIME, 1.9D, 380.0D}) {
            for (int row = 0; row <= 12; row++) {
                for (int col = 0; col <= 16; col++) {
                    double u = col / 16.0D;
                    double s = row / 12.0D;
                    FlagSoftWave.Sample flat = FlagSoftWave.sample(u, s, WIDTH, HEIGHT, time, 0.0D);
                    assertEquals(u * WIDTH, flat.x(), 1.0E-6D);
                    assertEquals(-s * HEIGHT, flat.y(), 1.0E-6D);
                    assertEquals(0.0D, flat.z(), 1.0E-6D);
                    assertEquals(0.0D, flat.normalX(), 1.0E-6D);
                    assertEquals(0.0D, flat.normalY(), 1.0E-6D);
                    assertEquals(1.0D, flat.normalZ(), 1.0E-6D);
                    assertEquals(1.0D, flat.shade(), 1.0E-6D);
                }
            }
        }
    }

    @Test
    void everyDisplacementScalesProportionallyWithTheAdjustableStrength() {
        for (double u : new double[]{0.15D, 0.5D, 0.8D, 1.0D}) {
            for (double s : new double[]{0.0D, 0.3D, 0.7D, 1.0D}) {
                FlagSoftWave.Sample baseline = FlagSoftWave.sample(u, s, WIDTH, HEIGHT, TIME);
                FlagSoftWave.Sample explicitDefault = FlagSoftWave.sample(u, s, WIDTH, HEIGHT, TIME, 1.0D);
                assertEquals(baseline, explicitDefault, "legacy overload must mean the r09 strength exactly");
                double restX = u * WIDTH;
                double restY = -s * HEIGHT;
                for (double strength : new double[]{0.25D, 0.5D, 1.5D, 2.0D, 4.0D}) {
                    FlagSoftWave.Sample wave = FlagSoftWave.sample(u, s, WIDTH, HEIGHT, TIME, strength);
                    assertEquals((baseline.x() - restX) * strength, wave.x() - restX, 1.0E-6D);
                    assertEquals((baseline.y() - restY) * strength, wave.y() - restY, 1.0E-6D);
                    assertEquals(baseline.z() * strength, wave.z(), 1.0E-6D);
                    assertEquals(1.0D, Math.sqrt(wave.normalX() * wave.normalX()
                            + wave.normalY() * wave.normalY() + wave.normalZ() * wave.normalZ()), 1.0E-5D);
                    assertTrue(Double.isFinite(wave.normalX()) && Double.isFinite(wave.normalY())
                            && Double.isFinite(wave.normalZ()) && Double.isFinite(wave.shade()));
                    assertTrue(wave.shade() >= FlagSoftWave.MIN_SHADE && wave.shade() <= 1.0D);
                }
            }
        }
    }

    @Test
    void strongerWaveChangesActualSilhouetteNotOnlyBrightness() {
        double calmDepth = 0.0D;
        double strongDepth = 0.0D;
        double calmSway = 0.0D;
        double strongSway = 0.0D;
        for (double time = 0.0D; time < FlagSoftWave.PERIOD_SECONDS; time += 0.05D) {
            FlagSoftWave.Sample calm = FlagSoftWave.sample(1.0D, 1.0D, WIDTH, HEIGHT, time, 0.5D);
            FlagSoftWave.Sample strong = FlagSoftWave.sample(1.0D, 1.0D, WIDTH, HEIGHT, time, 2.0D);
            calmDepth = Math.max(calmDepth, Math.abs(calm.z()));
            strongDepth = Math.max(strongDepth, Math.abs(strong.z()));
            calmSway = Math.max(calmSway, Math.abs(calm.x() - WIDTH));
            strongSway = Math.max(strongSway, Math.abs(strong.x() - WIDTH));
        }
        assertTrue(strongDepth > calmDepth * 3.9D && strongDepth > 0.2D);
        assertTrue(strongSway > calmSway * 3.9D && strongSway > 0.07D);
        assertTrue(calmDepth > 0.04D);
    }

    @Test
    void reusableGridHonoursStrengthAndKeepsDefaultAndLegacyOverloadsEquivalent() {
        float[] implicit = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];
        float[] explicit = new float[implicit.length];
        float[] flat = new float[implicit.length];
        FlagSoftWave.fillGrid(WIDTH, HEIGHT, TIME, implicit);
        FlagSoftWave.fillGrid(WIDTH, HEIGHT, TIME, 1.0D, explicit);
        FlagSoftWave.fillGrid(WIDTH, HEIGHT, TIME, 0.0D, flat);
        for (int vertex = 0; vertex < FlagSoftWave.vertexCount(); vertex++) {
            int at = vertex * FlagSoftWave.STRIDE;
            int col = vertex % (FlagSoftWave.COLUMNS + 1);
            int row = vertex / (FlagSoftWave.COLUMNS + 1);
            double u = col / (double) FlagSoftWave.COLUMNS;
            for (int component = 0; component < FlagSoftWave.STRIDE; component++) {
                assertEquals(implicit[at + component], explicit[at + component], 1.0E-5D);
                if (component == 0) { assertEquals(u * WIDTH, flat[at], 1.0E-4D); }
                if (component == 1) { assertEquals(-row / (double) FlagSoftWave.ROWS * HEIGHT, flat[at + 1], 1.0E-4D); }
                if (component == 2) { assertEquals(0.0F, flat[at + 2], 1.0E-4D); }
            }
        }
        float[] half = new float[implicit.length];
        FlagSoftWave.fillGrid(WIDTH, HEIGHT, TIME, 0.5D, half);
        assertFalse(java.util.Arrays.equals(flat, half));
        assertFalse(java.util.Arrays.equals(half, implicit));
    }

    @Test
    void amplitudeSanitizerNeverPoisonsGeometryOrChangesRetiredPreferences() {
        assertEquals(1.0D, FlagSoftWave.safeAmplitude(Double.NaN));
        assertEquals(1.0D, FlagSoftWave.safeAmplitude(Double.POSITIVE_INFINITY));
        assertEquals(0.0D, FlagSoftWave.safeAmplitude(-0.5D));
        assertEquals(4.0D, FlagSoftWave.safeAmplitude(99.0D));
        FlagSoftWave.Sample fallback = FlagSoftWave.sample(0.8D, 0.8D, WIDTH, HEIGHT, TIME, Double.NaN);
        FlagSoftWave.Sample original = FlagSoftWave.sample(0.8D, 0.8D, WIDTH, HEIGHT, TIME, 1.0D);
        assertEquals(original.z(), fallback.z(), 1.0E-6D);
        assertEquals(original.shade(), fallback.shade(), 1.0E-6D);
        for (double strength : new double[]{Double.NEGATIVE_INFINITY, -99.0D, 99.0D}) {
            for (float value : implicit(strength)) {
                assertTrue(Float.isFinite(value));
            }
        }
    }

    private static float[] implicit() {
        float[] values = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];
        FlagSoftWave.fillGrid(WIDTH, HEIGHT, TIME, values);
        return values;
    }

    private static float[] implicit(double strength) {
        float[] values = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];
        FlagSoftWave.fillGrid(WIDTH, HEIGHT, TIME, strength, values);
        return values;
    }
}
