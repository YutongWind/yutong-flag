package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FlagConsoleSynchronizationTest {
    @Test
    void consoleInputsPersistDefaultsAndReplaceNonFiniteNumbers() {
        assertEquals(5.0D, FlagConsoleInputs.DEFAULT.distance());
        assertEquals(10.0D, FlagConsoleInputs.DEFAULT.duration());
        assertTrue(FlagConsoleInputs.DEFAULT.up());
        FlagConsoleInputs repaired = new FlagConsoleInputs(Double.NaN, Double.POSITIVE_INFINITY, false);
        assertEquals(FlagConsoleInputs.DEFAULT.distance(), repaired.distance());
        assertEquals(FlagConsoleInputs.DEFAULT.duration(), repaired.duration());
        assertFalse(repaired.up());
        FlagConsoleInputs valid = new FlagConsoleInputs(3.25D, 4.5D, true);
        assertEquals(new FlagConsoleInputs(3.25D, 4.5D, true), valid);
        assertNotEquals(FlagConsoleInputs.DEFAULT, valid);
    }

    @Test
    void baseConsidersBottomInputWithoutLosingItsOtherFiveSides() {
        assertEquals(15, FlagRedstoneSampling.basePower(0, 15));
        assertEquals(13, FlagRedstoneSampling.basePower(13, 12));
        assertEquals(9, FlagRedstoneSampling.basePower(9, 8));
        assertEquals(0, FlagRedstoneSampling.basePower(0, 0));
        assertEquals(15, FlagRedstoneSampling.basePower(99, 9));
        assertEquals(0, FlagRedstoneSampling.basePower(-4, -2));
    }

    @Test
    void committedTransformUpdatesOnlyChangedFieldsAndPreservesOtherRawInput() {
        FlagTransform before = FlagTransform.IDENTITY;
        FlagTransform after = new FlagTransform(1.5F, 0.0F, 0.0F, 2.0F, 90.0F, 0.0F, 0.0F,
                2.0F, FlagSymmetry.HORIZONTAL);
        FlagGuiDraft draft = new FlagGuiDraft(before, FlagRedstoneRule.NONE);
        draft.setTransformField(0, "99");       // committed X changes: this is replaced.
        draft.setTransformField(1, "3.");       // committed Y is unchanged: keep partial local input.
        draft.setTransformField(2, "-0.25");    // committed Z is unchanged: keep unsaved edit.
        draft.setTransformField(5, "7.");       // committed pitch is unchanged: keep partial local input.
        draft.cycleGallery(List.of("a", "b"));
        assertTrue(draft.previewGallery());

        assertTrue(draft.adoptCommittedTransform(before, after));
        assertEquals("1.5", draft.transformField(0));
        assertEquals("3.", draft.transformField(1));
        assertEquals("-0.25", draft.transformField(2));
        assertEquals("2.0", draft.transformField(3));
        assertEquals("90.0", draft.transformField(4));
        assertEquals("7.", draft.transformField(5));
        assertEquals("0.0", draft.transformField(6));
        assertEquals(3, draft.waveDetentIndex(), "2.0 is the strong fixed notch");
        assertTrue(draft.mirrorsHorizontal());
        assertFalse(draft.mirrorsVertical());
        assertFalse(draft.previewGallery(), "an authoritative appearance replaces an unsaved gallery preview");
        assertFalse(draft.adoptCommittedTransform(after, after));
    }

    @Test
    void committedRedstoneAdoptsEachEdgeIndependentlyAndKeepsOtherStagedEdge() {
        FlagRedstoneRule initial = new FlagRedstoneRule(
                new FlagRedstoneRule.Edge(FlagRedstoneAction.MOVE_UP, 5.0D, 2.5D), FlagRedstoneRule.Edge.NONE);
        FlagRedstoneRule first = new FlagRedstoneRule(
                new FlagRedstoneRule.Edge(FlagRedstoneAction.MOVE_DOWN, 7.0D, 3.0D), FlagRedstoneRule.Edge.NONE);
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY, initial);
        draft.setRisingDistance("0.125");
        draft.setFallingDistance("8.25");
        draft.setFallingDuration("3");
        draft.cycleFallingAction();
        assertEquals(FlagRedstoneAction.MOVE_UP.ordinal(), draft.fallingAction());

        assertTrue(draft.adoptCommittedRedstone(initial, first));
        assertEquals(FlagRedstoneAction.MOVE_DOWN.ordinal(), draft.risingAction());
        assertEquals("7", draft.risingDistance());
        assertEquals("3", draft.risingDuration());
        assertEquals(FlagRedstoneAction.MOVE_UP.ordinal(), draft.fallingAction(), "untouched edge stays staged");
        assertEquals("8.25", draft.fallingDistance());
        assertEquals("3", draft.fallingDuration());

        FlagRedstoneRule second = new FlagRedstoneRule(first.rising(),
                new FlagRedstoneRule.Edge(FlagRedstoneAction.STOP, 42.0D, 9.0D));
        draft.setRisingDistance("."); // invalid unsaved text on the edge which is not committed this time.
        assertTrue(draft.adoptCommittedRedstone(first, second));
        assertEquals(FlagRedstoneAction.STOP.ordinal(), draft.fallingAction());
        assertEquals("0", draft.fallingDistance());
        assertEquals("0", draft.fallingDuration());
        assertEquals(".", draft.risingDistance(), "server never regenerates the other staged edge");
        assertFalse(draft.adoptCommittedRedstone(second, second));
    }

    @Test
    void committedMotionInputsUpdateOnlyTheFieldsWhichActuallyChanged() {
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY);
        draft.setDistance("99");
        draft.setDuration("12.");
        draft.setMoveUp(false);
        FlagConsoleInputs first = new FlagConsoleInputs(6.0D, 10.0D, true);
        assertTrue(draft.adoptCommittedInputs(FlagConsoleInputs.DEFAULT, first));
        assertEquals("6", draft.distance());
        assertEquals("12.", draft.duration());
        assertFalse(draft.moveUp());

        draft.setDistance("77");
        FlagConsoleInputs second = new FlagConsoleInputs(6.0D, 8.5D, false);
        assertTrue(draft.adoptCommittedInputs(first, second));
        assertEquals("77", draft.distance());
        assertEquals("8.5", draft.duration());
        assertFalse(draft.moveUp());
        assertFalse(draft.adoptCommittedInputs(second, second));
    }

    @Test
    void committedImageReplacesGalleryPreviewButStaysInsideTheSameIdSelection() {
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY);
        draft.updateGallery(List.of("old-a", "old-b"));
        draft.cycleGallery(List.of("old-a", "old-b"));
        assertEquals("old-b", draft.selectedGalleryId());
        assertTrue(draft.previewGallery());
        assertTrue(draft.adoptCommittedImage("uploaded-c"));
        assertEquals("uploaded-c", draft.selectedGalleryId());
        assertFalse(draft.previewGallery());
        assertFalse(draft.adoptCommittedImage("uploaded-c"));
        draft.setPreviewGallery(true);
        assertTrue(draft.adoptCommittedImage("uploaded-c"), "clears preview even when the staged id was already the committed id");
        assertTrue(draft.adoptCommittedImage(""));
        assertEquals("", draft.selectedGalleryId());
        assertFalse(draft.previewGallery());
    }
}
