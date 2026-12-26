package com.yutong.flag.logic;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;

/** Decodes the UTF-8/Base64 path lines emitted by the hidden Windows chooser helper. */
public final class FlagDialogSelection {
    private FlagDialogSelection() {
    }

    public static List<Path> decode(String output) {
        if (output == null || output.isBlank()) {
            return List.of();
        }
        LinkedHashSet<Path> paths = new LinkedHashSet<>();
        for (String line : output.split("\\R")) {
            String encoded = line.trim();
            if (encoded.isEmpty()) {
                continue;
            }
            try {
                String decoded = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
                if (decoded.isBlank() || decoded.indexOf('\0') >= 0) {
                    continue;
                }
                paths.add(Path.of(decoded).toAbsolutePath().normalize());
            } catch (IllegalArgumentException ignored) {
                // Diagnostic noise is never a selected file.
            }
        }
        return new ArrayList<>(paths);
    }
}
