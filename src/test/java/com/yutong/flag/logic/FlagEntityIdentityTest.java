package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagEntityIdentityTest {
    @Test
    void unsortedClientEntitiesElectExactlyOneOwnerPerCore() {
        assertEquals(42, FlagEntityIdentity.canonicalId(91, Arrays.asList(73, 42, 91, 55)));
        assertTrue(FlagEntityIdentity.isCanonical(42, Arrays.asList(91, 42, 73)));
        assertFalse(FlagEntityIdentity.isCanonical(91, Arrays.asList(91, 42, 73)));
        assertFalse(FlagEntityIdentity.isCanonical(73, Arrays.asList(91, 42, 73)));
    }

    @Test
    void aSingleRemainingCopyAlwaysBecomesTheOwnerAfterAnotherLeaves() {
        assertEquals(73, FlagEntityIdentity.canonicalId(91, Arrays.asList(91, 73)));
        assertEquals(91, FlagEntityIdentity.canonicalId(91, Arrays.asList(91)));
        assertEquals(91, FlagEntityIdentity.canonicalId(91, Arrays.asList()));
        assertEquals(91, FlagEntityIdentity.canonicalId(91, null));
    }

    @Test
    void nullSlotsDoNotChangeTheOwner() {
        assertEquals(9, FlagEntityIdentity.canonicalId(9, Arrays.asList(null, 12, null, 9)));
        assertFalse(FlagEntityIdentity.isCanonical(12, Arrays.asList(null, 12, 9)));
    }
}
