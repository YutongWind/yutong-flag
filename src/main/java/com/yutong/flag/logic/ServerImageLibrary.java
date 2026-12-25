package com.yutong.flag.logic;

import com.yutong.flag.config.FlagConfig;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Server-owned PNG validator, alpha-preserving normalizer and hash-addressed library. */
public final class ServerImageLibrary {
    public static final int CHUNK_BYTES = 16384;
    public static final Pattern ID = Pattern.compile("[0-9a-f]{64}");
    public static final Pattern SOURCE_NAME = Pattern.compile("[\\p{L}\\p{N}_-]{1,64}\\.png");

    private ServerImageLibrary() { }

    public static final class ImageTooLargeException extends Exception { }
    public static final class InvalidImageException extends Exception { }

    public static byte[] normalizePng(byte[] source, int maxBytes, int maxDimension, long maxPixels, int storedDimension)
            throws InvalidImageException, ImageTooLargeException {
        if (source != null && source.length > maxBytes) {
            throw new ImageTooLargeException();
        }
        if (source == null || source.length < 8) {
            throw new InvalidImageException();
        }
        for (int i = 0; i < 8; i++) {
            if (source[i] != new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}[i]) {
                throw new InvalidImageException();
            }
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            if (input == null) {
                throw new InvalidImageException();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new InvalidImageException();
            }
            ImageReader reader = readers.next();
            try {
                if (!"png".equalsIgnoreCase(reader.getFormatName())) {
                    throw new InvalidImageException();
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0) {
                    throw new InvalidImageException();
                }
                if (width > maxDimension || height > maxDimension || (long) width * height > maxPixels) {
                    throw new ImageTooLargeException();
                }
                BufferedImage decoded = reader.read(0);
                BufferedImage argb = toArgb(decoded);
                BufferedImage scaled = fit(argb, storedDimension);
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                if (!ImageIO.write(scaled, "png", output)) {
                    throw new InvalidImageException();
                }
                return output.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (InvalidImageException | ImageTooLargeException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new InvalidImageException();
        }
    }

    private static BufferedImage toArgb(BufferedImage source) {
        BufferedImage argb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = argb.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        return argb;
    }

    private static BufferedImage fit(BufferedImage source, int longestEdge) {
        int w = source.getWidth();
        int h = source.getHeight();
        int max = Math.max(w, h);
        if (max <= longestEdge) {
            return source;
        }
        double factor = (double) longestEdge / max;
        int nw = Math.max(1, (int) Math.round(w * factor));
        int nh = Math.max(1, (int) Math.round(h * factor));
        BufferedImage target = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, nw, nh, null);
        } finally {
            g.dispose();
        }
        return target;
    }

    public static String sha256(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder out = new StringBuilder(64);
            for (byte b : digest) {
                out.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            }
            return out.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static List<String> listIds() {
        return listIds(FlagConfig.libraryDir());
    }

    /** Create config/yutong_flag/gallery on first server start so admins have a drop folder immediately. */
    public static void ensureGallery() {
        try {
            Files.createDirectories(FlagConfig.libraryDir());
        } catch (IOException ignored) {
            FlagService.debug("could not create the flag image gallery directory");
        }
    }

    /** Only canonical, content-addressed files are gallery entries. Admin source files remain staging inputs. */
    public static List<String> listIds(Path dir) {
        List<String> ids = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return ids;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.png")) {
            for (Path path : stream) {
                String name = path.getFileName().toString();
                if (ID.matcher(name.substring(0, name.length() - 4)).matches()) {
                    ids.add(name.substring(0, name.length() - 4));
                }
            }
        } catch (IOException ignored) {
            return Collections.emptyList();
        }
        Collections.sort(ids);
        return ids;
    }

    public static boolean exists(String id) {
        return id != null && ID.matcher(id).matches() && Files.isRegularFile(FlagConfig.libraryDir().resolve(id + ".png"));
    }

    public static byte[] readStored(String id) throws IOException {
        if (!exists(id)) {
            throw new IOException("Unknown canonical image");
        }
        Path file = FlagConfig.libraryDir().resolve(id + ".png");
        if (Files.size(file) > 64L * 1024 * 1024) {
            throw new IOException("Stored image exceeds hard bound");
        }
        return Files.readAllBytes(file);
    }

    /** Validate, normalize and persist bytes. Returns canonical content id, or null with reason in holder. */
    public static String store(byte[] source, RequestResult[] reason) {
        reason[0] = RequestResult.IMAGE_INVALID;
        try {
            byte[] normalized = normalizePng(source, FlagConfig.maxUploadBytes(), FlagConfig.maxImageDimension(),
                    FlagConfig.maxImagePixels(), FlagConfig.storedImageDimension());
            String id = sha256(normalized);
            Path dir = FlagConfig.libraryDir();
            Files.createDirectories(dir);
            Path target = dir.resolve(id + ".png");
            if (Files.isRegularFile(target)) {
                reason[0] = RequestResult.OK;
                return id;
            }
            if (listIds().size() >= FlagConfig.maxGalleryImages()) {
                reason[0] = RequestResult.GALLERY_FULL;
                return null;
            }
            Path temp = dir.resolve("." + id + ".tmp");
            Files.write(temp, normalized);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            reason[0] = RequestResult.OK;
            return id;
        } catch (ImageTooLargeException ex) {
            reason[0] = RequestResult.IMAGE_TOO_LARGE;
        } catch (InvalidImageException ex) {
            reason[0] = RequestResult.IMAGE_INVALID;
        } catch (IOException | RuntimeException ex) {
            reason[0] = RequestResult.IMAGE_INVALID;
        }
        return null;
    }

    /** Import a PNG placed by an administrator directly in the gallery folder. No paths are accepted. */
    public static String importLocal(String filename, RequestResult[] reason) {
        reason[0] = RequestResult.INVALID_PARAMS;
        String resolved = sourceFilename(filename);
        if (resolved == null || !SOURCE_NAME.matcher(resolved).matches()) {
            return null;
        }
        try {
            Path dir = FlagConfig.libraryDir().toAbsolutePath().normalize();
            Path source = dir.resolve(resolved).normalize();
            if (!source.getParent().equals(dir) || !Files.isRegularFile(source)) {
                return null;
            }
            if (Files.size(source) > FlagConfig.maxUploadBytes()) {
                reason[0] = RequestResult.IMAGE_TOO_LARGE;
                return null;
            }
            return store(Files.readAllBytes(source), reason);
        } catch (IOException ex) {
            return null;
        }
    }

    /**
     * Gallery commands accept the source's base name or its complete PNG filename.
     * Only the extension is added here; the caller still has to pass the basename allow-list.
     */
    public static String sourceFilename(String input) {
        if (input == null) {
            return null;
        }
        String name = input.trim();
        if (name.isEmpty()) {
            return null;
        }
        if (name.regionMatches(true, name.length() - 4, ".png", 0, 4)) {
            return name.substring(0, name.length() - 4) + ".png";
        }
        return name + ".png";
    }
}
