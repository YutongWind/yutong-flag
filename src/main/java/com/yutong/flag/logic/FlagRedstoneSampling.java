package com.yutong.flag.logic;

/** Pure signal-combination rules used by the core's per-tick tower sampler. */
public final class FlagRedstoneSampling {
    private FlagRedstoneSampling() { }

    /**
     * The base listens to its own cell and additionally to a source directly below.
     * That bottom input is queried upwards separately because redstone wire never emits
     * a signal in the DOWN direction. Other tower cells keep their ordinary six probes.
     */
    public static int basePower(int regularCellPower, int belowPower) {
        return Math.max(clamp(regularCellPower), clamp(belowPower));
    }

    private static int clamp(int power) {
        return Math.max(0, Math.min(15, power));
    }
}
