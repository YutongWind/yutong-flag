package com.yutong.flag.logic;

import com.yutong.flag.logic.StructureShape.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class StructureAndGalleryTest {
    private static final String HASH = "0123456789abcdef".repeat(4);

    @Test
    void towerNeedsBaseSpecialAtLeastOnePoleAndTopInOrder() {
        assertTrue(StructureShape.isValid(List.of(Role.BASE, Role.SPECIAL, Role.POLE, Role.TOP)));
        assertTrue(StructureShape.isValid(List.of(Role.BASE, Role.SPECIAL, Role.POLE, Role.POLE, Role.TOP)));
        assertFalse(StructureShape.isValid(List.of(Role.BASE, Role.SPECIAL, Role.TOP)));
        assertFalse(StructureShape.isValid(List.of(Role.SPECIAL, Role.POLE, Role.TOP)));
        assertFalse(StructureShape.isValid(List.of(Role.BASE, Role.SPECIAL, Role.POLE)));
        assertFalse(StructureShape.isValid(List.of(Role.BASE, Role.SPECIAL, Role.TOP, Role.POLE)));
        assertFalse(StructureShape.isValid(List.of(Role.BASE, Role.SPECIAL, Role.POLE, Role.OTHER, Role.TOP)));
        assertFalse(StructureShape.isValid(List.of(Role.BASE, Role.SPECIAL, Role.POLE, Role.OTHER)));
        assertFalse(StructureShape.isValid(List.of(Role.OTHER, Role.SPECIAL, Role.POLE, Role.TOP)));
        assertFalse(StructureShape.isValid(List.of(Role.BASE, Role.OTHER, Role.POLE, Role.TOP)));
        assertFalse(StructureShape.isValid(List.of()));
        assertFalse(StructureShape.isValid(null));
    }

    @Test
    void galleryListsOnlyCanonicalStoredImagesInStableOrder(@TempDir Path dir) throws Exception {
        String second = "fedcba9876543210".repeat(4);
        Files.writeString(dir.resolve(HASH + ".png"), "first");
        Files.writeString(dir.resolve(second + ".png"), "second");
        Files.writeString(dir.resolve("cloud.png"), "private admin source");
        Files.writeString(dir.resolve("." + HASH + ".tmp"), "partial upload");
        Files.writeString(dir.resolve(HASH.toUpperCase() + ".png"), "wrong case");
        Files.writeString(dir.resolve(HASH + ".jpg"), "wrong extension");
        Files.writeString(dir.resolve("abc.png"), "not a canonical id");

        List<String> ids = ServerImageLibrary.listIds(dir);
        assertEquals(List.of(HASH, second), ids);
        assertTrue(ServerImageLibrary.listIds(dir.resolve("missing")).isEmpty());
    }

    @Test
    void gallerySourceNameAcceptsBaseNameOrPngFilename() {
        assertEquals("kaz_01.png", ServerImageLibrary.sourceFilename("kaz_01"));
        assertEquals("kaz_01.png", ServerImageLibrary.sourceFilename("kaz_01.png"));
        assertEquals("kaz_01.png", ServerImageLibrary.sourceFilename("kaz_01.PNG"));
        assertEquals("旗帜_01.png", ServerImageLibrary.sourceFilename(" 旗帜_01 "));
        assertEquals(null, ServerImageLibrary.sourceFilename(null));
        assertEquals(null, ServerImageLibrary.sourceFilename("  "));
    }
}
