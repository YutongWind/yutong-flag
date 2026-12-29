package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The gallery modal is a fixed two-row thumbnail grid; artwork never chooses its cell size. */
class ImagePickerGridTest {
    @Test
    void twoRowsOfFivePagesCoverEveryImageExactlyOnce() {
        assertEquals(10, ImagePickerGrid.PAGE_SIZE);
        assertEquals(1, ImagePickerGrid.pageCount(0));
        assertEquals(1, ImagePickerGrid.pageCount(1));
        assertEquals(1, ImagePickerGrid.pageCount(10));
        assertEquals(2, ImagePickerGrid.pageCount(11));
        assertEquals(3, ImagePickerGrid.pageCount(23));
        for (int count : new int[] {0, 1, 9, 10, 11, 23, 100}) {
            int pages = ImagePickerGrid.pageCount(count);
            boolean[] seen = new boolean[count];
            int slots = 0;
            for (int page = 0; page < pages; page++) {
                assertEquals(page, ImagePickerGrid.clampPage(page, count));
                for (int cell = 0; cell < ImagePickerGrid.PAGE_SIZE; cell++) {
                    int index = ImagePickerGrid.itemIndex(page, cell, count);
                    if (index >= 0) {
                        slots++;
                        assertTrue(index < count);
                        assertTrue(!seen[index], "an image must not appear on two pages");
                        seen[index] = true;
                    }
                }
            }
            assertEquals(count, slots);
        }
        assertEquals(-1, ImagePickerGrid.itemIndex(0, 0, 0));
        assertEquals(10, ImagePickerGrid.itemIndex(1, 0, 11));
        assertEquals(-1, ImagePickerGrid.itemIndex(1, 1, 11));
        assertEquals(0, ImagePickerGrid.clampPage(-4, 23));
        assertEquals(2, ImagePickerGrid.clampPage(99, 23));
    }

    @Test
    void hitTestingMatchesCellsAndRejectsGuttersAndOutsidePoints() {
        for (int row = 0; row < ImagePickerGrid.ROWS; row++) {
            for (int column = 0; column < ImagePickerGrid.COLUMNS; column++) {
                int x = column * (ImagePickerGrid.CELL_WIDTH + ImagePickerGrid.GAP_X);
                int y = row * (ImagePickerGrid.CELL_HEIGHT + ImagePickerGrid.GAP_Y);
                assertEquals(row * ImagePickerGrid.COLUMNS + column,
                        ImagePickerGrid.cellAt(x, y));
                assertEquals(row * ImagePickerGrid.COLUMNS + column,
                        ImagePickerGrid.cellAt(x + ImagePickerGrid.CELL_WIDTH - 1,
                                y + ImagePickerGrid.CELL_HEIGHT - 1));
                assertEquals(-1, ImagePickerGrid.cellAt(x - 1, y + 4));
                assertEquals(-1, ImagePickerGrid.cellAt(x + ImagePickerGrid.CELL_WIDTH, y + 4));
                assertEquals(-1, ImagePickerGrid.cellAt(x + 4, y - 1));
                assertEquals(-1, ImagePickerGrid.cellAt(x + 4, y + ImagePickerGrid.CELL_HEIGHT));
            }
        }
        assertEquals(-1, ImagePickerGrid.cellAt(50, ImagePickerGrid.CELL_HEIGHT + 2));
    }

    @Test
    void thumbnailFitPreservesAspectAndBoundsExtremeImages() {
        ImagePickerGrid.Fit wide = ImagePickerGrid.fit(10000, 5000, 96, 66);
        assertEquals(96, wide.width());
        assertEquals(48, wide.height());
        assertEquals(0, wide.x());
        assertEquals(9, wide.y());

        ImagePickerGrid.Fit tall = ImagePickerGrid.fit(100, 1000, 96, 66);
        assertEquals(6, tall.width());
        assertEquals(66, tall.height());
        assertEquals(45, tall.x());
        assertEquals(0, tall.y());

        ImagePickerGrid.Fit tiny = ImagePickerGrid.fit(1, 1, 96, 66);
        assertEquals(66, tiny.width());
        assertEquals(66, tiny.height());
        assertEquals(15, tiny.x());
        assertEquals(0, tiny.y());

        ImagePickerGrid.Fit hairline = ImagePickerGrid.fit(16384, 1, 96, 66);
        assertTrue(hairline.width() <= 96 && hairline.height() == 1);
        assertEquals(32, hairline.y());
        ImagePickerGrid.Fit needle = ImagePickerGrid.fit(1, 16384, 96, 66);
        assertEquals(1, needle.width());
        assertEquals(66, needle.height());
        assertEquals(47, needle.x());

        int[] dimensions = {1, 2, 7, 31, 96, 104, 144, 1024, 16384};
        int[][] boxes = {{96, 66}, {140, 140}, {128, 90}};
        for (int[] box : boxes) {
            for (int width : dimensions) {
                for (int height : dimensions) {
                    ImagePickerGrid.Fit fit = ImagePickerGrid.fit(width, height, box[0], box[1]);
                    assertTrue(fit.width() >= 1 && fit.width() <= box[0], width + "x" + height);
                    assertTrue(fit.height() >= 1 && fit.height() <= box[1], width + "x" + height);
                    assertTrue(fit.x() >= 0 && fit.y() >= 0);
                    assertTrue(fit.x() + fit.width() <= box[0] && fit.y() + fit.height() <= box[1]);
                }
            }
        }
        assertEquals(new ImagePickerGrid.Fit(0, 0, 0, 0), ImagePickerGrid.fit(0, 100, 96, 66));
        assertEquals(new ImagePickerGrid.Fit(0, 0, 0, 0), ImagePickerGrid.fit(100, -1, 96, 66));
    }
}
