package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FlagScreenFitTest {
    @Test
    void fullSizeAndX3ViewportsKeepTheOriginalDesignPixels() {
        FlagScreenFit x3 = FlagScreenFit.fit(854, 480);
        assertEquals(1.0F, x3.scale());
        assertEquals(600, x3.width());
        assertEquals(384, x3.height());
        assertEquals(127, x3.originX());
        assertEquals(48, x3.originY());
        assertEquals(1.0F, FlagScreenFit.fit(1920, 1080).scale());
    }

    @Test
    void x4ViewportsShrinkTheWholeCanvasAndKeepAMargin() {
        for (int[] viewport : new int[][] {{640, 360}, {640, 400}, {480, 270}, {960, 540}}) {
            FlagScreenFit fit = FlagScreenFit.fit(viewport[0], viewport[1]);
            assertTrue(fit.scale() > 0.0F && fit.scale() <= 1.0F);
            assertTrue(fit.originX() >= 4, "left margin");
            assertTrue(fit.originY() >= 4, "top margin");
            assertTrue(fit.originX() + fit.width() <= viewport[0] - 4, "right margin");
            assertTrue(fit.originY() + fit.height() <= viewport[1] - 4, "bottom margin");
        }
        FlagScreenFit shortWindow = FlagScreenFit.fit(640, 360);
        assertTrue(shortWindow.scale() < 1.0F);
        assertEquals(352, shortWindow.height());
        assertTrue(shortWindow.width() < 600);
    }

    @Test
    void scaledPointerRoundTripsToTheSameDesignControlAndDragDistance() {
        FlagScreenFit fit = FlagScreenFit.fit(640, 360);
        double logicalX = fit.originX() + 332.5D * fit.scale();
        double logicalY = fit.originY() + 241.5D * fit.scale();
        assertEquals(332.5D, fit.toDesignX(logicalX), 1.0E-4D);
        assertEquals(241.5D, fit.toDesignY(logicalY), 1.0E-4D);
        assertEquals(12.0D, fit.toDesignDelta(12.0D * fit.scale()), 1.0E-4D);
        assertTrue(fit.containsLogical(logicalX, logicalY));
        assertFalse(fit.containsLogical(fit.originX() - 1.0D, logicalY));
        assertFalse(fit.containsLogical(logicalX, fit.originY() + fit.height() + 1.0D));
    }

    @Test
    void degenerateOrOversizedViewportsStillProduceAFiniteMapping() {
        for (int[] viewport : new int[][] {{0, 0}, {-1, 300}, {100, 80}, {7680, 4320}}) {
            FlagScreenFit fit = FlagScreenFit.fit(viewport[0], viewport[1]);
            assertTrue(Float.isFinite(fit.scale()) && fit.scale() > 0.0F);
            assertTrue(fit.width() > 0 && fit.height() > 0);
            assertTrue(fit.originX() >= 0 && fit.originY() >= 0);
        }
        assertEquals(1.0F, FlagScreenFit.fit(7680, 4320).scale());
    }
}
