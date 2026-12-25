package com.yutong.flag.logic;

/** Machine-readable result shared by every request path and the GUI protocol. */
public enum RequestResult {
    OK, INVALID_PLAYER, RATE_LIMITED, NO_PERMISSION, TOO_FAR, WRONG_BLOCK,
    NO_BLOCK_ENTITY, NOT_ACTIVATED, NO_ENTITY, INVALID_PARAMS, GUI_DISABLED,
    STRUCTURE_INVALID, UNKNOWN_FLAG, NOT_LOADED, NAME_TAKEN, IMAGE_INVALID, IMAGE_TOO_LARGE, GALLERY_FULL;

    public static RequestResult fromId(int id) {
        RequestResult[] values = values();
        return id >= 0 && id < values.length ? values[id] : null;
    }
}
