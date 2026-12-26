package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class LocalImageGalleryTest {
    private static Path path(String name) {
        return Path.of("pictures", name);
    }

    @Test
    void multiSelectionKeepsDialogOrderAndDeduplicatesNormalizedPaths() {
        LocalImageGallery gallery = new LocalImageGallery();
        Path first = path("first.png").toAbsolutePath().normalize();
        Path second = path("second.png").toAbsolutePath().normalize();
        int added = gallery.addAll(Arrays.asList(first, path("first.png"), null, second, first));
        assertEquals(2, added);
        assertEquals(List.of(first, second), gallery.paths());
        assertEquals(first, gallery.selected());
        assertTrue(gallery.active());
        assertEquals(2, gallery.size());
    }

    @Test
    void pickingOnlyExistingItemsSelectsWithoutDuplicating() {
        LocalImageGallery gallery = new LocalImageGallery();
        gallery.addAll(List.of(path("a.png"), path("b.png")));
        gallery.next();
        assertEquals(0, gallery.addAll(List.of(path("a.png"), path("b.png"))));
        assertEquals(2, gallery.size());
        assertEquals(path("a.png").toAbsolutePath().normalize(), gallery.selected());
        assertTrue(gallery.active());
    }

    @Test
    void addingAnotherSelectionHighlightsFirstNewFileAndRetainsOldItems() {
        LocalImageGallery gallery = new LocalImageGallery();
        gallery.addAll(List.of(path("a.png"), path("b.png")));
        assertEquals(2, gallery.addAll(List.of(path("b.png"), path("c.png"), path("d.png"))));
        assertEquals(4, gallery.size());
        assertEquals(path("c.png").toAbsolutePath().normalize(), gallery.selected());
        assertTrue(gallery.active());
        assertEquals(List.of(path("a.png"), path("b.png"), path("c.png"), path("d.png"))
                .stream().map(p -> p.toAbsolutePath().normalize()).toList(), gallery.paths());
    }

    @Test
    void cyclingWrapsAndDeactivateKeepsSelectionAndContents() {
        LocalImageGallery gallery = new LocalImageGallery();
        gallery.addAll(List.of(path("a.png"), path("b.png"), path("c.png")));
        gallery.deactivate();
        assertFalse(gallery.active());
        assertEquals(path("a.png").toAbsolutePath().normalize(), gallery.selected());
        assertEquals(path("b.png").toAbsolutePath().normalize(), gallery.next());
        assertTrue(gallery.active());
        assertEquals(path("c.png").toAbsolutePath().normalize(), gallery.next());
        assertEquals(path("a.png").toAbsolutePath().normalize(), gallery.next());
        gallery.deactivate();
        assertEquals(path("a.png").toAbsolutePath().normalize(), gallery.selected());
        assertEquals(3, gallery.size());
    }

    @Test
    void removingOnlyDropsTheHighlightedLocalItemAndDoesNotSelectAnother() {
        LocalImageGallery gallery = new LocalImageGallery();
        gallery.addAll(List.of(path("a.png"), path("b.png"), path("c.png")));
        assertEquals(path("a.png").toAbsolutePath().normalize(), gallery.selected());
        gallery.next();
        assertEquals(path("b.png").toAbsolutePath().normalize(), gallery.selected());
        assertTrue(gallery.removeSelected());
        assertFalse(gallery.active());
        assertNull(gallery.selected());
        assertEquals(List.of(path("a.png"), path("c.png")).stream()
                .map(p -> p.toAbsolutePath().normalize()).toList(), gallery.paths());
        assertEquals(path("a.png").toAbsolutePath().normalize(), gallery.next());
        assertTrue(gallery.removeSelected());
        assertEquals(path("c.png").toAbsolutePath().normalize(), gallery.next());
        assertTrue(gallery.removeSelected());
        assertTrue(gallery.isEmpty());
        assertFalse(gallery.removeSelected());
        assertNull(gallery.next());
        assertFalse(gallery.active());
    }
}
