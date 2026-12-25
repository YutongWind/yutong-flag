package com.yutong.flag.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.yutong.flag.logic.FlagAction;
import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.FlagSymmetry;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.network.FlagActionRequestPacket;
import com.yutong.flag.network.FlagStylePacket;
import com.yutong.flag.network.ImageUploadPacket;
import com.yutong.flag.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.imageio.ImageIO;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Server-authoritative console. Only a local PNG preview is optimistic; motion,
 * texture selection and transforms change visually after a successful server sync.
 */
@OnlyIn(Dist.CLIENT)
public class FlagControlScreen extends Screen {
    private static final int PANEL_W = 600;
    private static final int PANEL_H = 360;
    private static final int BG = 0xF0131D2B;
    private static final int BORDER = 0xFF3D5675;
    private static final int ACCENT = 0xFFFF5D55;
    private static final int LABEL = 0xFFAFC0D6;
    private static final int VALUE = 0xFFF4F7FB;
    private static final int OK_COLOR = 0xFF7FE3A2;
    private static final int ERROR_COLOR = 0xFFFFB08F;
    private static final int MUTED = 0xFF8195AC;
    private static final Pattern NUMBER_FILTER = Pattern.compile("-?\\d*(\\.\\d*)?");
    private static final long LOCAL_UPLOAD_LIMIT = 64L * 1024L * 1024L;

    private final BlockPos polePos;
    private FlagSnapshot snapshot;
    private RequestResult lastResult;
    private EditBox distanceBox;
    private EditBox durationBox;
    private EditBox offsetXBox;
    private EditBox offsetYBox;
    private EditBox offsetZBox;
    private EditBox scaleBox;
    private EditBox yawBox;
    private EditBox pitchBox;
    private EditBox rollBox;
    private final List<EditBox> transformBoxes = new ArrayList<>();
    private Button upButton;
    private Button downButton;
    private Button moveButton;
    private Button stopButton;
    private Button resetButton;
    private Button refreshButton;
    private Button chooseLocalButton;
    private Button uploadButton;
    private Button galleryButton;
    private Button applyGalleryButton;
    private Button applyTransformButton;
    private Button clearImageButton;
    private Button mirrorHorizontalButton;
    private Button mirrorVerticalButton;
    private boolean upSelected = true;
    private boolean mirrorHorizontal;
    private boolean mirrorVertical;

    private List<String> galleryIds = List.of();
    private int galleryIndex;
    private byte[] localPngBytes;
    private boolean hasLocalPreview;
    private boolean showingLocalPreview;
    private boolean previewGallery;
    private PendingUpload pendingUpload;

    private static final class PendingUpload {
        final UUID transferId;
        final byte[] bytes;
        final int totalChunks;
        int nextChunk;

        PendingUpload(UUID transferId, byte[] bytes, int totalChunks) {
            this.transferId = transferId;
            this.bytes = bytes;
            this.totalChunks = totalChunks;
        }
    }

    public FlagControlScreen(BlockPos polePos, FlagSnapshot snapshot) {
        super(Component.translatable("gui.yutong_flag.title"));
        this.polePos = polePos.immutable();
        this.snapshot = snapshot;
        this.lastResult = snapshot.reason();
        FlagSymmetry symmetry = snapshot.transform().symmetry();
        this.mirrorHorizontal = symmetry.mirrorsU();
        this.mirrorVertical = symmetry.mirrorsV();
    }

    public boolean matches(BlockPos pos) {
        return this.polePos.equals(pos);
    }

    /** Called from the client packet handler on the render thread. */
    public void applyServerSync(FlagSnapshot newSnapshot, RequestResult newResult) {
        boolean imageChanged = !this.snapshot.imageId().equals(newSnapshot.imageId());
        this.snapshot = newSnapshot;
        this.lastResult = newResult;
        if (this.pendingUpload != null) {
            if (newResult == RequestResult.OK) {
                this.showingLocalPreview = false;
                this.previewGallery = false;
            }
            this.pendingUpload = null;
        } else if (imageChanged) {
            this.showingLocalPreview = false;
            this.previewGallery = false;
        }
        this.showTransform(newSnapshot.transform());
        this.updateControls();
    }

    public void applyGallery(List<String> ids) {
        this.galleryIds = List.copyOf(ids);
        if (this.galleryIndex >= this.galleryIds.size()) {
            this.galleryIndex = 0;
        }
        this.updateControls();
    }

