package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FlagRenderBudgetTest {
    @Test
    void serverLimitOverridesTheLocalValueUntilTheSessionIsCleared() {
        FlagRenderPolicy policy = new FlagRenderPolicy();
        assertFalse(policy.hasServerLimit());
        assertEquals(32, policy.effectiveDistance(32), "offline fallback is the bounded local file");

        assertTrue(policy.acceptServerLimit(128));
        assertTrue(policy.hasServerLimit());
        assertEquals(128, policy.effectiveDistance(32), "server 128 is not clamped to client 32/72");
        assertEquals(128, policy.effectiveDistance(1024));

        assertTrue(policy.acceptServerLimit(0));
        assertEquals(0, policy.effectiveDistance(128), "server can disable the distant pass for its clients");

        policy.clearServerLimit();
        assertFalse(policy.hasServerLimit());
        assertEquals(32, policy.effectiveDistance(32));
    }

    @Test
    void invalidServerValuesAreIgnoredAndOfflineFallbackIsBounded() {
        FlagRenderPolicy policy = new FlagRenderPolicy();
        int[] invalid = {-1, -1024, 1025, Integer.MIN_VALUE, Integer.MAX_VALUE};
        for (int value : invalid) {
            assertFalse(FlagRenderPolicy.isValidLimit(value));
            assertFalse(policy.acceptServerLimit(value));
            assertFalse(policy.hasServerLimit());
        }
        assertTrue(policy.acceptServerLimit(128));
        assertFalse(policy.acceptServerLimit(1025));
        assertEquals(128, policy.effectiveDistance(32), "an invalid packet must not replace a valid server limit");
        policy.clearServerLimit();
        assertEquals(0, policy.effectiveDistance(-5));
        assertEquals(1024, policy.effectiveDistance(99999));
    }

    @Test
    void distanceTiersKeepFullDetailNearbyAndReduceDistantSamples() {
        assertEquals(1, FlagRenderLod.stepForDistanceSquared(0.0D));
        assertEquals(1, FlagRenderLod.stepForDistanceSquared(Math.nextDown(20.0D * 20.0D)));
        assertEquals(2, FlagRenderLod.stepForDistanceSquared(20.0D * 20.0D));
        assertEquals(2, FlagRenderLod.stepForDistanceSquared(Math.nextDown(48.0D * 48.0D)));
        assertEquals(4, FlagRenderLod.stepForDistanceSquared(48.0D * 48.0D));
        assertEquals(8, FlagRenderLod.stepForDistanceSquared(128.0D * 128.0D));
        assertEquals(4, FlagRenderLod.stepForDistanceSquared(Math.nextDown(96.0D * 96.0D)));
        assertEquals(8, FlagRenderLod.stepForDistanceSquared(96.0D * 96.0D));
        assertEquals(8, FlagRenderLod.stepForDistanceSquared(512.0D * 512.0D));
        assertEquals(8, FlagRenderLod.stepForDistanceSquared(Double.POSITIVE_INFINITY));
        assertEquals(1, FlagRenderLod.stepForDistanceSquared(Double.NaN));
        assertEquals(1, FlagRenderLod.stepForDistanceSquared(-1.0D));
    }

    @Test
    void samplingTiersContainExactlyTheNestedGridVerticesAndQuads() {
        int[][] expected = {{1, 33, 25, 825, 768}, {2, 17, 13, 221, 192}, {4, 9, 7, 63, 48}, {8, 5, 4, 20, 12}};
        for (int[] tier : expected) {
            int step = tier[0];
            assertEquals(tier[1], FlagSoftWave.sampledColumns(step));
            assertEquals(tier[2], FlagSoftWave.sampledRows(step));
            assertEquals(tier[3], FlagSoftWave.vertexCount(step));
            int quads = (FlagSoftWave.sampledColumns(step) - 1) * (FlagSoftWave.sampledRows(step) - 1);
            assertEquals(tier[4], quads);
        }
        assertEquals(1, FlagSoftWave.gridStep(0));
        assertEquals(1, FlagSoftWave.gridStep(-2));
        assertEquals(1, FlagSoftWave.gridStep(3));
        assertEquals(2, FlagSoftWave.gridStep(2));
        assertEquals(4, FlagSoftWave.gridStep(4));
        assertEquals(8, FlagSoftWave.gridStep(8));
        assertEquals(1, FlagSoftWave.gridStep(16));
    }

    @Test
    void reducedMeshesRetainTheExactFullQualitySamplesAtTheirVertices() {
        double width = 1.8D, height = 1.5D, time = 1.234D, amplitude = 1.25D;
        float[] full = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];
        FlagSoftWave.fillGrid(width, height, time, amplitude, full);
        for (int step : new int[]{2, 4, 8}) {
            float[] sampled = new float[FlagSoftWave.vertexCount(step) * FlagSoftWave.STRIDE];
            FlagSoftWave.fillGrid(width, height, time, amplitude, step, sampled);
            int offset = 0;
            for (int row = 0; row <= FlagSoftWave.ROWS; row += step) {
                for (int col = 0; col <= FlagSoftWave.COLUMNS; col += step) {
                    int original = (row * (FlagSoftWave.COLUMNS + 1) + col) * FlagSoftWave.STRIDE;
                    for (int component = 0; component < FlagSoftWave.STRIDE; component++) {
                        assertEquals(full[original + component], sampled[offset++], 1.0E-6F,
                                "position, normal and brightness must be sampled from the full surface");
                    }
                }
            }
            assertEquals(sampled.length, offset);
        }
    }

    @Test
    void reducedMeshesStillRequireOnlyTheirOwnCompactBuffer() {
        int step = 4;
        float[] compact = new float[FlagSoftWave.vertexCount(step) * FlagSoftWave.STRIDE];
        FlagSoftWave.fillGrid(1.5D, 1.5D, 2.5D, 1.0D, step, compact);
        for (float value : compact) { assertTrue(Float.isFinite(value)); }
        assertThrows(IllegalArgumentException.class,
                () -> FlagSoftWave.fillGrid(1.5D, 1.5D, 2.5D, 1.0D, step, new float[compact.length - 1]));
    }
}
