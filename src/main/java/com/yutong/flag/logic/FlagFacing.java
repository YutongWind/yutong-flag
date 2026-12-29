package com.yutong.flag.logic;

import java.util.Locale;

/** Horizontal pole facing with the same stable 2D ids as Minecraft's four directions. */
public enum FlagFacing {
    SOUTH(0),
    WEST(1),
    NORTH(2),
    EAST(3);

    private final int id;

    FlagFacing(int id) { this.id = id; }

    public int id() { return this.id; }

    public static FlagFacing fromId(int id) {
        for (FlagFacing value : values()) {
            if (value.id == id) { return value; }
        }
        return NORTH;
    }

    public static FlagFacing parse(String text) {
        if (text == null) { return null; }
        try {
            return valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
