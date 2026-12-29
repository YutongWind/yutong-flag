package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure r34 batch/template contracts; no server or client classes are loaded. */
class FlagBatchRegressionTest {
    private static final FlagTransform CURRENT_TRANSFORM =
            new FlagTransform(1.0F, 2.0F, 3.0F, 1.25F, 10.0F, 20.0F, 30.0F, 0.5F, FlagSymmetry.HORIZONTAL);
    private static final FlagConsoleInputs CURRENT_INPUTS = new FlagConsoleInputs(6.0D, 8.0D, false);
    private static final FlagRedstoneRule CURRENT_RULE = new FlagRedstoneRule(
            new FlagRedstoneRule.Edge(FlagRedstoneAction.MOVE_UP, 4.0D, 2.0D), FlagRedstoneRule.Edge.NONE);
    private static final FlagTemplate CURRENT = new FlagTemplate(
            "current-art", CURRENT_TRANSFORM, FlagFacing.EAST, false, CURRENT_RULE, CURRENT_INPUTS);
    private static final FlagTransform SOURCE_TRANSFORM =
            new FlagTransform(-1.0F, 0.5F, -2.0F, 2.0F, 45.0F, -15.0F, 60.0F, 2.0F, FlagSymmetry.BOTH);
    private static final FlagConsoleInputs SOURCE_INPUTS = new FlagConsoleInputs(9.0D, 6.0D, true);
    private static final FlagRedstoneRule SOURCE_RULE = new FlagRedstoneRule(
            FlagRedstoneRule.Edge.NONE, new FlagRedstoneRule.Edge(FlagRedstoneAction.STOP, 12.0D, 9.0D));
    private static final FlagTemplate SOURCE = new FlagTemplate(
            "source-art", SOURCE_TRANSFORM, FlagFacing.WEST, true, SOURCE_RULE, SOURCE_INPUTS);

    @Test
    void templatesAreDetachedSnapshotsWithNoIdentityOrNameComponent() {
        assertEquals(List.of("imageId", "transform", "facing", "visible", "redstoneRule", "motionInputs"),
                Arrays.stream(FlagTemplate.class.getRecordComponents()).map(c -> c.getName()).toList(),
                "a cloned template must not capture UUID, flag name, position, dimension or a live motion plan");
        FlagTemplate changedSource = SOURCE.withImage("changed-after-capture").withVisible(false);
        assertEquals("source-art", SOURCE.imageId(), "with* copies must not mutate the captured source");
        assertEquals(SOURCE_TRANSFORM, SOURCE.transform());
        assertEquals(FlagFacing.WEST, SOURCE.facing());
        assertTrue(SOURCE.visible());
        assertEquals(SOURCE_TRANSFORM, SOURCE.transform());
        assertEquals(SOURCE_RULE, SOURCE.redstoneRule());
        assertEquals(SOURCE_INPUTS, SOURCE.motionInputs());
        assertEquals("current-art", CURRENT.imageId());
        assertEquals(CURRENT_TRANSFORM, CURRENT.transform());
        assertEquals(CURRENT_RULE, CURRENT.redstoneRule(), "different templates must remain independent");
        assertEquals("changed-after-capture", changedSource.imageId());
    }

