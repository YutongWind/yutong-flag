package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagSoftWaveTest {
    private static final double HEIGHT = 1.5D;

    @Test
    void hoistEdgeStaysFixedFlatAndFullyLit() {
        for (double width : new double[]{0.2D, 1.0D, 3.0D, 12.0D}) {
            for (double time : new double[]{0.0D, 0.37D, 1.9D, 3.8D, 19.6D}) {
                for (int i = 0; i <= 16; i++) {
                    double u = i / 16.0D;
                    FlagSoftWave.Sample sample = FlagSoftWave.sample(u, 0.0D, width, HEIGHT, time);
                    assertEquals((u - 0.5D) * width, sample.x(), 1.0E-6D);
                    assertEquals(HEIGHT / 2.0D, sample.y(), 1.0E-6D);
                    assertEquals(0.0D, sample.z(), 1.0E-7D);
                    assertEquals(0.0D, sample.normalX(), 1.0E-6D);
                    assertEquals(0.0D, sample.normalY(), 1.0E-6D);
                    assertEquals(1.0D, sample.normalZ(), 1.0E-6D);
                    assertEquals(1.0D, sample.shade(), 1.0E-6D);
                }
            }
        }
    }

    @Test
    void displacementGrowsTowardFreeEdgeAndStaysWithinPrototypeAmplitude() {
        double previous = -1.0D;
        for (double s : new double[]{0.1D, 0.25D, 0.5D, 0.75D, 1.0D}) {
            double largest = 0.0D;
            for (double time = 0.0D; time < FlagSoftWave.PERIOD_SECONDS; time += 0.08D) {
                for (int i = 0; i <= 64; i++) {
                    FlagSoftWave.Sample sample = FlagSoftWave.sample(i / 64.0D, s, 3.0D, HEIGHT, time);
                    largest = Math.max(largest, Math.abs(sample.z()));
                    assertTrue(Math.abs(sample.z()) <= FlagSoftWave.AMPLITUDE + 1.0E-6D);
                }
            }
            assertTrue(largest > previous, "wave envelope must grow monotonically toward the free edge");
            assertTrue(largest > 0.001D);
            previous = largest;
        }
        assertTrue(previous > 0.10D, "lower cloth should visibly flex in the prototype");
    }

    @Test
    void waveMovesSmoothlyOverTimeAndRepeatsItsPeriod() {
        double width = 3.0D;
        FlagSoftWave.Sample first = FlagSoftWave.sample(0.64D, 0.72D, width, HEIGHT, 0.0D);
        FlagSoftWave.Sample later = FlagSoftWave.sample(0.64D, 0.72D, width, HEIGHT, 0.2D);
        FlagSoftWave.Sample repeat = FlagSoftWave.sample(0.64D, 0.72D, width, HEIGHT,
                FlagSoftWave.PERIOD_SECONDS);
        FlagSoftWave.Sample laterRepeat = FlagSoftWave.sample(0.64D, 0.72D, width, HEIGHT,
                0.2D + FlagSoftWave.PERIOD_SECONDS);
        assertEquals(first.z(), repeat.z(), 1.0E-6D);
        assertEquals(first.normalX(), repeat.normalX(), 1.0E-6D);
        assertEquals(first.shade(), repeat.shade(), 1.0E-6D);
        assertEquals(later.z(), laterRepeat.z(), 1.0E-6D);
        assertTrue(Math.abs(first.z() - later.z()) > 1.0E-3D);

        // Fine frames between ticks must stay continuous, not jump between poses.
        FlagSoftWave.Sample previous = FlagSoftWave.sample(0.30D, 0.85D, width, HEIGHT, 0.0D);
        double largestStep = 0.0D;
        for (int frame = 1; frame <= 96; frame++) {
            FlagSoftWave.Sample current = FlagSoftWave.sample(0.30D, 0.85D, width, HEIGHT,
                    frame / 120.0D);
            largestStep = Math.max(largestStep, Math.abs(current.z() - previous.z()));
            previous = current;
        }
        assertTrue(largestStep < 0.01D, "sub-tick depth changes must be small and continuous");
    }

    @Test
    void everySampleHasFiniteUnitNormalsAndSoftBoundedShading() {
        boolean observedFoldShading = false;
        for (double width : new double[]{0.05D, 1.0D, 3.0D, 64.0D}) {
            for (double time : new double[]{0.0D, 1.234D, 123.45D}) {
                for (int row = 0; row <= FlagSoftWave.ROWS; row++) {
                    for (int col = 0; col <= FlagSoftWave.COLUMNS; col++) {
                        FlagSoftWave.Sample sample = FlagSoftWave.sample(col / (double) FlagSoftWave.COLUMNS,
                                row / (double) FlagSoftWave.ROWS, width, HEIGHT, time);
                        assertTrue(Double.isFinite(sample.z()));
                        assertTrue(Double.isFinite(sample.shade()));
                        assertTrue(sample.shade() >= FlagSoftWave.MIN_SHADE - 1.0E-6D);
                        assertTrue(sample.shade() <= 1.0D + 1.0E-6D);
                        assertEquals(1.0D, Math.sqrt(sample.normalX() * sample.normalX()
                                + sample.normalY() * sample.normalY()
                                + sample.normalZ() * sample.normalZ()), 1.0E-5D);
                        observedFoldShading |= sample.shade() < 0.99D;
                    }
                }
            }
        }
        assertTrue(observedFoldShading, "folded cloth should have subtle directional shading");
    }

    @Test
    void freeClothAlsoRipplesGentlyInItsOwnPlane() {
        double width = 3.0D;
        double largestSideways = 0.0D;
        double largestLift = 0.0D;
        for (double time = 0.0D; time < FlagSoftWave.PERIOD_SECONDS; time += 0.04D) {
            for (int i = 0; i <= 48; i++) {
                double u = i / 48.0D;
                FlagSoftWave.Sample bottom = FlagSoftWave.sample(u, 1.0D, width, HEIGHT, time);
                double sideways = Math.abs(bottom.x() - (u - 0.5D) * width);
                double lift = Math.abs(bottom.y() + HEIGHT / 2.0D);
                assertTrue(sideways <= 0.040001D, "sideways drift must stay subtle");
                assertTrue(lift <= 0.055001D, "vertical lift must stay subtle");
                largestSideways = Math.max(largestSideways, sideways);
                largestLift = Math.max(largestLift, lift);
            }
        }
        // Both terms follow a sine/cosine, so nonzero travelling phases reach
        // nearly their full small envelope over a complete cycle.
        assertTrue(largestSideways > 0.03D);
        assertTrue(largestLift > 0.04D);

        // A quarter of an in-plane phase later the same lower-edge point has
        // moved, while the hoist above it remains perfectly still.
        FlagSoftWave.Sample now = FlagSoftWave.sample(0.6D, 1.0D, width, HEIGHT, 0.3D);
        FlagSoftWave.Sample next = FlagSoftWave.sample(0.6D, 1.0D, width, HEIGHT, 0.3D + 0.25D);
        assertTrue(Math.abs(now.x() - next.x()) > 1.0E-3D
                || Math.abs(now.y() - next.y()) > 1.0E-3D);
    }

    @Test
    void reusableGridMatchesDirectSamplesRowByRow() {
        double width = 3.0D;
        double time = 0.7D;
        float[] grid = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];
        FlagSoftWave.fillGrid(width, HEIGHT, time, grid);
        for (int row = 0; row <= FlagSoftWave.ROWS; row++) {
            for (int col = 0; col <= FlagSoftWave.COLUMNS; col++) {
                int at = (row * (FlagSoftWave.COLUMNS + 1) + col) * FlagSoftWave.STRIDE;
                FlagSoftWave.Sample expected = FlagSoftWave.sample(col / (double) FlagSoftWave.COLUMNS,
                        row / (double) FlagSoftWave.ROWS, width, HEIGHT, time);
                assertEquals(expected.x(), grid[at], 1.0E-5D);
                assertEquals(expected.y(), grid[at + 1], 1.0E-5D);
                assertEquals(expected.z(), grid[at + 2], 1.0E-5D);
                assertEquals(expected.normalX(), grid[at + 3], 1.0E-5D);
                assertEquals(expected.normalY(), grid[at + 4], 1.0E-5D);
                assertEquals(expected.normalZ(), grid[at + 5], 1.0E-5D);
                assertEquals(expected.shade(), grid[at + 6], 1.0E-5D);
            }
        }
        assertThrows(IllegalArgumentException.class,
                () -> FlagSoftWave.fillGrid(width, HEIGHT, time, new float[grid.length - 1]));
        assertThrows(IllegalArgumentException.class,
                () -> FlagSoftWave.fillGrid(width, HEIGHT, time, null));
    }

    @Test
    void degenerateVisualInputsFallBackWithoutPoisoningGeometry() {
        float[] normal = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];
        float[] sanitized = new float[normal.length];
        FlagSoftWave.fillGrid(3.0D, HEIGHT, 0.4D, normal);
        FlagSoftWave.fillGrid(Double.NaN, HEIGHT, 0.4D, sanitized);
        // An invalid width uses the one-block fallback, so X positions differ from a three-block flag.
        assertTrue(Arrays.equals(normal, sanitized) == false);
        float[] timed = new float[normal.length];
        FlagSoftWave.fillGrid(1.0D, HEIGHT, Double.NaN, timed);
        float[] atZero = new float[normal.length];
        FlagSoftWave.fillGrid(1.0D, HEIGHT, 0.0D, atZero);
        assertTrue(Arrays.equals(timed, atZero));
        for (float value : timed) {
            assertTrue(Float.isFinite(value));
        }
        FlagSoftWave.Sample negative = FlagSoftWave.sample(2.0D, 2.0D, -10.0D, -2.0D, -1.0D);
        assertTrue(Double.isFinite(negative.z()));
        assertTrue(Double.isFinite(negative.shade()));
    }
}
