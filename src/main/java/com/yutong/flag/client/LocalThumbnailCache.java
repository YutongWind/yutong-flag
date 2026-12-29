package com.yutong.flag.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Small session-only previews for native-picked files. The source image is
 * decoded once, downscaled to a bounded texture, and never uploaded.
 */
@OnlyIn(Dist.CLIENT)
public final class LocalThumbnailCache {
    private static final int MAX_WIDTH = 192;
    private static final int MAX_HEIGHT = 144;
    private static final long MAX_BYTES = 64L * 1024L * 1024L;
    private static final long MAX_PIXELS = 64L * 1024L * 1024L;
    /** Presence means this session already attempted the file; do not retry a broken image every frame. */
    private static final Map<String, Boolean> ATTEMPTED = new HashMap<>();

    private LocalThumbnailCache() {
    }

    public static ClientImageCache.TrackedTexture get(Path path, boolean allowLoad) {
        if (path == null) {
            return null;
        }
        String key = path.toAbsolutePath().normalize().toString();
        ClientImageCache.TrackedTexture existing = ClientImageCache.getLocalThumbnail(key);
        if (existing != null) {
            return existing;
        }
        if (!allowLoad || ATTEMPTED.putIfAbsent(key, Boolean.TRUE) != null) {
            return null;
        }
        try {
            long length = Files.size(path);
            if (length <= 0 || length > MAX_BYTES) {
                return null;
            }
            BufferedImage source = ImageIO.read(path.toFile());
            if (source == null) {
                return null;
            }
            int sourceWidth = source.getWidth();
            int sourceHeight = source.getHeight();
            if (sourceWidth <= 0 || sourceHeight <= 0
                    || (long) sourceWidth * sourceHeight > MAX_PIXELS) {
                return null;
            }
            double scale = Math.min(1.0D, Math.min(MAX_WIDTH / (double) sourceWidth,
                    MAX_HEIGHT / (double) sourceHeight));
            int width = Math.max(1, Math.min(MAX_WIDTH, (int) Math.round(sourceWidth * scale)));
            int height = Math.max(1, Math.min(MAX_HEIGHT, (int) Math.round(sourceHeight * scale)));
            BufferedImage thumbnail = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = thumbnail.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics.drawImage(source, 0, 0, width, height, null);
            } finally {
                graphics.dispose();
            }
            return ClientImageCache.putLocalThumbnail(key, thumbnail);
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }

    public static void clear() {
        ATTEMPTED.clear();
    }
}