    @Test
    void singlePurposeOperationsChangeOnlyTheirOwnProperties() {
        FlagTemplate shown = FlagBatchOperation.show().applyTo(CURRENT);
        assertEquals(CURRENT.withVisible(true), shown);
        assertFalse(FlagBatchOperation.hide().applyTo(SOURCE).visible());
        assertEquals(CURRENT.withVisible(false), FlagBatchOperation.hide().applyTo(CURRENT));

        FlagTemplate withImage = FlagBatchOperation.image("new-art").applyTo(CURRENT);
        assertEquals("new-art", withImage.imageId());
        assertTrue(withImage.visible(), "applying a nonempty image reveals a hidden flag");
        assertEquals(CURRENT.transform(), withImage.transform());
        assertEquals(CURRENT.facing(), withImage.facing());
        assertEquals(CURRENT.redstoneRule(), withImage.redstoneRule());
        assertEquals(CURRENT.motionInputs(), withImage.motionInputs());

        FlagTemplate hiddenCleared = FlagBatchOperation.image("").applyTo(CURRENT);
        assertEquals("", hiddenCleared.imageId());
        assertFalse(hiddenCleared.visible(), "clearing art must not reveal a hidden flag");
        assertTrue(FlagBatchOperation.image("").applyTo(SOURCE).visible(),
                "clearing art must not hide a manually shown flag");

        FlagTemplate transformed = FlagBatchOperation.transform(SOURCE_TRANSFORM).applyTo(CURRENT);
        assertEquals(CURRENT.withTransform(SOURCE_TRANSFORM), transformed);
        assertEquals(SOURCE_TRANSFORM, transformed.transform());

        FlagTransform expectedWave = CURRENT_TRANSFORM.withWaveAmplitude(SOURCE_TRANSFORM.waveAmplitude());
        assertEquals(CURRENT.withTransform(expectedWave), FlagBatchOperation.wave(SOURCE_TRANSFORM.waveAmplitude()).applyTo(CURRENT));
        FlagTransform expectedSymmetry = CURRENT_TRANSFORM.withSymmetry(SOURCE_TRANSFORM.symmetry());
        assertEquals(CURRENT.withTransform(expectedSymmetry), FlagBatchOperation.symmetry(SOURCE_TRANSFORM.symmetry()).applyTo(CURRENT));
        assertEquals(CURRENT.withFacing(FlagFacing.WEST), FlagBatchOperation.facing(FlagFacing.WEST).applyTo(CURRENT));
        assertEquals(CURRENT.withMotionInputs(SOURCE_INPUTS), FlagBatchOperation.motionInputs(SOURCE_INPUTS).applyTo(CURRENT));
        assertEquals(CURRENT.withRedstoneRule(SOURCE_RULE), FlagBatchOperation.redstone(SOURCE_RULE).applyTo(CURRENT));
        assertEquals(SOURCE, FlagBatchOperation.template(SOURCE).applyTo(CURRENT));
        assertEquals("current-art", CURRENT.imageId(), "applying any batch operation must never mutate the input template");
        assertEquals(CURRENT_TRANSFORM, CURRENT.transform());
        assertFalse(CURRENT.visible());
    }

    @Test
    void animationCopiesWaveSymmetryAndMotionInputsWithoutChangingPoseOrVisibility() {
        FlagTemplate animated = FlagBatchOperation.animation(SOURCE_TRANSFORM, SOURCE_INPUTS).applyTo(CURRENT);
        FlagTransform expected = new FlagTransform(CURRENT_TRANSFORM.offsetX(), CURRENT_TRANSFORM.offsetY(),
                CURRENT_TRANSFORM.offsetZ(), CURRENT_TRANSFORM.scale(), CURRENT_TRANSFORM.yaw(),
                CURRENT_TRANSFORM.pitch(), CURRENT_TRANSFORM.roll(), SOURCE_TRANSFORM.waveAmplitude(),
                SOURCE_TRANSFORM.symmetry());
        assertEquals(expected, animated.transform());
        assertEquals(SOURCE_INPUTS, animated.motionInputs());
        assertEquals("current-art", animated.imageId());
        assertEquals(FlagFacing.EAST, animated.facing());
        assertFalse(animated.visible());
        assertEquals(CURRENT_RULE, animated.redstoneRule());
        assertTrue(FlagBatchOperation.animation(SOURCE_TRANSFORM, SOURCE_INPUTS).applyTo(SOURCE).visible(),
                "animation alone preserves an already visible flag");
    }

    @Test
    void liveMovementIsNotAPropertyRewrite() {
        for (FlagBatchOperation operation : List.of(FlagBatchOperation.stop(), FlagBatchOperation.reset(),
                FlagBatchOperation.move(true, SOURCE_INPUTS), FlagBatchOperation.move(false, SOURCE_INPUTS))) {
            assertTrue(operation.isMotionAction());
            assertEquals(CURRENT, operation.applyTo(CURRENT), operation.kind().name());
        }
        assertFalse(FlagBatchOperation.template(SOURCE).isMotionAction());
    }

