package com.yutong.flag.logic;

import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * The renderable snapshot of one active flag, independent of the vanilla
 * entity tracker. All lengths are in world blocks; the pose and cloth geometry
 * still belong to the client renderer. This type is deliberately free of
 * Minecraft classes so wire validation and interpolation can be unit tested.
 */
public record FlagViewState(UUID flagId, String dimension, int poleX, int poleY, int poleZ,
                            String imageId, FlagTransform transform, String facing,
                            double anchorY, double targetY, boolean moving, int remainingTicks) {
    private static final Pattern IMAGE_ID = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern DIMENSION = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Set<String> FACINGS = Set.of("north", "south", "west", "east");
    private static final int MAX_WORLD_COORDINATE = 30_000_000;
    private static final double MAX_ENTITY_Y = 1_000_000_000.0D;

    public static boolean isValid(FlagViewState value) {
        if (value == null || value.flagId() == null || value.dimension() == null || value.imageId() == null
                || value.transform() == null || value.facing() == null) { return false; }
        if (value.flagId().equals(new UUID(0L, 0L)) || value.dimension().length() > 256
                || !DIMENSION.matcher(value.dimension()).matches()) { return false; }
        if (Math.abs((long) value.poleX()) > MAX_WORLD_COORDINATE
                || Math.abs((long) value.poleY()) > MAX_WORLD_COORDINATE
                || Math.abs((long) value.poleZ()) > MAX_WORLD_COORDINATE) { return false; }
        if (!value.imageId().isEmpty() && !IMAGE_ID.matcher(value.imageId()).matches()) { return false; }
        if (!FACINGS.contains(value.facing())) { return false; }
        FlagTransform t = value.transform();
        if (!finite(t.offsetX()) || !finite(t.offsetY()) || !finite(t.offsetZ())
                || !finite(t.scale()) || !finite(t.yaw()) || !finite(t.pitch()) || !finite(t.roll())
                || !finite(t.waveAmplitude())) { return false; }
        if (Math.abs(t.offsetX()) > 4096.0D || Math.abs(t.offsetY()) > 4096.0D || Math.abs(t.offsetZ()) > 4096.0D
                || t.scale() < 0.001D || t.scale() > 1024.0D || t.waveAmplitude() < 0.0D || t.waveAmplitude() > 4.0D
                || Math.abs(t.yaw()) > 1_000_000.0D || Math.abs(t.pitch()) > 1_000_000.0D
                || Math.abs(t.roll()) > 1_000_000.0D) { return false; }
        if (!validY(value.anchorY()) || !validY(value.targetY()) || value.remainingTicks() < 0) { return false; }
        if (value.moving()) { return value.remainingTicks() > 0; }
        return value.remainingTicks() == 0 && Double.compare(value.anchorY(), value.targetY()) == 0;
    }

    private static boolean finite(float value) { return Float.isFinite(value); }

    private static boolean validY(double value) { return Double.isFinite(value) && Math.abs(value) <= MAX_ENTITY_Y; }

    /** Mast-local +X turned toward the core's saved horizontal facing. */
    public static float nativeYawDegrees(String facing) {
        if (facing == null) { return 0.0F; }
        return switch (facing) {
            case "east" -> 0.0F;
            case "south" -> -90.0F;
            case "west" -> 180.0F;
            case "north" -> 90.0F;
            default -> 0.0F;
        };
    }
}
