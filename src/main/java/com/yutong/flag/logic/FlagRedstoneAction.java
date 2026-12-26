package com.yutong.flag.logic;

/** The four outcomes a redstone edge may request. NONE deliberately leaves the current motion alone. */
public enum FlagRedstoneAction {
    NONE, MOVE_UP, MOVE_DOWN, STOP;

    public boolean isMotion() { return this == MOVE_UP || this == MOVE_DOWN || this == STOP; }
    public boolean needsPlan() { return this == MOVE_UP || this == MOVE_DOWN; }

    public static FlagRedstoneAction fromId(int id) {
        FlagRedstoneAction[] values = values();
        return id >= 0 && id < values.length ? values[id] : NONE;
    }
}
