package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FlagDialogSelectionTest {
    private static String encoded(String path) {
        return Base64.getEncoder().encodeToString(path.getBytes(StandardCharsets.UTF_8));
    }

    private static Path absolute(String path) {
        return Path.of(path).toAbsolutePath().normalize();
    }

    @Test
    void decodesEveryMultiselectedUnicodePathInOrder() {
        String first = "C:\\Users\\测试 用户\\Pictures\\旗帜 一.png";
        String second = "D:\\照片\\晨风.png";
        String output = encoded(first) + "\r\n" + encoded(second) + "\r\n";
        assertEquals(List.of(absolute(first), absolute(second)), FlagDialogSelection.decode(output));
    }

    @Test
    void cancellationOrDiagnosticNoiseSelectsNothing() {
        assertTrue(FlagDialogSelection.decode(null).isEmpty());
        assertTrue(FlagDialogSelection.decode("").isEmpty());
        assertTrue(FlagDialogSelection.decode("\r\n \r\n").isEmpty());
        assertTrue(FlagDialogSelection.decode("not base64!!!\r\nOpenFileDialog failed\r\n").isEmpty());
        assertTrue(FlagDialogSelection.decode(encoded("  ") + "\n" + encoded("bad\0path")).isEmpty());
    }

    @Test
    void duplicatePathsDoNotDuplicateGalleryEntriesAndDotsAreNormalized() {
        String plain = "C:\\pics\\flag.png";
        String roundabout = "C:\\pics\\album\\..\\flag.png";
        assertEquals(List.of(absolute(plain)),
                FlagDialogSelection.decode(encoded(plain) + "\n" + encoded(roundabout) + "\n" + encoded(plain)));
    }
}