    @Override
    protected void init() {
        int x = panelX();
        int y = panelY();
        this.distanceBox = numberBox(x + 14, y + 106, 80, "gui.yutong_flag.distance", "5");
        this.durationBox = numberBox(x + 110, y + 106, 80, "gui.yutong_flag.duration", "2");
        this.upButton = addButton(x + 14, y + 130, 68, 18, "gui.yutong_flag.up.selected", b -> {
            this.upSelected = true;
            this.updateControls();
        });
        this.downButton = addButton(x + 86, y + 130, 68, 18, "gui.yutong_flag.down", b -> {
            this.upSelected = false;
            this.updateControls();
        });
        this.moveButton = addButton(x + 158, y + 130, 80, 18, "gui.yutong_flag.move", b -> sendMove());
        this.stopButton = addButton(x + 14, y + 154, 68, 18, "gui.yutong_flag.stop",
                b -> sendAction(FlagAction.STOP));
        this.resetButton = addButton(x + 86, y + 154, 68, 18, "gui.yutong_flag.reset",
                b -> sendAction(FlagAction.RESET));
        this.refreshButton = addButton(x + 158, y + 154, 66, 18, "gui.yutong_flag.refresh",
                b -> sendAction(FlagAction.REQUEST_STATE));

        int rx = x + 252;
        FlagTransform transform = this.snapshot.transform();
        this.offsetXBox = transformBox(rx, y + 188, 76, transform.offsetX());
        this.offsetYBox = transformBox(rx + 90, y + 188, 76, transform.offsetY());
        this.offsetZBox = transformBox(rx + 180, y + 188, 76, transform.offsetZ());
        this.scaleBox = transformBox(rx, y + 226, 70, transform.scale());
        this.yawBox = transformBox(rx + 82, y + 226, 70, transform.yaw());
        this.pitchBox = transformBox(rx + 164, y + 226, 70, transform.pitch());
        this.rollBox = transformBox(rx + 246, y + 226, 70, transform.roll());

        // Staged mirror toggles live in the open space right of the preview.
        // They are submitted with the transform, never applied optimistically.
        this.mirrorHorizontalButton = addButton(rx + 150, y + 104, 82, 18, "gui.yutong_flag.mirror_h.off", b -> {
            this.mirrorHorizontal = !this.mirrorHorizontal;
            this.updateControls();
        });
        this.mirrorVerticalButton = addButton(rx + 238, y + 104, 88, 18, "gui.yutong_flag.mirror_v.off", b -> {
            this.mirrorVertical = !this.mirrorVertical;
            this.updateControls();
        });

        this.chooseLocalButton = addButton(rx, y + 250, 160, 18, "gui.yutong_flag.choose_local",
                b -> chooseLocalImage());
        this.uploadButton = addButton(rx + 166, y + 250, 160, 18, "gui.yutong_flag.upload",
                b -> startUpload());
        this.galleryButton = addButton(rx, y + 274, 160, 18, "gui.yutong_flag.gallery_position",
                b -> cycleGallery());
        this.applyGalleryButton = addButton(rx + 166, y + 274, 160, 18, "gui.yutong_flag.apply_gallery",
                b -> applyGalleryImage());
        this.applyTransformButton = addButton(rx, y + 298, 160, 18, "gui.yutong_flag.apply_transform",
                b -> applyCurrentTransform());
        this.clearImageButton = addButton(rx + 166, y + 298, 160, 18, "gui.yutong_flag.clear_image",
                b -> clearImage());
        this.updateControls();
    }

    private Button addButton(int x, int y, int width, int height, String key, Button.OnPress press) {
        Button button = Button.builder(Component.translatable(key), press).bounds(x, y, width, height).build();
        this.addRenderableWidget(button);
        return button;
    }

    private EditBox numberBox(int x, int y, int width, String labelKey, String value) {
        EditBox box = new EditBox(this.font, x, y, width, 16, Component.translatable(labelKey));
        box.setMaxLength(12);
        box.setFilter(text -> NUMBER_FILTER.matcher(text).matches());
        box.setValue(value);
        this.addRenderableWidget(box);
        return box;
    }

    private EditBox transformBox(int x, int y, int width, float value) {
        EditBox box = numberBox(x, y, width, "gui.yutong_flag.transform", Float.toString(value));
        this.transformBoxes.add(box);
        return box;
    }

