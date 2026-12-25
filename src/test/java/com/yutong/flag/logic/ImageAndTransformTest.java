package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ImageAndTransformTest {
    @Test
    void angleNormalizationWrapsIntoRequestedRange() {
        assertEquals(0.0F, FlagTransform.normalizeAngle(0.0F, 360.0F));
        assertEquals(270.0F, FlagTransform.normalizeAngle(-450.0F, 360.0F));
        assertEquals(1.0F, FlagTransform.normalizeAngle(721.0F, 360.0F));
        assertEquals(-355.0F, FlagTransform.normalizeAngle(365.0F, 360.0F));
        assertTrue(Float.isNaN(FlagTransform.normalizeAngle(Float.NaN, 360.0F)));
    }

    @Test
    void normalizedPngPreservesEveryAlphaLevel() throws Exception {
        BufferedImage image = new BufferedImage(3, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0x00FF0000);
        image.setRGB(1, 0, 0x8000FF00);
        image.setRGB(2, 0, 0xFF0000FF);
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, "png", encoded));

        byte[] normalized = ServerImageLibrary.normalizePng(encoded.toByteArray(),
                1024 * 1024, 4096, 16L * 1024L * 1024L, 1024);
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(normalized));
        assertEquals(3, decoded.getWidth());
        assertEquals(1, decoded.getHeight());
        assertEquals(0x00, decoded.getRGB(0, 0) >>> 24);
        assertEquals(0x80, decoded.getRGB(1, 0) >>> 24);
        assertEquals(0xFF, decoded.getRGB(2, 0) >>> 24);
        assertEquals(0xFF0000FF, decoded.getRGB(2, 0));
    }

    @Test
    void rejectsWrongMagicAndOversizedDimensions() throws Exception {
        assertThrows(ServerImageLibrary.InvalidImageException.class,
                () -> ServerImageLibrary.normalizePng(new byte[]{1, 2, 3, 4, 5, 6, 7, 8},
                        1024, 4096, 1000, 1024));

        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, "png", encoded);
        byte[] png = encoded.toByteArray();
        assertThrows(ServerImageLibrary.ImageTooLargeException.class,
                () -> ServerImageLibrary.normalizePng(png, 1024 * 1024, 4, 1000, 1024));
        assertThrows(ServerImageLibrary.ImageTooLargeException.class,
                () -> ServerImageLibrary.normalizePng(png, png.length - 1, 4096, 1000, 1024));
    }
}
