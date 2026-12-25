package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagNameTableTest {
    private static UUID id(int value) {
        return new UUID(0L, value);
    }

    @Test
    void restoreRejectsInvalidAndDuplicateRowsWithoutPartialMappings() {
        FlagNameTable table = new FlagNameTable();
        assertTrue(table.restore(id(1), "Red-Banner_1"));
        assertFalse(table.restore(id(1), "Other"), "duplicate UUID");
        assertFalse(table.restore(id(2), "red-banner_1"), "case-insensitive duplicate name");
        for (String bad : new String[]{null, "", " ", "UP", "Down", "two words", "bad/name", "x".repeat(33)}) {
            assertFalse(table.restore(id(3), bad), "invalid name " + bad);
        }
        assertEquals(1, table.size());
        assertEquals(id(1), table.findId("RED-BANNER_1"));
        assertNull(table.findId("Other"));
        assertNull(table.findId("flag_1"), "restore never allocates a name");
        assertNull(table.findId(null));
        assertEquals(List.of("Red-Banner_1"), table.names());
    }

    @Test
    void automaticAllocationIsMonotonicAndSkipsOccupiedOrManuallyClaimedNumbers() {
        FlagNameTable table = new FlagNameTable();
        assertTrue(table.restore(id(1), "flag_1"));
        assertTrue(table.restore(id(2), "flag_3"));
        assertTrue(table.restore(id(3), "flag_4"));
        assertEquals("flag_2", table.allocate(id(4)));
        assertEquals("flag_5", table.allocate(id(5)), "restored/manual numbers must not be handed out again");
        assertEquals(6, table.nextNumber());

        assertEquals("flag_2", table.remove(id(4)));
        assertNull(table.findId("flag_2"));
        assertEquals("flag_6", table.allocate(id(6)), "a retired automatic number is never recycled");
        assertEquals(7, table.nextNumber());
        assertThrows(IllegalArgumentException.class, () -> table.allocate(id(6)), "an id cannot own two names");
        assertThrows(IllegalArgumentException.class, () -> table.allocate(null));
        assertEquals(7, table.nextNumber());
        assertNull(table.findId("flag_2"));
    }

    @Test
    void persistedCounterSurvivesRemovalOfEveryBindingAndIsClampedToPositive() {
        FlagNameTable table = new FlagNameTable();
        table.setNextNumber(-12);
        assertEquals(1, table.nextNumber());
        table.setNextNumber(42);
        assertEquals("flag_42", table.allocate(id(1)));
        assertEquals("flag_42", table.remove(id(1)));
        assertNull(table.remove(id(1)));
        assertEquals(43, table.nextNumber());
        assertEquals("flag_43", table.allocate(id(2)));
        assertEquals(1, table.size());
        assertTrue(table.names().contains("flag_43"));
    }

    @Test
    void renameKeepsIdentityAndOnlyReleasesThePreviousKeyOnSuccess() {
        FlagNameTable table = new FlagNameTable();
        table.restore(id(1), "Flag_1");
        table.restore(id(2), "Azure");
        assertEquals(RequestResult.OK, table.rename(id(1), "Crimson-旗"));
        assertEquals(id(1), table.findId("crimson-旗"));
        assertNull(table.findId("flag_1"));
        assertEquals(RequestResult.NAME_TAKEN, table.rename(id(1), "AZURE"));
        assertEquals(id(1), table.findId("Crimson-旗"));
        assertEquals(id(2), table.findId("Azure"));
        assertEquals(RequestResult.INVALID_PARAMS, table.rename(id(1), "up"));
        assertEquals(RequestResult.INVALID_PARAMS, table.rename(id(1), "bad name"));
        assertEquals(RequestResult.UNKNOWN_FLAG, table.rename(id(99), "Free"));
        assertNull(table.findId("Free"), "failed renames have no side effects");
        assertEquals("Crimson-旗", table.remove(id(1)));
        assertNull(table.findId("Crimson-旗"));
        assertEquals(RequestResult.UNKNOWN_FLAG, table.rename(id(1), "Ghost"));
        assertNull(table.findId("Ghost"));
        assertEquals(List.of("Azure"), table.names());
    }

    @Test
    void caseOnlyRenameAndReleasedCustomNamesCanBeReusedDeliberately() {
        FlagNameTable table = new FlagNameTable();
        table.restore(id(1), "banner");
        table.restore(id(2), "other");
        assertEquals(RequestResult.OK, table.rename(id(1), "BANNER"));
        assertEquals(id(1), table.findId("banner"));
        assertEquals(List.of("BANNER", "other"), table.names());
        assertEquals("BANNER", table.remove(id(1)));
        assertEquals(RequestResult.OK, table.rename(id(2), "banner"));
        assertEquals(id(2), table.findId("BANNER"));
        assertEquals(List.of("banner"), table.names());
    }

    @Test
    void counterNeverWrapsToRecycleARetiredAutomaticNumber() {
        FlagNameTable table = new FlagNameTable();
        table.setNextNumber(Integer.MAX_VALUE);
        assertEquals("flag_" + Integer.MAX_VALUE, table.allocate(id(1)));
        assertEquals(Integer.MAX_VALUE, table.nextNumber());
        assertThrows(IllegalStateException.class, () -> table.allocate(id(2)));
        assertNull(table.findId("flag_1"));
    }
}
