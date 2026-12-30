package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Clone height is a vertical offset from the clone's own base, not a live motion plan. */
class FlagMotionStateTest {
    @Test
    void sourceOffsetUsesTheCapturedHeightRelativeToItsOwnDefault() {
        assertEquals(10.0D, FlagMotionState.relativeHeight(76.0D, 66.0D));
        assertEquals(-3.5D, FlagMotionState.relativeHeight(62.5D, 66.0D));
        assertEquals(0.0D, FlagMotionState.relativeHeight(66.0D, 66.0D));
        assertEquals(0.0D, FlagMotionState.relativeHeight(Double.NaN, 66.0D));
        assertEquals(0.0D, FlagMotionState.relativeHeight(76.0D, Double.POSITIVE_INFINITY));
        assertEquals(0.0D, FlagMotionState.relativeHeight(Double.MAX_VALUE, -Double.MAX_VALUE),
                "an overflowing difference must not poison the captured offset");
    }

    @Test
    void cloneIsParkedAtTheSameRelativeLiftAboveItsOwnPole() {
        FlagMotionState raisedClone = FlagMotionState.settledAtOffset(90.0D, 10.0D);
        assertEquals(new FlagMotionState(100.0D, 100.0D, 0.0D, 0, false, 90.0D), raisedClone);
        assertFalse(raisedClone.moving());
        assertEquals(0, raisedClone.ticksRemaining());
        assertEquals(0.0D, raisedClone.speed());
        assertEquals(68.0D, FlagMotionState.settledAtOffset(68.0D, 0.0D).y());
        assertEquals(60.0D, FlagMotionState.settledAtOffset(68.0D, -8.0D).y());
        assertEquals(76.25D, FlagMotionState.settledAtOffset(66.0D, 10.25D).y());
    }

    @Test
    void invalidOrOverflowingOffsetsCannotCreateAClonePose() {
        assertThrows(IllegalArgumentException.class, () -> FlagMotionState.settledAtOffset(Double.NaN, 0.0D));
        assertThrows(IllegalArgumentException.class, () -> FlagMotionState.settledAtOffset(66.0D, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> FlagMotionState.settledAtOffset(66.0D, Double.NEGATIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,
                () -> FlagMotionState.settledAtOffset(Double.MAX_VALUE, Double.MAX_VALUE));
    }
}
