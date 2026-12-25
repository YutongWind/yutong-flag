package com.yutong.flag.logic;

/** Machine-readable result shared by the executor and the GUI protocol. */
public enum RequestResult {
    OK,
    INVALID_PLAYER,
    RATE_LIMITED,
    NO_PERMISSION,
    TOO_FAR,
    WRONG_BLOCK,
    NO_BLOCK_ENTITY,
    NOT_ACTIVATED,
    NO_ENTITY,
    INVALID_PARAMS,
    GUI_DISABLED;

    public static RequestResult fromId(int id) {
        RequestResult[] values = values();
        return id >= 0 && id < values.length ? values[id] : null;
    }
}
