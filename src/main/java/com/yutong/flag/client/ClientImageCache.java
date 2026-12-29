package com.yutong.flag.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.yutong.flag.network.ImageChunkPacket;
import com.yutong.flag.network.ImageRequestPacket;
import com.yutong.flag.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Render-thread owned registry of server-sanitised PNG textures and chunk downloads. */
@OnlyIn(Dist.CLIENT)
public final class ClientImageCache {
    public static final String LOCAL_PREVIEW = "local-preview";
    public static final int CHUNK_BYTES = 16384;
    private static final int MAX_TRANSFER = 64 * 1024 * 1024;
    private static final Pattern ID = Pattern.compile("[0-9a-f]{64}");
    private static final long REQUEST_RETRY_NANOS = 5_000_000_000L;
    /** Stay below the default server read allowance so a gallery page loads without a burst. */
    private static final long REQUEST_SPACING_NANOS = 250_000_000L;
    private static final Map<String, TrackedTexture> TEXTURES = new HashMap<>();
    private static final Map<String, Download> DOWNLOADS = new HashMap<>();
    /** Last request/activity time. A dropped rate-limited read is retried without blocking remote flags forever. */
    private static final Map<String, Long> REQUESTED = new HashMap<>();
    private static final Deque<String> REQUEST_QUEUE = new ArrayDeque<>();
    private static final Set<String> QUEUED_IDS = new HashSet<>();
    private static long lastRequestNanos;

    private ClientImageCache() {
    }

    public record TrackedTexture(ResourceLocation location, int width, int height) {
    }

    private static final class Download {
        final int total;
        final List<byte[]> chunks = new ArrayList<>();
        int bytes;
        long lastActivityNanos;

        Download(int total, long now) {
            this.total = total;
            this.lastActivityNanos = now;
        }
    }

    public static TrackedTexture get(String id) {
        TrackedTexture texture = TEXTURES.get(id);
        if (texture == null && ID.matcher(id).matches()) {
            Download download = DOWNLOADS.get(id);
            long now = System.nanoTime();
            if (download != null && now - download.lastActivityNanos >= REQUEST_RETRY_NANOS) {
                DOWNLOADS.remove(id);
                REQUESTED.remove(id);
            } else if (download == null && REQUESTED.containsKey(id)
                    && now - REQUESTED.get(id) >= REQUEST_RETRY_NANOS) {
                REQUESTED.remove(id);
            }
            if (!hasTextureOrDownload(id) && !REQUESTED.containsKey(id)) {
                if (QUEUED_IDS.add(id)) {
                    REQUEST_QUEUE.addLast(id);
                }
            }
            pumpRequests(now);
        }
        return texture;
    }

    private static boolean hasTextureOrDownload(String id) {
        return TEXTURES.containsKey(id) || DOWNLOADS.containsKey(id);
    }

    private static void pumpRequests(long now) {
        if (REQUEST_QUEUE.isEmpty() || (lastRequestNanos != 0L && now - lastRequestNanos < REQUEST_SPACING_NANOS)) {
            return;
        }
        String id = REQUEST_QUEUE.pollFirst();
        QUEUED_IDS.remove(id);
        if (id == null || hasTextureOrDownload(id) || REQUESTED.containsKey(id)) {
            return;
        }
        REQUESTED.put(id, now);
        lastRequestNanos = now;
        ModNetwork.requestImage(new ImageRequestPacket(id));
    }

    public static void clearPendingRequests() {
        DOWNLOADS.clear();
        REQUESTED.clear();
        REQUEST_QUEUE.clear();
        QUEUED_IDS.clear();
        lastRequestNanos = 0L;
    }

    public static boolean has(String id) {
        return TEXTURES.containsKey(id);
    }

    /** Registers a locally selected preview only; it is never visible to other players. */
    public static void putLocalPreview(BufferedImage image) {
        register(LOCAL_PREVIEW, image);
    }

    /** Session-local gallery thumbnails are keyed by path and never downloaded from the server. */
    static String localThumbnailId(String normalizedPath) {
        try {
            return "local/" + sha256(normalizedPath.getBytes(StandardCharsets.UTF_8));
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    static TrackedTexture putLocalThumbnail(String normalizedPath, BufferedImage image) {
        String id = localThumbnailId(normalizedPath);
        register(id, image);
        return TEXTURES.get(id);
    }

    static TrackedTexture getLocalThumbnail(String normalizedPath) {
        return TEXTURES.get(localThumbnailId(normalizedPath));
    }

    /** Called on logout so local-file thumbnails do not survive into another session. */
    public static void clearLocalTextures() {
        TextureManager manager = Minecraft.getInstance().getTextureManager();
        Iterator<Map.Entry<String, TrackedTexture>> iterator = TEXTURES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, TrackedTexture> entry = iterator.next();
            String id = entry.getKey();
            if (LOCAL_PREVIEW.equals(id) || id.startsWith("local/")) {
                manager.release(entry.getValue().location());
                iterator.remove();
            }
        }
    }

    public static void handleChunk(ImageChunkPacket packet) {
        String id = packet.imageId();
        if (!ID.matcher(id).matches() || packet.total() < 1 || packet.total() > 4096
                || packet.index() < 0 || packet.index() >= packet.total()
                || packet.data().length > CHUNK_BYTES) {
            return;
        }
        Download download = DOWNLOADS.get(id);
        if (download == null) {
            download = new Download(packet.total(), System.nanoTime());
            DOWNLOADS.put(id, download);
        }
        if (download.total != packet.total() || packet.index() != download.chunks.size()
                || download.bytes + packet.data().length > MAX_TRANSFER) {
            fail(id);
            return;
        }
        download.chunks.add(packet.data());
        download.bytes += packet.data().length;
        download.lastActivityNanos = System.nanoTime();
        if (download.chunks.size() == download.total) {
            try {
                ByteArrayOutputStream joined = new ByteArrayOutputStream(download.bytes);
                for (byte[] chunk : download.chunks) {
                    joined.write(chunk);
                }
                byte[] bytes = joined.toByteArray();
                if (!sha256(bytes).equals(id)) {
                    throw new IllegalArgumentException("Image hash mismatch");
                }
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
                if (image == null) {
                    throw new IllegalArgumentException("Image cannot be decoded");
                }
                register(id, image);
                DOWNLOADS.remove(id);
                REQUESTED.remove(id);
            } catch (Exception exception) {
                fail(id);
            }
        }
    }

    private static void fail(String id) {
        DOWNLOADS.remove(id);
        REQUESTED.remove(id);
    }

    private static void register(String id, BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width <= 0 || height <= 0 || (long) width * height > 64L * 1024L * 1024L) {
            return;
        }
        NativeImage nativeImage = new NativeImage(width, height, true);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = image.getRGB(x, y);
                int abgr = (argb & 0xFF00FF00) | ((argb & 0x000000FF) << 16) | ((argb >>> 16) & 0x000000FF);
                nativeImage.setPixelRGBA(x, y, abgr);
            }
        }
        DynamicTexture texture = new DynamicTexture(nativeImage);
        texture.upload();
        TextureManager manager = Minecraft.getInstance().getTextureManager();
        ResourceLocation location = new ResourceLocation("yutong_flag", "dynamic/" + id);
        TrackedTexture previous = TEXTURES.remove(id);
        if (previous != null) {
            manager.release(previous.location());
        }
        manager.register(location, texture);
        TEXTURES.put(id, new TrackedTexture(location, width, height));
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder builder = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            builder.append(String.format("%02x", value & 0xFF));
        }
        return builder.toString();
    }
}
