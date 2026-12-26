package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FlagViewStateTest {
    private static final UUID ID = UUID.fromString("40f9e9da-78ad-4ed2-bb31-d6b203127520");
    private static final String IMAGE = "0123456789abcdef".repeat(4);
    private static final FlagTransform POSE = new FlagTransform(0.5F, 0.25F, -0.125F, 1.5F,
            25.0F, -12.0F, 8.0F, 2.5F, FlagSymmetry.HORIZONTAL);

    private static FlagViewState state(UUID id, String dimension, String facing, String image,
                                       double anchorY, double targetY, boolean moving, int remainingTicks) {
        return new FlagViewState(id, dimension, 120, 80, -37, image, POSE, facing,
                anchorY, targetY, moving, remainingTicks);
    }

    private static FlagViewState resting() {
        return state(ID, "minecraft:overworld", "east", IMAGE, 82.0D, 82.0D, false, 0);
    }

    @Test
    void acceptsCompleteRestingAndMovingViewsIncludingExtremeWorldPositions() {
        FlagViewState resting = resting();
        FlagViewState moving = state(ID, "namespace:custom_dim/region", "north", IMAGE, 82.0D, 92.0D, true, 200);
        assertTrue(FlagViewState.isValid(resting));
        assertTrue(FlagViewState.isValid(moving));
        assertTrue(FlagViewState.isValid(new FlagViewState(ID, "minecraft:overworld", -30_000_000, -64, 30_000_000,
                "", FlagTransform.IDENTITY, "west", 1.0D, 1.0D, false, 0)));
    }

    @Test
    void rejectsMalformedIdentityDimensionsFacingsImagesAndCoordinates() {
        FlagViewState valid = resting();
        assertFalse(FlagViewState.isValid(null));
        assertFalse(FlagViewState.isValid(state(new UUID(0L, 0L), "minecraft:overworld", "east", IMAGE, 82, 82, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld\n", "east", IMAGE, 82, 82, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "missing_namespace", "east", IMAGE, 82, 82, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "up", IMAGE, 82, 82, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "0".repeat(63), 82, 82, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "A".repeat(64), 82, 82, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "../../config", 82, 82, false, 0)));
        assertFalse(FlagViewState.isValid(new FlagViewState(ID, "minecraft:overworld", Integer.MIN_VALUE, 0, 0,
                "", FlagTransform.IDENTITY, "east", 1, 1, false, 0)));
        assertFalse(FlagViewState.isValid(new FlagViewState(ID, "minecraft:overworld", 0, -30_000_001, 0,
                "", FlagTransform.IDENTITY, "east", 1, 1, false, 0)));
        assertFalse(FlagViewState.isValid(new FlagViewState(ID, "minecraft:overworld", 0, 0, 0,
                "", null, "east", 1, 1, false, 0)));
        assertEquals("minecraft:overworld", valid.dimension());
    }

    @Test
    void rejectsInvalidTransformsAndDoesNotTrustWireFloats() {
        FlagTransform base = POSE;
        List<FlagTransform> invalid = List.of(
                new FlagTransform(Float.NaN, 0, 0, 1, 0, 0, 0, 1, FlagSymmetry.NONE),
                new FlagTransform(0, Float.POSITIVE_INFINITY, 0, 1, 0, 0, 0, 1, FlagSymmetry.NONE),
                new FlagTransform(4097, 0, 0, 1, 0, 0, 0, 1, FlagSymmetry.NONE),
                new FlagTransform(0, 0, -4097, 1, 0, 0, 0, 1, FlagSymmetry.NONE),
                new FlagTransform(0, 0, 0, Float.MIN_VALUE, 0, 0, 0, 1, FlagSymmetry.NONE),
                new FlagTransform(0, 0, 0, 1025, 0, 0, 0, 1, FlagSymmetry.NONE),
                new FlagTransform(0, 0, 0, 1, 0, 0, 0, -0.1F, FlagSymmetry.NONE),
                new FlagTransform(0, 0, 0, 1, 0, 0, 0, 4.1F, FlagSymmetry.NONE),
                new FlagTransform(0, 0, 0, 1, Float.NaN, 0, 0, 1, FlagSymmetry.NONE));
        for (FlagTransform transform : invalid) {
            FlagViewState candidate = new FlagViewState(ID, "minecraft:overworld", 0, 80, 0, "",
                    transform, "east", 82, 82, false, 0);
            assertFalse(FlagViewState.isValid(candidate), transform.toString());
        }
        assertTrue(FlagViewState.isValid(new FlagViewState(ID, "minecraft:overworld", 0, 80, 0, "",
                base, "east", 82, 82, false, 0)));
    }

    @Test
    void rejectsBrokenClockOrMotionInvariants() {
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "", Double.NaN, 82, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "", 82, Double.POSITIVE_INFINITY, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "", 82, 82, true, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "", 82, 92, false, 200)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "", 82, 92, false, 0)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "", 82, 82, false, -1)));
        assertFalse(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "", 82, 82, true, -1)));
        assertTrue(FlagViewState.isValid(state(ID, "minecraft:overworld", "east", "", 82, 82, true, 1)));
    }

    @Test
    void nativeFacingUsesTheSameAxesAsTheEntityRenderer() {
        assertEquals(0.0F, FlagViewState.nativeYawDegrees("east"));
        assertEquals(-90.0F, FlagViewState.nativeYawDegrees("south"));
        assertEquals(180.0F, FlagViewState.nativeYawDegrees("west"));
        assertEquals(90.0F, FlagViewState.nativeYawDegrees("north"));
        assertEquals(0.0F, FlagViewState.nativeYawDegrees("unexpected"));
        assertEquals(0.0F, FlagViewState.nativeYawDegrees(null));
    }

    @Test
    void storeIsIdempotentForDuplicatePacketsAndKeepsDimensionsSeparate() {
        FlagViewStore store = new FlagViewStore();
        FlagViewState overworld = resting();
        UUID netherId = UUID.fromString("193587cc-d154-40b6-9f96-2c51f6bc4d31");
        FlagViewState nether = state(netherId, "minecraft:the_nether", "west", "", 74, 74, false, 0);
        assertFalse(store.upsert(null));
        assertFalse(store.upsert(state(ID, "minecraft:overworld", "invalid", "", 82, 82, false, 0)));
        assertTrue(store.upsert(overworld));
        assertFalse(store.upsert(overworld));
        assertTrue(store.upsert(nether));
        assertEquals(2, store.size());
        assertEquals(List.of(overworld), store.forDimension("minecraft:overworld"));
        assertEquals(List.of(nether), store.forDimension("minecraft:the_nether"));
        assertTrue(store.forDimension("minecraft:the_end").isEmpty());
        assertSame(overworld, store.find(ID));
        assertNull(store.find(null));
    }

    @Test
    void updatesAppearanceAndMotionAtomicallyWhileIgnoringInvalidUpdates() {
        FlagViewStore store = new FlagViewStore();
        FlagViewState appearance = resting();
        store.upsert(appearance);
        FlagViewState moving = state(ID, "minecraft:overworld", "east", IMAGE, 82, 92, true, 200);
        assertTrue(store.upsert(moving));
        assertEquals(1, store.size());
        assertSame(moving, store.find(ID));
        assertFalse(store.upsert(state(ID, "minecraft:overworld", "east", IMAGE, 82, 92, true, 0)));
        assertSame(moving, store.find(ID));
        FlagViewState recoloured = new FlagViewState(ID, "minecraft:overworld", 120, 80, -37, "",
                POSE, "east", 82, 92, true, 200);
        assertTrue(store.upsert(recoloured));
        assertSame(recoloured, store.find(ID));
        assertFalse(store.remove(UUID.randomUUID()));
        assertFalse(store.remove(null));
        assertTrue(store.remove(ID));
        assertNull(store.find(ID));
        assertEquals(0, store.size());
    }

    @Test
    void trackedFlagCanFinishItsPlanAfterLeavingTheEntityTrackingRange() {
        // No entity or level is needed by the render-state calculation: a remote client uses the
        // authoritative anchor/target/remaining plan and its own monotonic clock.
        FlagViewState plan = new FlagViewState(ID, "minecraft:overworld", 25_000_000, 80, -25_000_000,
                IMAGE, POSE, "east", 82, 92, true, 200);
        assertTrue(FlagViewState.isValid(plan));
        long nanosPerTick = 1_000_000_000L / 20;
        for (long elapsed : new long[] {0, 1, 25, 150, 199, 200, 240}) {
            long start = 9_000_000_000_000L;
            long now = start + elapsed * nanosPerTick;
            double elapsedTicks = (now - start) / (double) nanosPerTick;
            double expected = 82.0D + 10.0D * Math.min(1.0D, elapsedTicks / plan.remainingTicks());
            assertEquals(expected, FlagMotion.sampleY(plan.anchorY(), plan.targetY(), plan.remainingTicks(), elapsedTicks), 1.0E-9D);
        }
    }

    @Test
    void clearAndRemovalReturnAnEmptySession() {
        FlagViewStore store = new FlagViewStore();
        store.upsert(resting());
        store.clear();
        assertEquals(0, store.size());
        assertTrue(store.forDimension("minecraft:overworld").isEmpty());
        assertNull(store.find(ID));
    }
}
