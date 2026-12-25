package com.yutong.flag.logic;

import java.util.List;

/**
 * Minecraft-independent grammar for one flag tower. The world reader walks from the
 * base upward and stops at the first cell that is not a plain pole segment.
 */
public final class StructureShape {
    public enum Role { BASE, SPECIAL, POLE, TOP, OTHER }

    private StructureShape() { }

    /**
     * The observed sequence starts at the block below the special pole and ends at
     * the first non-pole cell above it. A valid tower has no gaps and no foreign cells.
     */
    public static boolean isValid(List<Role> bottomToTop) {
        if (bottomToTop == null || bottomToTop.size() < 4) {
            return false;
        }
        if (bottomToTop.get(0) != Role.BASE || bottomToTop.get(1) != Role.SPECIAL) {
            return false;
        }
        for (int i = 2; i < bottomToTop.size() - 1; i++) {
            if (bottomToTop.get(i) != Role.POLE) {
                return false;
            }
        }
        return bottomToTop.get(bottomToTop.size() - 1) == Role.TOP;
    }
}
