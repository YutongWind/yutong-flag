package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagSymmetryAndTransformTest {
    @Test
    void symmetryFlagsRoundTripEveryCombinationWithStableWireIds() {
        EnumSet<FlagSymmetry> seen = EnumSet.noneOf(FlagSymmetry.class);
        for (FlagSymmetry symmetry : FlagSymmetry.values()) {
            assertTrue(seen.add(symmetry));
            assertEquals(symmetry, FlagSymmetry.fromId(symmetry.id()));
            assertEquals(symmetry.mirrorsU(), symmetry == FlagSymmetry.HORIZONTAL || symmetry == FlagSymmetry.BOTH);
            assertEquals(symmetry.mirrorsV(), symmetry == FlagSymmetry.VERTICAL || symmetry == FlagSymmetry.BOTH);
        }
        assertEquals(4, seen.size());
        for (int id = 0; id < 4; id++) {
            assertEquals(id, FlagSymmetry.fromId(id).id());
        }
        for (int id : new int[]{-1, -99, 4, 5, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            assertSame(FlagSymmetry.NONE, FlagSymmetry.fromId(id));
        }
    }

    @Test
    void composingSymmetryUsesExactlyTwoIndependentMirrors() {
        for (boolean horizontal : new boolean[]{false, true}) {
            for (boolean vertical : new boolean[]{false, true}) {
                FlagSymmetry symmetry = FlagSymmetry.of(horizontal, vertical);
                assertEquals(horizontal, symmetry.mirrorsU());
                assertEquals(vertical, symmetry.mirrorsV());
                assertSame(symmetry, FlagSymmetry.fromId(symmetry.id()));
            }
        }
        assertSame(FlagSymmetry.HORIZONTAL, FlagSymmetry.of(true, false));
        assertSame(FlagSymmetry.VERTICAL, FlagSymmetry.of(false, true));
        assertSame(FlagSymmetry.BOTH, FlagSymmetry.of(true, true));
        assertSame(FlagSymmetry.NONE, FlagSymmetry.of(false, false));
    }

    @Test
    void commandParserAcceptsOnlyKnownModesAndNeverGuesses() {
        assertSame(FlagSymmetry.NONE, FlagSymmetry.parse("none"));
        assertSame(FlagSymmetry.HORIZONTAL, FlagSymmetry.parse("  horizontal\n"));
        assertSame(FlagSymmetry.VERTICAL, FlagSymmetry.parse("VeRtIcAl"));
        assertSame(FlagSymmetry.BOTH, FlagSymmetry.parse("both"));
        for (String bad : new String[]{null, "", "flip", "u", "horizontal,vertical", "none;both"}) {
            assertNull(FlagSymmetry.parse(bad));
        }
    }

    @Test
    void symmetryTravelsThroughTransformCopiesWithoutTouchingOffsetScaleOrAngles() {
        FlagTransform original = new FlagTransform(1.25F, -0.5F, 3.0F, 2.5F, 35.0F, -20.0F, 175.0F);
        assertSame(FlagSymmetry.NONE, original.symmetry());
        assertFalse(original.symmetry().mirrorsU());
        assertFalse(original.symmetry().mirrorsV());

        for (FlagSymmetry symmetry : FlagSymmetry.values()) {
            FlagTransform changed = original.withSymmetry(symmetry);
            assertSame(symmetry, changed.symmetry());
            assertEquals(original.offsetX(), changed.offsetX());
            assertEquals(original.offsetY(), changed.offsetY());
            assertEquals(original.offsetZ(), changed.offsetZ());
            assertEquals(original.scale(), changed.scale());
            assertEquals(original.yaw(), changed.yaw());
            assertEquals(original.pitch(), changed.pitch());
            assertEquals(original.roll(), changed.roll());
            assertEquals(symmetry, new FlagTransform(original.offsetX(), original.offsetY(), original.offsetZ(),
                    original.scale(), original.yaw(), original.pitch(), original.roll(), symmetry).symmetry());
            // Old callers that omit the new component must remain identity-mirrored, not inherit stale state.
            assertSame(FlagSymmetry.NONE, original.withSymmetry(symmetry).withSymmetry(null).symmetry());
        }
        assertSame(FlagSymmetry.NONE, original.withSymmetry(null).symmetry());
    }

    @Test
    void flutterAmplitudeHasAnIndependentIdentityDefaultAndCopyOperation() {
        FlagTransform legacy = new FlagTransform(1, 2, 3, 1.5F, 4, 5, 6, FlagSymmetry.BOTH);
        assertEquals(FlagTransform.DEFAULT_WAVE_AMPLITUDE, legacy.waveAmplitude());
        assertEquals(FlagTransform.DEFAULT_WAVE_AMPLITUDE, FlagTransform.IDENTITY.waveAmplitude());
        FlagTransform custom = legacy.withWaveAmplitude(1.75F);
        assertEquals(1.75F, custom.waveAmplitude());
        assertEquals(legacy.offsetX(), custom.offsetX());
        assertEquals(legacy.offsetY(), custom.offsetY());
        assertEquals(legacy.offsetZ(), custom.offsetZ());
        assertEquals(legacy.scale(), custom.scale());
        assertEquals(legacy.yaw(), custom.yaw());
        assertEquals(legacy.pitch(), custom.pitch());
        assertEquals(legacy.roll(), custom.roll());
        assertSame(FlagSymmetry.BOTH, custom.symmetry());

        FlagTransform mirrored = custom.withSymmetry(FlagSymmetry.VERTICAL);
        assertEquals(1.75F, mirrored.waveAmplitude(), "a mirror toggle must not reset flutter strength");
        assertSame(FlagSymmetry.VERTICAL, mirrored.symmetry());
        assertEquals(custom, custom.withWaveAmplitude(1.75F));
        FlagTransform canCurl = new FlagTransform(0, 0, 0, 1, 0, 0, 0, 2.0F, FlagSymmetry.HORIZONTAL);
        assertEquals(2.0F, canCurl.waveAmplitude());
        assertSame(FlagSymmetry.HORIZONTAL, canCurl.symmetry());
    }
}