    private void showTransform(FlagTransform transform) {
        if (this.transformBoxes.size() != 7) {
            return;
        }
        this.offsetXBox.setValue(Float.toString(transform.offsetX()));
        this.offsetYBox.setValue(Float.toString(transform.offsetY()));
        this.offsetZBox.setValue(Float.toString(transform.offsetZ()));
        this.scaleBox.setValue(Float.toString(transform.scale()));
        this.yawBox.setValue(Float.toString(transform.yaw()));
        this.pitchBox.setValue(Float.toString(transform.pitch()));
        this.rollBox.setValue(Float.toString(transform.roll()));
        FlagSymmetry symmetry = transform.symmetry();
        this.mirrorHorizontal = symmetry.mirrorsU();
        this.mirrorVertical = symmetry.mirrorsV();
    }

    private boolean writable() {
        return this.snapshot.allowed() && this.pendingUpload == null;
    }

    private void updateControls() {
        if (this.distanceBox == null) {
            return;
        }
        boolean writable = this.writable();
        this.distanceBox.setEditable(writable);
        this.durationBox.setEditable(writable);
        for (EditBox box : this.transformBoxes) {
            box.setEditable(writable);
        }
        this.upButton.setMessage(Component.translatable(this.upSelected
                ? "gui.yutong_flag.up.selected" : "gui.yutong_flag.up"));
        this.downButton.setMessage(Component.translatable(!this.upSelected
                ? "gui.yutong_flag.down.selected" : "gui.yutong_flag.down"));
        this.upButton.active = writable;
        this.downButton.active = writable;
        this.moveButton.active = writable;
        this.stopButton.active = writable;
        this.resetButton.active = writable;
        this.refreshButton.active = writable;
        this.chooseLocalButton.active = writable;
        this.uploadButton.active = writable && this.hasLocalPreview && this.localPngBytes != null;
        this.applyTransformButton.active = writable;
        this.mirrorHorizontalButton.active = writable;
        this.mirrorVerticalButton.active = writable;
        this.mirrorHorizontalButton.setMessage(Component.translatable(this.mirrorHorizontal
                ? "gui.yutong_flag.mirror_h.on" : "gui.yutong_flag.mirror_h.off"));
        this.mirrorVerticalButton.setMessage(Component.translatable(this.mirrorVertical
                ? "gui.yutong_flag.mirror_v.on" : "gui.yutong_flag.mirror_v.off"));
        this.clearImageButton.active = writable && (!this.snapshot.imageId().isEmpty() || this.hasLocalPreview);
        this.applyGalleryButton.active = writable && !this.galleryIds.isEmpty();
        this.galleryButton.active = !this.galleryIds.isEmpty();
        if (this.pendingUpload != null) {
            int percent = this.pendingUpload.totalChunks == 0 ? 100
                    : (int) (100L * this.pendingUpload.nextChunk / this.pendingUpload.totalChunks);
            this.uploadButton.setMessage(Component.translatable("gui.yutong_flag.uploading", percent));
        } else {
            this.uploadButton.setMessage(Component.translatable("gui.yutong_flag.upload"));
        }
        if (this.galleryIds.isEmpty()) {
            this.galleryButton.setMessage(Component.translatable("gui.yutong_flag.empty_gallery"));
        } else {
            this.galleryButton.setMessage(Component.translatable("gui.yutong_flag.gallery_position",
                    this.galleryIndex + 1, this.galleryIds.size()));
        }
    }

    private void sendMove() {
        double distance;
        double duration;
        try {
            distance = Double.parseDouble(this.distanceBox.getValue().trim());
            duration = Double.parseDouble(this.durationBox.getValue().trim());
        } catch (NumberFormatException exception) {
            this.lastResult = RequestResult.INVALID_PARAMS;
            return;
        }
        ModNetwork.sendToServer(new FlagActionRequestPacket(this.polePos,
                (this.upSelected ? FlagAction.MOVE_UP : FlagAction.MOVE_DOWN).ordinal(), distance, duration));
    }

    private void sendAction(FlagAction action) {
        ModNetwork.sendToServer(new FlagActionRequestPacket(this.polePos, action.ordinal(), 0.0D, 0.0D));
    }

