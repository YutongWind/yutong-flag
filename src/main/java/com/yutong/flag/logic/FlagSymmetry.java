package com.yutong.flag.logic;

import java.util.Locale;

/**
 * Texture-space mirroring for the cloth. Horizontal flips left/right (the
 * hoist stays on the mast); vertical flips top/bottom. Combining both is a
 * 180-degree roll of the picture without changing the wave direction.
 */
public enum FlagSymmetry {
    NONE(0, false, false),
    HORIZONTAL(1, true, false),
    VERTICAL(2, false, true),
    BOTH(3, true, true);

    private final int id;
    private final boolean mirrorU;
    private final boolean mirrorV;

    FlagSymmetry(int id, boolean mirrorU, boolean mirrorV) {
        this.id = id;
        this.mirrorU = mirrorU;
        this.mirrorV = mirrorV;
    }

    /** Stable wire and NBT id; never use the enum ordinal. */
    public int id() { return this.id; }
    public boolean mirrorsU() { return this.mirrorU; }
    public boolean mirrorsV() { return this.mirrorV; }

    public static FlagSymmetry of(boolean horizontal, boolean vertical) {
        return fromId((horizontal ? 1 : 0) | (vertical ? 2 : 0));
    }

    /** Unknown ids from a future or malformed tag fall back to no mirroring. */
    public static FlagSymmetry fromId(int id) {
        return switch (id) {
            case 0 -> NONE;
            case 1 -> HORIZONTAL;
            case 2 -> VERTICAL;
            case 3 -> BOTH;
            default -> NONE;
        };
    }

    public static FlagSymmetry parse(String text) {
        if (text == null) { return null; }
        try {
            return valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
