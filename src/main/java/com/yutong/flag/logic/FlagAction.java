package com.yutong.flag.logic;

/** Actions accepted by the server-side flag controller. */
public enum FlagAction {
    MOVE_UP,
    MOVE_DOWN,
    STOP,
    RESET,
    REQUEST_STATE;

    public int id() {
        return ordinal();
    }

    public static FlagAction fromId(int id) {
        FlagAction[] values = values();
        return id >= 0 && id < values.length ? values[id] : null;
    }

    public boolean isMove() {
        return this == MOVE_UP || this == MOVE_DOWN;
    }
}
