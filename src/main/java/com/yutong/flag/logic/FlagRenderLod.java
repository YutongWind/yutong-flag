package com.yutong.flag.logic;

/**
 * Distance-only cloth tessellation tiers. They select actual vertices from the
 * same wave surface, never a different shape: near cloth stays at full fidelity,
 * mid-range uses every other sample, distant cloth every fourth sample and
 * very distant cloth every eighth sample.
 */
public final class FlagRenderLod {
    public static final double FULL_DETAIL_DISTANCE = 20.0D;
    public static final double COARSE_DISTANCE = 48.0D;
    public static final double VERY_COARSE_DISTANCE = 96.0D;

    private FlagRenderLod() { }

    /** @param distanceSquared squared straight-line camera distance to the cloth origin. */
    public static int stepForDistanceSquared(double distanceSquared) {
        if (Double.isNaN(distanceSquared) || distanceSquared < 0.0D) { return 1; }
        if (distanceSquared >= VERY_COARSE_DISTANCE * VERY_COARSE_DISTANCE) { return 8; }
        if (distanceSquared >= COARSE_DISTANCE * COARSE_DISTANCE) { return 4; }
        if (distanceSquared >= FULL_DETAIL_DISTANCE * FULL_DETAIL_DISTANCE) { return 2; }
        return 1;
    }
}
