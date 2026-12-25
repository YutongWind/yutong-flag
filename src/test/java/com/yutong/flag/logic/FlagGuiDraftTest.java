package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagGuiDraftTest {
    @Test
    void newDraftUsesTenSecondDefaultAndStartsFromAuthoritativeAppearance() {
        FlagTransform stored = new FlagTransform(1.25F, -0.5F, 3.0F, 1.5F, 15.0F, -20.0F, 175.0F,
                0.75F, FlagSymmetry.BOTH);
        FlagGuiDraft draft = new FlagGuiDraft(stored);
        assertEquals("5", draft.distance());
        assertEquals("10", draft.duration());
        assertTrue(draft.moveUp());
        assertEquals("1.25", draft.transformField(0));
        assertEquals("1.5", draft.transformField(3));
        assertEquals("175.0", draft.transformField(6));
        assertEquals(FlagWaveDetents.DEFAULT_INDEX, draft.waveDetentIndex(),
                "r10's free-form 0.75 maps to the nearest notch (equal distance rounds stronger)");
        assertEquals(1.0F, draft.waveAmplitude());
        assertTrue(draft.mirrorsHorizontal());
        assertTrue(draft.mirrorsVertical());
        assertEquals(new FlagTransform(1.25F, -0.5F, 3.0F, 1.5F, 15.0F, -20.0F, 175.0F,
                1.0F, FlagSymmetry.BOTH), draft.parseTransform());

        FlagGuiDraft fallback = new FlagGuiDraft(null);
        assertEquals(2, fallback.waveDetentIndex());
        assertEquals(1.0F, fallback.waveAmplitude());
        assertEquals(FlagTransform.IDENTITY, fallback.parseTransform());
    }

    @Test
    void rawTextAndAllChoicesSurviveAsStagedStateWithoutBeingParsedOrNormalized() {
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY);
        draft.setDistance("12.50");
        draft.setDuration("7");
        draft.setMoveUp(false);
        for (int i = 0; i < FlagGuiDraft.TRANSFORM_FIELD_COUNT; i++) {
            draft.setTransformField(i, "  entry-" + i + " ");
        }
        draft.toggleMirrorHorizontal();
        draft.setWaveDetentIndex(3);
        draft.setPreviewGallery(true);

        // A draft is intentionally allowed to contain half-typed or out-of-range values.
        assertEquals("12.50", draft.distance());
        assertEquals("7", draft.duration());
        assertFalse(draft.moveUp());
        assertEquals("  entry-3 ", draft.transformField(3));
        assertEquals(3, draft.waveDetentIndex());
        assertEquals(2.0F, draft.waveAmplitude());
        assertTrue(draft.mirrorsHorizontal());
        assertFalse(draft.mirrorsVertical());
        assertTrue(draft.previewGallery());
        assertNull(draft.parseTransform());
        assertEquals(2.0F, draft.parseWaveAmplitude());

        draft.setTransformField(3, "1.75");
        draft.setMoveUp(true);
        draft.toggleMirrorVertical();
        assertTrue(draft.moveUp());
        assertTrue(draft.mirrorsVertical());
        assertEquals("1.75", draft.transformField(3));
    }

    @Test
    void transformParserBuildsCanonicalRecordIncludingAmplitudeAndMirrors() {
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY);
        String[] values = {" -2.5 ", "1", "+0.25", "1.5", "-90", "360", "15.5"};
        for (int i = 0; i < values.length; i++) {
            draft.setTransformField(i, values[i]);
        }
        draft.toggleMirrorVertical();
        draft.setWaveDetentIndex(3);
        FlagTransform parsed = draft.parseTransform();
        assertNotNull(parsed);
        assertEquals(-2.5F, parsed.offsetX());
        assertEquals(1.0F, parsed.offsetY());
        assertEquals(0.25F, parsed.offsetZ());
        assertEquals(1.5F, parsed.scale());
        assertEquals(-90.0F, parsed.yaw());
        assertEquals(360.0F, parsed.pitch());
        assertEquals(15.5F, parsed.roll());
        assertEquals(2.0F, parsed.waveAmplitude());
        assertSame(FlagSymmetry.VERTICAL, parsed.symmetry());

        Float alone = null;
        draft.setTransformField(0, "not a number");
        alone = draft.parseWaveAmplitude();
        assertNotNull(alone, "the dedicated amplitude action must not depend on other draft fields");
        assertEquals(2.0F, alone);
        draft.setWaveDetentIndex(0);
        assertEquals(0.0F, draft.parseWaveAmplitude());
    }

    @Test
    void eachInvalidTransformFieldRejectsSubmissionWithoutChangingTheSelectedNotch() {
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY);
        for (int field = 0; field < FlagGuiDraft.TRANSFORM_FIELD_COUNT; field++) {
            FlagGuiDraft baseline = new FlagGuiDraft(FlagTransform.IDENTITY);
            for (String invalid : new String[]{"", " ", "-", ".", "NaN", "Infinity", "1e999", "null"}) {
                draft = new FlagGuiDraft(FlagTransform.IDENTITY);
                draft.setTransformField(field, invalid);
                assertNull(draft.parseTransform(), "field " + field + " must reject " + invalid);
            }
            assertEquals(FlagTransform.IDENTITY, baseline.parseTransform());
        }
        FlagGuiDraft independent = new FlagGuiDraft(FlagTransform.IDENTITY);
        independent.setWaveDetentIndex(0);
        independent.setTransformField(0, "not a number");
        assertEquals(0.0F, independent.parseWaveAmplitude());
        independent.setWaveDetentIndex(99);
        assertEquals(3, independent.waveDetentIndex());
        independent.setWaveDetentIndex(-99);
        assertEquals(0, independent.waveDetentIndex());
    }

    @Test
    void reopenedDraftKeepsTheSliderSelectionAndInvalidLegacyValuesFallBackToStandard() {
        FlagGuiDraft draft = new FlagGuiDraft(new FlagTransform(0, 0, 0, 1, 0, 0, 0, 0.5F, FlagSymmetry.NONE));
        assertEquals(1, draft.waveDetentIndex());
        draft.setWaveDetentIndex(3);
        // A server snapshot may contain another amplitude; it never writes this staged notch.
        FlagTransform authoritative = new FlagTransform(1, 2, 3, 2, 30, 40, 50, 0.0F, FlagSymmetry.BOTH);
        assertNotNull(authoritative);
        assertEquals(3, draft.waveDetentIndex());
        assertEquals(2.0F, draft.parseTransform().waveAmplitude());

        assertEquals(2, new FlagGuiDraft(new FlagTransform(0, 0, 0, 1, 0, 0, 0, Float.NaN, null))
                .waveDetentIndex());
        assertEquals(2, new FlagGuiDraft(new FlagTransform(0, 0, 0, 1, 0, 0, 0, Float.POSITIVE_INFINITY, null))
                .waveDetentIndex());
    }

    @Test
    void gallerySelectionFollowsImageIdAcrossInsertionsReorderingAndExtension() {
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY);
        draft.updateGallery(List.of("A", "B", "C"));
        assertEquals("A", draft.selectedGalleryId(), "the first available image is selected initially");
        assertFalse(draft.previewGallery(), "initial selection previews the authoritative image, not a staged change");

        draft.cycleGallery(List.of("A", "B", "C"));
        assertEquals("B", draft.selectedGalleryId());
        assertTrue(draft.previewGallery());

        // Uploads add a new head; a deleted neighbour shifts every index. Identity B remains selected.
        draft.updateGallery(List.of("NEW", "C", "B", "A"));
        assertEquals("B", draft.selectedGalleryId());
        assertTrue(draft.previewGallery());
        draft.cycleGallery(List.of("NEW", "C", "B", "A"));
        assertEquals("A", draft.selectedGalleryId());

        draft.updateGallery(List.of("NEW", "C", "B", "A", "TAIL"));
        assertEquals("A", draft.selectedGalleryId());
        assertEquals(3, List.of("NEW", "C", "B", "A", "TAIL").indexOf(draft.selectedGalleryId()));
    }

    @Test
    void missingOrEmptyGalleryFallsBackSafelyAndCycleAlwaysPreviewsTheNewId() {
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY);
        draft.updateGallery(List.of());
        assertEquals("", draft.selectedGalleryId());
        assertFalse(draft.previewGallery());
        draft.cycleGallery(List.of());
        assertEquals("", draft.selectedGalleryId());
        draft.updateGallery(null);
        assertEquals("", draft.selectedGalleryId());

        draft.updateGallery(List.of("A", "B"));
        assertEquals("A", draft.selectedGalleryId());
        draft.cycleGallery(List.of("A", "B"));
        draft.updateGallery(List.of("A", "B"));
        assertEquals("B", draft.selectedGalleryId());
        assertTrue(draft.previewGallery());
        draft.updateGallery(List.of("A", "OTHER"));
        assertEquals("A", draft.selectedGalleryId(), "a vanished selection falls back to the first id");
        assertFalse(draft.previewGallery(), "fallback must not masquerade as the operator's staged choice");

        draft.updateGallery(List.of("C"));
        draft.cycleGallery(List.of("C"));
        assertEquals("C", draft.selectedGalleryId());
        assertTrue(draft.previewGallery());
        draft.updateGallery(List.of());
        assertEquals("", draft.selectedGalleryId());
        assertFalse(draft.previewGallery());
    }
}