    @Test
    void radiusAndFacingWireIdsRejectInvalidScopesAndRoundTrip() {
        assertEquals(64, FlagBatchRules.DEFAULT_RADIUS);
        assertTrue(FlagBatchRules.validRadius(1));
        assertTrue(FlagBatchRules.validRadius(64));
        assertTrue(FlagBatchRules.validRadius(256));
        assertFalse(FlagBatchRules.validRadius(0));
        assertFalse(FlagBatchRules.validRadius(257));
        assertEquals(4096, FlagBatchRules.radiusSquared(64));
        assertEquals(List.of(FlagFacing.SOUTH, FlagFacing.WEST, FlagFacing.NORTH, FlagFacing.EAST),
                List.of(0, 1, 2, 3).stream().map(FlagFacing::fromId).toList());
        assertEquals(FlagFacing.WEST, FlagFacing.parse(" west "));
        assertNull(FlagFacing.parse("up"));
        assertNull(FlagFacing.parse(null));
        assertEquals(FlagFacing.NORTH, FlagFacing.fromId(255));
    }

    @Test
    void batchMotionInputsMustStillBeWithinTheCurrentMoveLimits() {
        FlagConsoleInputs validDown = new FlagConsoleInputs(12.0D, 2.0D, false);
        assertTrue(FlagBatchRules.validMotionInputs(validDown, false, 128.0D, 0.25D, 60.0D));
        assertTrue(FlagBatchRules.validMotionInputs(FlagConsoleInputs.DEFAULT, true, 128.0D, 0.25D, 60.0D));
        assertFalse(FlagBatchRules.validMotionInputs(new FlagConsoleInputs(-0.1D, 2.0D, true), true, 128.0D, 0.25D, 60.0D));
        assertFalse(FlagBatchRules.validMotionInputs(new FlagConsoleInputs(128.1D, 2.0D, true), true, 128.0D, 0.25D, 60.0D));
        assertFalse(FlagBatchRules.validMotionInputs(new FlagConsoleInputs(2.0D, 0.24D, true), true, 128.0D, 0.25D, 60.0D));
        assertFalse(FlagBatchRules.validMotionInputs(new FlagConsoleInputs(2.0D, 60.1D, true), true, 128.0D, 0.25D, 60.0D));
        assertFalse(FlagBatchRules.validMotionInputs(null, true, 128.0D, 0.25D, 60.0D));
    }

    @Test
    void wrenchStateNormalisesMissingTextAndMotionSnapshotsRejectInvalidValues() {
        WrenchState empty = new WrenchState(64, null, null, null, 0, 0, 0, null, null, 0, 0, 0);
        assertNull(empty.template());
        assertEquals("", empty.sourceName());
        assertEquals("", empty.pendingToken());
        assertEquals(0, empty.pendingCount());
        assertEquals(0, empty.undoCount());
        assertEquals("", empty.noticeKey());
        assertEquals("", empty.noticeArg());

        FlagMotionState stopped = new FlagMotionState(70.5D, 70.5D, 0.0D, 0, false, 68.0D);
        assertEquals(70.5D, stopped.y());
        assertEquals(0, stopped.ticksRemaining());
        assertFalse(stopped.moving());
        assertThrows(IllegalArgumentException.class, () -> new FlagMotionState(Double.NaN, 70.0D, 1.0D, 10, true, 68.0D));
        assertThrows(IllegalArgumentException.class, () -> new FlagMotionState(70.0D, Double.POSITIVE_INFINITY, 1.0D, 10, true, 68.0D));
        assertThrows(IllegalArgumentException.class, () -> new FlagMotionState(70.0D, 75.0D, Double.NaN, 10, true, 68.0D));
        assertThrows(IllegalArgumentException.class, () -> new FlagMotionState(70.0D, 75.0D, 1.0D, -1, true, 68.0D));
        assertThrows(IllegalArgumentException.class, () -> new FlagMotionState(70.0D, 75.0D, 1.0D, 10, true, Double.NEGATIVE_INFINITY));
    }
}
