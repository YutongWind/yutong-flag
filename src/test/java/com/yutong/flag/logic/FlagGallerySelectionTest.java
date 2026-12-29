package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Choosing a thumbnail previews that exact entry; it never submits or overwrites other draft inputs. */
class FlagGallerySelectionTest {
    @Test
    void choosingAServerThumbnailStagesOnlyThatPreview() {
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY, FlagRedstoneRule.NONE);
        List<String> ids = List.of("image-a", "image-b", "image-c");
        draft.setDistance("7.5");
        draft.setDuration("3.25");
        draft.setMoveUp(false);
        draft.setPanelName("draft-name");
        draft.setTransformField(0, "1.25");
        draft.updateGallery(ids);
        assertFalse(draft.previewGallery(), "receiving the gallery is not a selection");

        assertTrue(FlagGallerySelection.select(draft, ids, "image-c"));
        assertEquals("image-c", draft.selectedGalleryId());
        assertTrue(draft.previewGallery());
        assertEquals("7.5", draft.distance());
        assertEquals("3.25", draft.duration());
        assertFalse(draft.moveUp());
        assertEquals("draft-name", draft.panelName());
        assertEquals("1.25", draft.transformField(0));
        assertEquals(1.0F, draft.parseTransform().scale());

        assertFalse(FlagGallerySelection.select(draft, ids, "not-in-gallery"));
        assertFalse(FlagGallerySelection.select(draft, ids, ""));
        assertFalse(FlagGallerySelection.select(draft, ids, null));
        assertFalse(FlagGallerySelection.select(draft, List.of(), "image-c"));
        assertFalse(FlagGallerySelection.select(null, ids, "image-c"));
        assertEquals("image-c", draft.selectedGalleryId(), "rejected picks leave the previous preview intact");
        assertTrue(draft.previewGallery());
    }

    @Test
    void choosingALocalThumbnailMarksOnlyThatEntryActiveWithoutRemovingOthers() throws Exception {
        Path directory = Files.createTempDirectory("yutong-gallery-select");
        try {
            Path first = Files.write(directory.resolve("first.png"), new byte[] {1});
            Path second = Files.write(directory.resolve("second.png"), new byte[] {2});
            Path third = Files.write(directory.resolve("third.png"), new byte[] {3});
            LocalImageGallery gallery = new LocalImageGallery();
            gallery.addAll(List.of(first, second, third));
            assertSame(first.toAbsolutePath().normalize(), gallery.selected(), "first import is the initial pick");

            assertTrue(gallery.select(second));
            assertSame(second.toAbsolutePath().normalize(), gallery.selected());
            assertEquals(3, gallery.size(), "choosing previews, never drops other local images");
            assertNull(new LocalImageGallery().selected());
            assertFalse(gallery.select(directory.resolve("absent.png")));
            assertFalse(gallery.select(null));
            assertSame(second.toAbsolutePath().normalize(), gallery.selected());
        } finally {
            try (var paths = Files.walk(directory)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (java.io.IOException ignored) { }
                });
            }
        }
    }
}
