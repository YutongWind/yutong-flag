package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagVisibilityTest {
    @Test
    void newAndPreviouslyHiddenFlagsOnlyRevealOnExplicitShowOrImageApplication() {
        boolean hidden = false;
        assertFalse(FlagVisibility.afterImageApplication(hidden, "", false), "a new flag stays hidden");
        assertFalse(FlagVisibility.afterImageApplication(hidden, "existing-art", false), "wave and pose edits do not show it");
        assertTrue(FlagVisibility.afterImageApplication(hidden, "new-art", true), "applying an actual image reveals it");
        assertTrue(FlagVisibility.afterImageApplication(true, "new-art", false), "editing a shown flag never hides it");
        assertTrue(FlagVisibility.afterImageApplication(true, "", false), "manual visibility survives clearing the image");
        assertFalse(FlagVisibility.afterImageApplication(hidden, "", true), "clearing art is not applying art");
        assertFalse(FlagVisibility.afterImageApplication(hidden, null, true), "missing art must not reveal a flag");
    }
}
