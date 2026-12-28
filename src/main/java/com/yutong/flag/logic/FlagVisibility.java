package com.yutong.flag.logic;

/** Visibility transitions shared by GUI, commands and uploads. */
public final class FlagVisibility {
    private FlagVisibility() { }

    /**
     * Applying a real image reveals the flag. Clearing an image, changing a pose or
     * adjusting the wave is not an image application and preserves the current state.
     */
    public static boolean afterImageApplication(boolean currentlyVisible, String appliedImageId, boolean appliesImage) {
        return currentlyVisible || (appliesImage && appliedImageId != null && !appliedImageId.isEmpty());
    }
}
