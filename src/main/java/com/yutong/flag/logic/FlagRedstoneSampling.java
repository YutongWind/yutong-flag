package com.yutong.flag.logic;

/**
 * Pure redstone arithmetic for a core's optional input link to its base.
 * Spatial sampling stays in the block entity; these inputs are already read
 * from the world. Keeping the clamping here also protects the edge detector
 * from malformed negative or out-of-range values.
 */
public final class FlagRedstoneSampling {
    private FlagRedstoneSampling() {
    }

    /**
     * A base listens to its own six sides, plus the block directly below it
     * through that block's upward output. The extra reading is required because
     * vanilla dust does not emit downward into the solid block it rests on.
     */
    public static int basePower(int regularCellPower, int belowPower) {
        return Math.max(clamp(regularCellPower), clamp(belowPower));
    }

    /**
     * The core and its directly adjacent receiving base form one logical OR
     * input. Sharing this value means one rule edge detector sees both entries.
     */
    public static int linkedPower(int corePower, int linkedBasePower) {
        return Math.max(clamp(corePower), clamp(linkedBasePower));
    }

    private static int clamp(int power) {
        return Math.max(0, Math.min(15, power));
    }
}