    private FlagTransform readTransform() {
        try {
            float ox = Float.parseFloat(this.offsetXBox.getValue().trim());
            float oy = Float.parseFloat(this.offsetYBox.getValue().trim());
            float oz = Float.parseFloat(this.offsetZBox.getValue().trim());
            float scale = Float.parseFloat(this.scaleBox.getValue().trim());
            float yaw = Float.parseFloat(this.yawBox.getValue().trim());
            float pitch = Float.parseFloat(this.pitchBox.getValue().trim());
            float roll = Float.parseFloat(this.rollBox.getValue().trim());
            FlagTransform transform = new FlagTransform(ox, oy, oz, scale, yaw, pitch, roll,
                    FlagSymmetry.of(this.mirrorHorizontal, this.mirrorVertical));
            if (!Float.isFinite(ox) || !Float.isFinite(oy) || !Float.isFinite(oz) || !Float.isFinite(scale)
                    || !Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(roll)) {
                return null;
            }
            return transform;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void applyCurrentTransform() {
        FlagTransform transform = readTransform();
        if (transform == null) {
            this.lastResult = RequestResult.INVALID_PARAMS;
            return;
        }
        sendStyle(this.snapshot.imageId(), transform);
    }

    private void applyGalleryImage() {
        if (this.galleryIds.isEmpty()) {
            return;
        }
        FlagTransform transform = readTransform();
        if (transform == null) {
            this.lastResult = RequestResult.INVALID_PARAMS;
            return;
        }
        sendStyle(this.galleryIds.get(this.galleryIndex), transform);
    }

    private void cycleGallery() {
        if (!this.galleryIds.isEmpty()) {
            this.galleryIndex = (this.galleryIndex + 1) % this.galleryIds.size();
            this.previewGallery = true;
            this.updateControls();
        }
    }

    private void sendStyle(String imageId, FlagTransform transform) {
        this.showingLocalPreview = false;
        this.previewGallery = false;
        ModNetwork.sendStyleToServer(new FlagStylePacket(this.polePos, imageId, transform.offsetX(),
                transform.offsetY(), transform.offsetZ(), transform.scale(), transform.yaw(),
                transform.pitch(), transform.roll(), transform.symmetry()));
    }

    private void chooseLocalImage() {
        try {
            FileDialog dialog = new FileDialog((Frame) null, Component.translatable("gui.yutong_flag.choose_local").getString(),
                    FileDialog.LOAD);
            dialog.setFilenameFilter((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
            dialog.setVisible(true);
            String directory = dialog.getDirectory();
            String name = dialog.getFile();
            dialog.dispose();
            if (directory == null || name == null) {
                return;
            }
            File file = new File(directory, name);
            if (file.length() <= 0 || file.length() > LOCAL_UPLOAD_LIMIT) {
                this.lastResult = RequestResult.IMAGE_TOO_LARGE;
                return;
            }
            byte[] bytes = Files.readAllBytes(file.toPath());
            if (!isPng(bytes)) {
                this.lastResult = RequestResult.IMAGE_INVALID;
                return;
            }
            BufferedImage image = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0
                    || (long) image.getWidth() * image.getHeight() > 64L * 1024L * 1024L) {
                this.lastResult = RequestResult.IMAGE_INVALID;
                return;
            }
            this.localPngBytes = bytes;
            this.pendingUpload = null;
            this.hasLocalPreview = true;
            this.showingLocalPreview = true;
            this.previewGallery = false;
            ClientImageCache.putLocalPreview(image);
            this.updateControls();
        } catch (Exception exception) {
            this.lastResult = RequestResult.IMAGE_INVALID;
            this.updateControls();
        }
    }

    private static boolean isPng(byte[] bytes) {
        byte[] signature = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        if (bytes.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private void startUpload() {
        if (!this.writable() || this.localPngBytes == null || this.localPngBytes.length == 0) {
            return;
        }
        int total = (this.localPngBytes.length + ClientImageCache.CHUNK_BYTES - 1) / ClientImageCache.CHUNK_BYTES;
        this.pendingUpload = new PendingUpload(UUID.randomUUID(), this.localPngBytes.clone(), total);
        this.showingLocalPreview = true;
        this.previewGallery = false;
        this.updateControls();
    }

    /** Discard a staged local choice, and clear the server image too if one is actually stored. */
    private void clearImage() {
        boolean hadStoredImage = !this.snapshot.imageId().isEmpty();
        this.hasLocalPreview = false;
        this.showingLocalPreview = false;
        this.previewGallery = false;
        this.localPngBytes = null;
        this.pendingUpload = null;
        if (hadStoredImage) {
            FlagTransform transform = this.readTransform();
            if (transform == null) {
                this.lastResult = RequestResult.INVALID_PARAMS;
            } else {
                this.sendStyle("", transform);
            }
        }
        this.updateControls();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.pendingUpload == null) {
            return;
        }
        for (int sent = 0; sent < 4 && this.pendingUpload.nextChunk < this.pendingUpload.totalChunks; sent++) {
            int index = this.pendingUpload.nextChunk++;
            int from = index * ClientImageCache.CHUNK_BYTES;
            int to = Math.min(this.pendingUpload.bytes.length, from + ClientImageCache.CHUNK_BYTES);
            byte[] part = Arrays.copyOfRange(this.pendingUpload.bytes, from, to);
            ModNetwork.sendUploadToServer(new ImageUploadPacket(this.pendingUpload.transferId, this.polePos,
                    this.pendingUpload.totalChunks, index, part));
        }
        this.updateControls();
    }

    @Override
    public void onClose() {
        this.pendingUpload = null;
        super.onClose();
    }

    private static int panelX() {
        return Math.max(0, (Minecraft.getInstance().getWindow().getGuiScaledWidth() - PANEL_W) / 2);
    }

    private static int panelY() {
        return Math.max(0, (Minecraft.getInstance().getWindow().getGuiScaledHeight() - PANEL_H) / 2);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        int x = panelX();
        int y = panelY();
        graphics.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, BORDER);
        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, BG);
        graphics.fill(x + 12, y + 21, x + PANEL_W - 12, y + 22, BORDER);
        graphics.drawCenteredString(this.font, this.title, x + PANEL_W / 2, y + 8, ACCENT);

        int lx = x + 14;
        String name = this.snapshot.name().isEmpty() ? "-" : this.snapshot.name();
        graphics.drawString(this.font, tr("gui.yutong_flag.state.name") + ": " + name, lx, y + 29, VALUE, false);
        graphics.drawString(this.font, tr("gui.yutong_flag.state.activated") + ": "
                + tr(this.snapshot.activated() ? "gui.yutong_flag.yes" : "gui.yutong_flag.no")
                + "  |  " + tr("gui.yutong_flag.state.entity") + ": "
                + tr(this.snapshot.hasEntity() ? "gui.yutong_flag.yes" : "gui.yutong_flag.no"),
                lx, y + 43, this.snapshot.activated() ? OK_COLOR : MUTED, false);
        String current = this.snapshot.hasEntity() ? String.format(Locale.ROOT, "%.2f", this.snapshot.entityY()) : "-";
        graphics.drawString(this.font, tr("gui.yutong_flag.state.entity_y") + ": " + current + "  |  "
                + tr("gui.yutong_flag.state.target_y") + ": "
                + String.format(Locale.ROOT, "%.2f", this.snapshot.targetY()) + "  |  "
                + tr("gui.yutong_flag.state.moving") + ": "
                + tr(this.snapshot.isMoving() ? "gui.yutong_flag.yes" : "gui.yutong_flag.no"),
                lx, y + 57, VALUE, false);
        graphics.drawString(this.font, tr("gui.yutong_flag.state.default_y") + ": "
                + String.format(Locale.ROOT, "%.2f", this.snapshot.defaultY()) + "  |  "
                + tr("gui.yutong_flag.state.access") + ": "
                + tr(this.snapshot.allowed() ? "gui.yutong_flag.access.allowed" : "gui.yutong_flag.access.readonly"),
                lx, y + 71, this.snapshot.allowed() ? OK_COLOR : MUTED, false);
        graphics.fill(lx, y + 84, x + 238, y + 85, BORDER);
        label(graphics, lx, y + 94, "gui.yutong_flag.distance");
        label(graphics, x + 110, y + 94, "gui.yutong_flag.duration");

        int rx = x + 252;
        label(graphics, rx, y + 176, "gui.yutong_flag.offset");
        label(graphics, rx, y + 214, "gui.yutong_flag.scale");
        label(graphics, rx + 82, y + 214, "gui.yutong_flag.rotate_y");
        label(graphics, rx + 164, y + 214, "gui.yutong_flag.rotate_x");
        label(graphics, rx + 246, y + 214, "gui.yutong_flag.rotate_z");
        label(graphics, rx + 150, y + 88, "gui.yutong_flag.symmetry");
        this.renderPreview(graphics, rx, y + 28, 140, 140);

        int statusY = y + 324;
        if (this.pendingUpload != null) {
            graphics.drawString(this.font, tr("gui.yutong_flag.uploading",
                    (int) (100L * this.pendingUpload.nextChunk / this.pendingUpload.totalChunks)),
                    lx, statusY, ACCENT, false);
        } else if (this.showingLocalPreview && this.hasLocalPreview) {
            graphics.drawString(this.font, tr("gui.yutong_flag.local_ready"), lx, statusY, ACCENT, false);
        } else {
            String result = tr("gui.yutong_flag.result", tr("message.yutong_flag.result."
                    + this.lastResult.name().toLowerCase(Locale.ROOT)));
            graphics.drawString(this.font, result, lx, statusY,
                    this.lastResult == RequestResult.OK ? OK_COLOR : ERROR_COLOR, false);
        }
        String hint = this.snapshot.allowed()
                ? tr("gui.yutong_flag.server_note")
                : tr("gui.yutong_flag.readonly_hint", tr("message.yutong_flag.result."
                        .concat(this.snapshot.reason().name().toLowerCase(Locale.ROOT))));
        graphics.drawString(this.font, hint, lx, y + 340, MUTED, false);
        super.render(graphics, mouseX, mouseY, partialTicks);
    }

    private void renderPreview(GuiGraphics graphics, int bx, int by, int boxWidth, int boxHeight) {
        graphics.fill(bx - 1, by - 1, bx + boxWidth + 1, by + boxHeight + 1, BORDER);
        graphics.fill(bx, by, bx + boxWidth, by + boxHeight, 0xFF1D2938);
        for (int cy = 0; cy < boxHeight; cy += 10) {
            for (int cx = 0; cx < boxWidth; cx += 10) {
                if (((cx / 10) + (cy / 10)) % 2 == 0) {
                    graphics.fill(bx + cx, by + cy, Math.min(bx + boxWidth, bx + cx + 10),
                            Math.min(by + boxHeight, by + cy + 10), 0xFF2A3A4E);
                }
            }
        }
        ResourceLocation texture;
        int texWidth;
        int texHeight;
        if (this.showingLocalPreview && this.hasLocalPreview && ClientImageCache.has(ClientImageCache.LOCAL_PREVIEW)) {
            ClientImageCache.TrackedTexture local = ClientImageCache.get(ClientImageCache.LOCAL_PREVIEW);
            texture = local.location();
            texWidth = local.width();
            texHeight = local.height();
        } else {
            String previewId = this.snapshot.imageId();
            if (this.previewGallery && !this.galleryIds.isEmpty()) {
                previewId = this.galleryIds.get(this.galleryIndex);
            }
            if (previewId.isEmpty()) {
                graphics.drawCenteredString(this.font, Component.translatable("gui.yutong_flag.no_image"),
                        bx + boxWidth / 2, by + boxHeight / 2 - 12, MUTED);
                graphics.drawCenteredString(this.font, Component.translatable("gui.yutong_flag.no_image_hint"),
                        bx + boxWidth / 2, by + boxHeight / 2 + 2, MUTED);
                return;
            } else {
                ClientImageCache.TrackedTexture stored = ClientImageCache.get(previewId);
                if (stored == null) {
                    graphics.drawCenteredString(this.font, Component.translatable("gui.yutong_flag.loading_image"),
                            bx + boxWidth / 2, by + boxHeight / 2 - 4, MUTED);
                    return;
                }
                texture = stored.location();
                texWidth = stored.width();
                texHeight = stored.height();
            }
        }
        float factor = Math.min((boxWidth - 8) / (float) texWidth, (boxHeight - 8) / (float) texHeight);
        int drawWidth = Math.max(1, Math.min(boxWidth, Math.round(texWidth * factor)));
        int drawHeight = Math.max(1, Math.min(boxHeight, Math.round(texHeight * factor)));
        int dx = bx + (boxWidth - drawWidth) / 2;
        int dy = by + (boxHeight - drawHeight) / 2;
        graphics.blit(texture, dx, dy, drawWidth, drawHeight, 0.0F, 0.0F, texWidth, texHeight,
                texWidth, texHeight);
    }

    private static void label(GuiGraphics graphics, int x, int y, String key) {
        graphics.drawString(Minecraft.getInstance().font, Component.translatable(key), x, y, LABEL, false);
    }

    private static String tr(String key, Object... arguments) {
        return Component.translatable(key, arguments).getString();
    }
}
