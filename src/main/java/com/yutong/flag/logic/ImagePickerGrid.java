package com.yutong.flag.logic;

/**
 * Pure geometry and paging for the 2 x 5 gallery picker. Client thumbnails are
 * fitted inside a fixed box by one uniform scale; their source size never
 * determines the cell or panel bounds.
 */
public final class ImagePickerGrid {
    public static final int COLUMNS = 5;
    public static final int ROWS = 2;
    public static final int PAGE_SIZE = COLUMNS * ROWS;
    public static final int CELL_WIDTH = 104;
    public static final int CELL_HEIGHT = 93;
    public static final int GAP_X = 5;
    public static final int GAP_Y = 6;
    public static final int GRID_WIDTH = COLUMNS * CELL_WIDTH + (COLUMNS - 1) * GAP_X;
    public static final int GRID_HEIGHT = ROWS * CELL_HEIGHT + (ROWS - 1) * GAP_Y;

    private ImagePickerGrid() {
    }

    /** Uniformly scaled, centred rectangle relative to the upper-left of its box. */
    public record Fit(int x, int y, int width, int height) {
    }

    public static int pageCount(int itemCount) {
        return Math.max(1, (Math.max(0, itemCount) + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    public static int clampPage(int requested, int itemCount) {
        return Math.max(0, Math.min(requested, pageCount(itemCount) - 1));
    }

    /** Item index for a grid cell, or -1 for an empty cell beyond the last item. */
    public static int itemIndex(int page, int cell, int itemCount) {
        if (itemCount <= 0 || cell < 0 || cell >= PAGE_SIZE) {
            return -1;
        }
        int index = clampPage(page, itemCount) * PAGE_SIZE + cell;
        return index < itemCount ? index : -1;
    }

    /** Hit-test a point relative to the grid origin; gaps and unused cells return -1. */
    public static int cellAt(double localX, double localY) {
        if (localX < 0.0D || localY < 0.0D || localX >= GRID_WIDTH || localY >= GRID_HEIGHT) {
            return -1;
        }
        int column = (int) (localX / (CELL_WIDTH + GAP_X));
        int row = (int) (localY / (CELL_HEIGHT + GAP_Y));
        if (column >= COLUMNS || row >= ROWS) {
            return -1;
        }
        double withinX = localX - column * (CELL_WIDTH + GAP_X);
        double withinY = localY - row * (CELL_HEIGHT + GAP_Y);
        if (withinX >= CELL_WIDTH || withinY >= CELL_HEIGHT) {
            return -1;
        }
        return row * COLUMNS + column;
    }

    /** Fit an image inside a fixed box without overflow, distortion or zero-size output. */
    public static Fit fit(int sourceWidth, int sourceHeight, int boxWidth, int boxHeight) {
        if (sourceWidth <= 0 || sourceHeight <= 0 || boxWidth <= 0 || boxHeight <= 0) {
            return new Fit(0, 0, 0, 0);
        }
        // Decide the limiting side and size the other with integer arithmetic.
        // Multiplying by the chosen double scale first can turn an exact fit such
        // as 10000 x 5000 into 95.99999999999999 and lose a whole pixel.
        int width;
        int height;
        if ((long) sourceHeight * boxWidth <= (long) boxHeight * sourceWidth) {
            width = boxWidth;
            height = Math.max(1, Math.min(boxHeight,
                    (int) ((long) sourceHeight * boxWidth / sourceWidth)));
        } else {
            height = boxHeight;
            width = Math.max(1, Math.min(boxWidth,
                    (int) ((long) sourceWidth * boxHeight / sourceHeight)));
        }
        return new Fit((boxWidth - width) / 2, (boxHeight - height) / 2, width, height);
    }
}
