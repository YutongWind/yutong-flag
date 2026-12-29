package com.yutong.flag.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.yutong.flag.logic.FlagAction;
import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagConsoleInputs;
import com.yutong.flag.logic.FlagRedstoneAction;
import com.yutong.flag.logic.FlagRedstoneRule;
import com.yutong.flag.logic.FlagGuiDraft;
import com.yutong.flag.logic.FlagGallerySelection;
import com.yutong.flag.logic.FlagNameTable;
import com.yutong.flag.logic.FlagScreenFit;
import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.LocalImageGallery;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.network.FlagActionRequestPacket;
import com.yutong.flag.network.FlagStylePacket;
import com.yutong.flag.network.ImageUploadPacket;
import com.yutong.flag.network.ModNetwork;
import com.yutong.flag.network.FlagRedstonePacket;
import com.yutong.flag.network.FlagPanelBindPacket;
import com.yutong.flag.network.FlagRenamePacket;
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
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.lwjgl.glfw.GLFW;

/**
 * Server-authoritative console. Only a local PNG preview is optimistic; motion,
 * texture selection and transforms change visually after a successful server sync.
 */
@OnlyIn(Dist.CLIENT)
public class FlagControlScreen extends Screen {
    /** Keep the integrated server ticking so console actions execute while this screen is open. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final int PANEL_W = 600;
    private static final int PANEL_H = 384;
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
    private static final long LOCAL_PREVIEW_MAX_PIXELS = 64L * 1024L * 1024L;
    /** UI drafts and the latest gallery stay client-side only; a logout/session change clears both. */
    private static final Map<String, FlagGuiDraft> DRAFTS = new HashMap<>();
    /** Last successful authorized server view per physical core, shared by core/panel consoles. */
    private static final Map<String, FlagSnapshot> AUTHORITATIVE = new HashMap<>();
    private static List<String> GALLERY_IDS = List.of();
    /** Native-picked paths, completely separate from the server's content-addressed gallery. */
    private static final LocalImageGallery LOCAL_GALLERY = new LocalImageGallery();

    private final ControlTarget target;
    private final boolean bound;
    private final int panelHand;
    private FlagGuiDraft draft;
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
    private FlagAmplitudeSlider amplitudeSlider;
    private final List<EditBox> transformBoxes = new ArrayList<>();
    private Button upButton;
    private Button downButton;
    private Button moveButton;
    private Button stopButton;
    private Button resetButton;
    private Button refreshButton;
    private Button chooseLocalButton;
    private Button uploadButton;
    private Button localGalleryButton;
    private Button localRemoveButton;
    private Button galleryButton;
    private Button applyGalleryButton;
    private Button applyTransformButton;
    private Button clearImageButton;
    private Button applyWaveButton;
    private Button mirrorHorizontalButton;
    private Button mirrorVerticalButton;
    private Button visibilityButton;
    private byte[] localPngBytes;
    private boolean hasLocalPreview;
    private boolean showingLocalPreview;
    private PendingUpload pendingUpload;
    private boolean redstonePage;
    private Button pageButton;
    private Button risingButton;
    private Button fallingButton;
    private Button saveRedstoneButton;
    private final List<EditBox> redstoneBoxes = new ArrayList<>();
    private EditBox panelNameBox;
    private Button bindPanelButton;
    private boolean renaming;
    private boolean renamePending;
    private String renameName = "";
    private EditBox renameBox;
    private Button renameButton;
    private Button renameConfirmButton;
    private Button renameCancelButton;
    /** Modal gallery browser; when non-null it owns all input and rendering for this screen. */
    private ImagePickerOverlay picker;

    private static final class PendingUpload {
        final UUID transferId;
        final byte[] bytes;
        final FlagTransform transform;
        final int totalChunks;
        int nextChunk;

        PendingUpload(UUID transferId, byte[] bytes, FlagTransform transform, int totalChunks) {
            this.transferId = transferId;
            this.bytes = bytes;
            this.transform = transform;
            this.totalChunks = totalChunks;
        }
    }

    private record LocalPng(Path path, byte[] bytes, BufferedImage image, RequestResult result) {
    }

    public FlagControlScreen(ControlTarget target, FlagSnapshot snapshot, boolean bound, int panelHand) {
        super(Component.translatable("gui.yutong_flag.title"));
        this.target = target;
        this.snapshot = snapshot;
        this.bound = bound;
        this.panelHand = panelHand;
        this.lastResult = snapshot.reason();
        acceptAuthoritative(target, snapshot);
        String key = sessionKey(target);
        this.draft = DRAFTS.computeIfAbsent(key, ignored -> newDraft(snapshot));
    }

    private static String sessionKey(ControlTarget target) {
        return target.dimension() + "|" + target.pos().asLong() + "|" + (target.remote() ? "remote" : "core");
    }

    private static String authorityKey(ControlTarget target) {
        return target.dimension() + "|" + target.pos().asLong();
    }

    private static FlagGuiDraft newDraft(FlagSnapshot view) {
        FlagGuiDraft fresh = new FlagGuiDraft(view.transform(), view.redstoneRule());
        fresh.adoptCommittedInputs(FlagConsoleInputs.DEFAULT, view.consoleInputs());
        fresh.updateGallery(GALLERY_IDS);
        if (!view.imageId().isEmpty()) { fresh.adoptCommittedImage(view.imageId()); }
        return fresh;
    }

    private static boolean adoptCommitted(FlagGuiDraft draft, FlagSnapshot previous, FlagSnapshot current) {
        boolean changed = draft.adoptCommittedTransform(previous.transform(), current.transform());
        changed |= draft.adoptCommittedRedstone(previous.redstoneRule(), current.redstoneRule());
        changed |= draft.adoptCommittedInputs(previous.consoleInputs(), current.consoleInputs());
        if (!previous.imageId().equals(current.imageId())) { changed |= draft.adoptCommittedImage(current.imageId()); }
        return changed;
    }

    /**
     * Fold a committed server change into both core/panel drafts, touching only fields
     * which changed in this transition. A different flag UUID means a new system at
     * the same address: old drafts must not leak into the replacement core.
     */
    private static boolean acceptAuthoritative(ControlTarget target, FlagSnapshot fresh) {
        if (target == null || !target.isBound() || fresh == null || !fresh.allowed()) { return false; }
        String key = authorityKey(target);
        FlagSnapshot previous = AUTHORITATIVE.put(key, fresh);
        boolean changed = false;
        if (previous == null || !previous.flagId().equals(fresh.flagId())) {
            for (boolean remote : new boolean[] {false, true}) {
                String draftKey = key + "|" + (remote ? "remote" : "core");
                if (DRAFTS.containsKey(draftKey)) {
                    DRAFTS.put(draftKey, newDraft(fresh));
                    changed = true;
                }
            }
            return changed;
        }
        for (boolean remote : new boolean[] {false, true}) {
            FlagGuiDraft draft = DRAFTS.get(key + "|" + (remote ? "remote" : "core"));
            if (draft != null) { changed |= adoptCommitted(draft, previous, fresh); }
        }
        return changed;
    }

    /** Called by the client session event on logout so no values leak into another world/session. */
    public static void clearSessionState() {
        DRAFTS.clear();
        AUTHORITATIVE.clear();
        GALLERY_IDS = List.of();
        LOCAL_GALLERY.clear();
    }

    public boolean matches(ControlTarget target) {
        return this.target.equals(target);
    }

    /** Called from the client packet handler on the render thread. */
    public void applyServerSync(FlagSnapshot newSnapshot, RequestResult newResult, UUID uploadId) {
        boolean changed = newResult == RequestResult.OK && acceptAuthoritative(this.target, newSnapshot);
        this.snapshot = newSnapshot;
        this.lastResult = newResult;
        // Only the reply to this exact upload finishes it. Refresh/motion/style replies
        // and broadcasts for another transfer never cancel or replace the operator's draft.
        if (this.pendingUpload != null && this.pendingUpload.transferId.equals(uploadId)) {
            if (newResult == RequestResult.OK) {
                this.dropStagedLocal();
            } else {
                this.showingLocalPreview = LOCAL_GALLERY.active() && this.hasLocalPreview;
            }
            this.pendingUpload = null;
        }
        FlagGuiDraft current = DRAFTS.get(sessionKey(this.target));
        if (current != null && current != this.draft) {
            this.draft = current;
            changed = true;
        }
        if (changed) { this.rebuildWidgets(); } else { this.updateControls(); }
    }

    /** Replies update drafts even if the actor closed this menu before the packet arrived. */
    public static void receiveStateSync(ControlTarget target, FlagSnapshot snapshot, RequestResult result, UUID uploadId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof FlagControlScreen screen && screen.matches(target)) {
            screen.applyServerSync(snapshot, result, uploadId);
            return;
        }
        boolean changed = result == RequestResult.OK && acceptAuthoritative(target, snapshot);
        if (changed && minecraft.screen instanceof FlagControlScreen other) {
            FlagGuiDraft shared = DRAFTS.get(sessionKey(other.target));
            if (shared != null) { other.draft = shared; }
            other.rebuildWidgets();
        }
    }

    public void applyPanelBindResult(RequestResult result) {
        this.lastResult = result;
        this.updateControls();
    }

    public void applyRenameResult(RequestResult result, String currentName) {
        if (!this.renaming) {
            this.lastResult = result;
            this.updateControls();
            return;
        }
        this.renamePending = false;
        this.lastResult = result;
        if (result == RequestResult.OK) {
            this.renaming = false;
            this.renameName = currentName == null ? "" : currentName;
            this.renameBox = null;
            this.renameButton = null;
            this.renameConfirmButton = null;
            this.renameCancelButton = null;
            this.rebuildWidgets();
            return;
        }
        // A rejected rename, including NAME_TAKEN, leaves the typed text in place for correction.
        this.updateControls();
    }

    public void applyGallery(List<String> ids) {
        GALLERY_IDS = List.copyOf(ids);
        for (FlagGuiDraft draft : DRAFTS.values()) { draft.updateGallery(GALLERY_IDS); }
        if (this.picker != null && this.picker.source() == ImagePickerOverlay.Source.SERVER) {
            this.picker.setItems(GALLERY_IDS);
        }
        this.updateControls();
    }

    @Override
    protected void init() {
        // Widgets live in the fixed 600x384 design canvas. render() and the mouse
        // overrides apply the same fit transform, so no control changes meaning when scaled.
        int x = 0;
        int y = 0;
        if (this.redstonePage) {
            this.initRedstonePage(x, y);
            return;
        }
        this.restoreLocalSelectionIfNeeded();
        this.distanceBox = numberBox(x + 14, y + 106, 80, "gui.yutong_flag.distance", this.draft.distance());
        this.distanceBox.setResponder(this.draft::setDistance);
        this.durationBox = numberBox(x + 110, y + 106, 80, "gui.yutong_flag.duration", this.draft.duration());
        this.durationBox.setResponder(this.draft::setDuration);
        this.upButton = addButton(x + 14, y + 130, 68, 18, "gui.yutong_flag.up.selected", b -> {
            this.draft.setMoveUp(true);
            this.updateControls();
        });
        this.downButton = addButton(x + 86, y + 130, 68, 18, "gui.yutong_flag.down", b -> {
            this.draft.setMoveUp(false);
            this.updateControls();
        });
        this.moveButton = addButton(x + 158, y + 130, 80, 18, "gui.yutong_flag.move", b -> sendMove());
        this.stopButton = addButton(x + 14, y + 154, 68, 18, "gui.yutong_flag.stop",
                b -> sendAction(FlagAction.STOP));
        this.resetButton = addButton(x + 86, y + 154, 68, 18, "gui.yutong_flag.reset",
                b -> sendAction(FlagAction.RESET));
        this.refreshButton = addButton(x + 158, y + 154, 66, 18, "gui.yutong_flag.refresh",
                b -> sendAction(FlagAction.REQUEST_STATE));
        if (this.renaming) {
            EditBox name = new EditBox(this.font, x + 14, y + 24, 124, 16,
                    Component.translatable("gui.yutong_flag.rename"));
            name.setMaxLength(32);
            name.setValue(this.renameName);
            name.setResponder(value -> this.renameName = value);
            this.renameBox = name;
            this.addRenderableWidget(name);
            this.setInitialFocus(name);
            this.renameConfirmButton = addButton(x + 142, y + 24, 46, 16,
                    "gui.yutong_flag.rename_confirm", b -> submitRename());
            this.renameCancelButton = addButton(x + 192, y + 24, 44, 16,
                    "gui.yutong_flag.rename_cancel", b -> cancelRename());
        } else {
            this.renameButton = addButton(x + 178, y + 25, 58, 16,
                    "gui.yutong_flag.rename", b -> startRename());
        }

        int rx = x + 252;
        this.offsetXBox = transformBox(rx, y + 188, 76, 0);
        this.offsetYBox = transformBox(rx + 90, y + 188, 76, 1);
        this.offsetZBox = transformBox(rx + 180, y + 188, 76, 2);
        this.scaleBox = transformBox(rx, y + 226, 70, 3);
        this.yawBox = transformBox(rx + 82, y + 226, 70, 4);
        this.pitchBox = transformBox(rx + 164, y + 226, 70, 5);
        this.rollBox = transformBox(rx + 246, y + 226, 70, 6);

        // Four fixed notches, restored from the staged draft. The button below only
        // applies the selected amount; "Apply transform" also carries it in the pose.
        this.amplitudeSlider = new FlagAmplitudeSlider(x + 14, y + 190, 224, 18,
                this.draft.waveDetentIndex(), index -> {
                    this.draft.setWaveDetentIndex(index);
                    this.updateControls();
                });
        this.addRenderableWidget(this.amplitudeSlider);
        this.applyWaveButton = addButton(x + 98, y + 190, 140, 18, "gui.yutong_flag.apply_wave",
                b -> applyWaveAmplitude());
        // The slider fills the former numeric-box row; the dedicated action sits underneath.
        this.applyWaveButton.setX(x + 14);
        this.applyWaveButton.setY(y + 234);
        this.applyWaveButton.setWidth(224);

        // Staged mirror toggles live in the open space right of the preview.
        // They are submitted with the transform, never applied optimistically.
        this.mirrorHorizontalButton = addButton(rx + 150, y + 104, 82, 18, "gui.yutong_flag.mirror_h.off", b -> {
            this.draft.toggleMirrorHorizontal();
            this.updateControls();
        });
        this.mirrorVerticalButton = addButton(rx + 238, y + 104, 88, 18, "gui.yutong_flag.mirror_v.off", b -> {
            this.draft.toggleMirrorVertical();
            this.updateControls();
        });
        this.visibilityButton = addButton(x + 14, y + 280, 112, 18, "gui.yutong_flag.show",
                b -> sendAction(this.snapshot.visible() ? FlagAction.HIDE : FlagAction.SHOW));

        this.chooseLocalButton = addButton(rx, y + 250, 160, 18, "gui.yutong_flag.choose_local",
                b -> chooseLocalImages());
        this.uploadButton = addButton(rx + 166, y + 250, 160, 18, "gui.yutong_flag.upload",
                b -> startUpload());
        this.localGalleryButton = addButton(rx, y + 274, 160, 18, "gui.yutong_flag.local_gallery_position",
                b -> openLocalPicker());
        this.localRemoveButton = addButton(rx + 166, y + 274, 160, 18, "gui.yutong_flag.local_remove",
                b -> removeLocalSelection());
        this.galleryButton = addButton(rx, y + 298, 160, 18, "gui.yutong_flag.gallery_position",
                b -> openServerPicker());
        this.applyGalleryButton = addButton(rx + 166, y + 298, 160, 18, "gui.yutong_flag.apply_gallery",
                b -> applyGalleryImage());
        this.applyTransformButton = addButton(rx, y + 322, 160, 18, "gui.yutong_flag.apply_transform",
                b -> applyCurrentTransform());
        this.clearImageButton = addButton(rx + 166, y + 322, 160, 18, "gui.yutong_flag.clear_image",
                b -> clearImage());
        this.pageButton = addButton(rx + 150, y + 132, 176, 18, "gui.yutong_flag.redstone.open", b -> {
            this.redstonePage = true;
            this.rebuildWidgets();
        });
        if (this.panelHand >= 0) {
            EditBox name = new EditBox(this.font, x + 14, y + 365, 294, 16, Component.translatable("gui.yutong_flag.panel.bind_hint"));
            name.setMaxLength(32);
            name.setHint(Component.translatable("gui.yutong_flag.panel.bind_hint").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            name.setValue(this.draft.panelName());
            name.setResponder(this.draft::setPanelName);
            this.panelNameBox = name;
            this.addRenderableWidget(name);
            this.bindPanelButton = addButton(x + 316, y + 364, 140, 18, "gui.yutong_flag.panel.bind", b -> {
                this.draft.setPanelName(name.getValue());
                ModNetwork.sendPanelBindToServer(new FlagPanelBindPacket(this.panelHand, name.getValue()));
            });
        }
        this.updateControls();
    }

    private void initRedstonePage(int x, int y) {
        this.redstoneBoxes.clear();
        this.risingButton = addButton(x + 14, y + 112, 120, 18, "gui.yutong_flag.redstone.action.none", b -> {
            this.draft.cycleRisingAction();
            this.updateControls();
        });
        this.fallingButton = addButton(x + 14, y + 168, 120, 18, "gui.yutong_flag.redstone.action.none", b -> {
            this.draft.cycleFallingAction();
            this.updateControls();
        });
        this.risingDistanceBox = redstoneBox(x + 148, y + 114, 84, "gui.yutong_flag.redstone.distance", this.draft.risingDistance(), this.draft::setRisingDistance);
        this.risingDurationBox = redstoneBox(x + 240, y + 114, 84, "gui.yutong_flag.redstone.duration", this.draft.risingDuration(), this.draft::setRisingDuration);
        this.fallingDistanceBox = redstoneBox(x + 148, y + 170, 84, "gui.yutong_flag.redstone.distance", this.draft.fallingDistance(), this.draft::setFallingDistance);
        this.fallingDurationBox = redstoneBox(x + 240, y + 170, 84, "gui.yutong_flag.redstone.duration", this.draft.fallingDuration(), this.draft::setFallingDuration);
        this.saveRedstoneButton = addButton(x + 14, y + 222, 180, 18, "gui.yutong_flag.redstone.save", b -> {
            FlagRedstoneRule rule = this.draft.parseRedstoneRule();
            if (rule == null) {
                this.lastResult = RequestResult.INVALID_PARAMS;
                return;
            }
            ModNetwork.sendRedstoneToServer(FlagRedstonePacket.of(this.target, rule));
        });
        this.pageButton = addButton(x + 408, y + 222, 178, 18, "gui.yutong_flag.redstone.close", b -> {
            this.redstonePage = false;
            this.rebuildWidgets();
        });
        this.updateControls();
    }

    private EditBox risingDistanceBox;
    private EditBox risingDurationBox;
    private EditBox fallingDistanceBox;
    private EditBox fallingDurationBox;

    private EditBox redstoneBox(int x, int y, int width, String labelKey, String value, java.util.function.Consumer<String> responder) {
        EditBox box = numberBox(x, y, width, labelKey, value);
        box.setResponder(responder);
        this.redstoneBoxes.add(box);
        return box;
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

    private EditBox transformBox(int x, int y, int width, int index) {
        EditBox box = numberBox(x, y, width, "gui.yutong_flag.transform", this.draft.transformField(index));
        box.setResponder(value -> this.draft.setTransformField(index, value));
        this.transformBoxes.add(box);
        return box;
    }

    private boolean writable() {
        return this.snapshot.allowed() && this.pendingUpload == null;
    }

    private void updateControls() {
        if (this.redstonePage) {
            this.updateRedstoneControls();
            return;
        }
        if (this.distanceBox == null) {
            return;
        }
        boolean writable = this.writable();
        this.distanceBox.setEditable(writable);
        this.durationBox.setEditable(writable);
        this.amplitudeSlider.active = writable;
        for (EditBox box : this.transformBoxes) {
            box.setEditable(writable);
        }
        this.upButton.setMessage(Component.translatable(this.draft.moveUp()
                ? "gui.yutong_flag.up.selected" : "gui.yutong_flag.up"));
        this.downButton.setMessage(Component.translatable(!this.draft.moveUp()
                ? "gui.yutong_flag.down.selected" : "gui.yutong_flag.down"));
        this.upButton.active = writable;
        this.downButton.active = writable;
        this.moveButton.active = writable;
        this.stopButton.active = writable;
        this.resetButton.active = writable;
        this.refreshButton.active = this.pendingUpload == null;
        if (this.pageButton != null) { this.pageButton.active = this.pendingUpload == null; }
        if (this.bindPanelButton != null) { this.bindPanelButton.active = this.pendingUpload == null; }
        if (this.renameButton != null) { this.renameButton.active = writable && !this.renaming; }
        if (this.renameBox != null) {
            boolean editable = writable && this.renaming && !this.renamePending;
            this.renameBox.setEditable(editable);
            if (this.renameConfirmButton != null) { this.renameConfirmButton.active = editable; }
            if (this.renameCancelButton != null) { this.renameCancelButton.active = this.renaming; }
        }
        this.chooseLocalButton.active = writable;
        this.uploadButton.active = writable && this.snapshot.canUpload()
                && LOCAL_GALLERY.active() && this.hasLocalPreview && this.localPngBytes != null;
        this.applyTransformButton.active = writable;
        this.applyWaveButton.active = writable;
        this.mirrorHorizontalButton.active = writable;
        this.mirrorVerticalButton.active = writable;
        this.visibilityButton.active = writable;
        this.visibilityButton.setMessage(Component.translatable(this.snapshot.visible()
                ? "gui.yutong_flag.hide" : "gui.yutong_flag.show"));
        this.mirrorHorizontalButton.setMessage(Component.translatable(this.draft.mirrorsHorizontal()
                ? "gui.yutong_flag.mirror_h.on" : "gui.yutong_flag.mirror_h.off"));
        this.mirrorVerticalButton.setMessage(Component.translatable(this.draft.mirrorsVertical()
                ? "gui.yutong_flag.mirror_v.on" : "gui.yutong_flag.mirror_v.off"));
        this.clearImageButton.active = writable && (!this.snapshot.imageId().isEmpty()
                || (LOCAL_GALLERY.active() && this.hasLocalPreview));
        this.applyGalleryButton.active = writable && !GALLERY_IDS.isEmpty() && !this.draft.selectedGalleryId().isEmpty();
        this.galleryButton.active = this.pendingUpload == null && !GALLERY_IDS.isEmpty();
        this.localGalleryButton.active = this.pendingUpload == null && !LOCAL_GALLERY.isEmpty();
        this.localRemoveButton.active = this.pendingUpload == null && !LOCAL_GALLERY.isEmpty()
                && LOCAL_GALLERY.selected() != null;
        if (this.pendingUpload != null) {
            int percent = this.pendingUpload.totalChunks == 0 ? 100
                    : (int) (100L * this.pendingUpload.nextChunk / this.pendingUpload.totalChunks);
            this.uploadButton.setMessage(Component.translatable("gui.yutong_flag.uploading", percent));
        } else {
            this.uploadButton.setMessage(Component.translatable("gui.yutong_flag.upload"));
        }
        if (GALLERY_IDS.isEmpty()) {
            this.galleryButton.setMessage(Component.translatable("gui.yutong_flag.empty_gallery"));
        } else {
            this.galleryButton.setMessage(Component.translatable("gui.yutong_flag.open_gallery", GALLERY_IDS.size()));
        }
        if (LOCAL_GALLERY.isEmpty()) {
            this.localGalleryButton.setMessage(Component.translatable("gui.yutong_flag.empty_local_gallery"));
        } else {
            this.localGalleryButton.setMessage(Component.translatable("gui.yutong_flag.open_local_gallery", LOCAL_GALLERY.size()));
        }
    }

    private void updateRedstoneControls() {
        if (this.risingButton == null) { return; }
        boolean editable = this.snapshot.allowed() && this.pendingUpload == null;
        this.risingButton.active = editable;
        this.fallingButton.active = editable;
        this.saveRedstoneButton.active = editable;
        for (EditBox box : this.redstoneBoxes) { box.setEditable(editable); }
        FlagRedstoneAction rising = FlagRedstoneAction.fromId(this.draft.risingAction());
        FlagRedstoneAction falling = FlagRedstoneAction.fromId(this.draft.fallingAction());
        this.risingButton.setMessage(Component.translatable("gui.yutong_flag.redstone.action." + rising.name().toLowerCase(Locale.ROOT)));
        this.fallingButton.setMessage(Component.translatable("gui.yutong_flag.redstone.action." + falling.name().toLowerCase(Locale.ROOT)));
        this.risingDistanceBox.setEditable(editable && rising.needsPlan());
        this.risingDurationBox.setEditable(editable && rising.needsPlan());
        this.fallingDistanceBox.setEditable(editable && falling.needsPlan());
        this.fallingDurationBox.setEditable(editable && falling.needsPlan());
        if (this.pageButton != null) { this.pageButton.active = this.pendingUpload == null; }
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
        ModNetwork.sendToServer(new FlagActionRequestPacket(this.target,
                (this.draft.moveUp() ? FlagAction.MOVE_UP : FlagAction.MOVE_DOWN).ordinal(), distance, duration));
    }

    private void startRename() {
        if (!this.writable() || this.renaming) { return; }
        this.renaming = true;
        this.renamePending = false;
        this.renameName = this.snapshot.name();
        this.rebuildWidgets();
    }

    private void cancelRename() {
        if (!this.renaming) { return; }
        this.renaming = false;
        this.renamePending = false;
        this.renameBox = null;
        this.renameButton = null;
        this.renameConfirmButton = null;
        this.renameCancelButton = null;
        this.rebuildWidgets();
    }

    private void submitRename() {
        if (!this.renaming || this.renamePending || this.renameBox == null) { return; }
        String requested = this.renameName.trim();
        if (!FlagNameTable.validName(requested)) {
            this.lastResult = RequestResult.INVALID_PARAMS;
            this.updateControls();
            return;
        }
        if (requested.equals(this.snapshot.name())) {
            this.lastResult = RequestResult.OK;
            this.cancelRename();
            return;
        }
        this.renameName = requested;
        this.renamePending = true;
        this.lastResult = RequestResult.OK;
        ModNetwork.sendRenameToServer(new FlagRenamePacket(this.target, requested));
        this.updateControls();
    }

    private void sendAction(FlagAction action) {
        ModNetwork.sendToServer(new FlagActionRequestPacket(this.target, action.ordinal(), 0.0D, 0.0D));
    }

    private FlagTransform readTransform() {
        return this.draft.parseTransform();
    }

    private void applyCurrentTransform() {
        FlagTransform transform = readTransform();
        if (transform == null) {
            this.lastResult = RequestResult.INVALID_PARAMS;
            return;
        }
        sendStyle(this.snapshot.imageId(), transform, false);
    }

    private void applyGalleryImage() {
        String selected = this.draft.selectedGalleryId();
        if (selected.isEmpty() || !GALLERY_IDS.contains(selected)) {
            return;
        }
        FlagTransform transform = readTransform();
        if (transform == null) {
            this.lastResult = RequestResult.INVALID_PARAMS;
            return;
        }
        sendStyle(selected, transform, true);
    }

    /** Only the flutter strength changes; the server keeps the stored pose, mirrors and image. */
    private void applyWaveAmplitude() {
        Float amplitude = this.draft.parseWaveAmplitude();
        if (amplitude == null) {
            this.lastResult = RequestResult.INVALID_PARAMS;
            this.updateControls();
            return;
        }
        sendStyle(this.snapshot.imageId(), this.snapshot.transform().withWaveAmplitude(amplitude), false);
    }

    /** Opens the modal grid; choosing a thumbnail stages a preview and never submits it. */
    private void openServerPicker() {
        if (this.pendingUpload != null || GALLERY_IDS.isEmpty()) { return; }
        this.setFocused(null);
        this.picker = new ImagePickerOverlay(ImagePickerOverlay.Source.SERVER, GALLERY_IDS,
                this.draft.selectedGalleryId(), new ImagePickerOverlay.Handler() {
                    @Override
                    public void onPicked(ImagePickerOverlay.Source source, String key) {
                        picker = null;
                        if (FlagGallerySelection.select(draft, GALLERY_IDS, key)) {
                            dropStagedLocal();
                            lastResult = RequestResult.OK;
                        }
                        updateControls();
                    }

                    @Override
                    public void onCancelled() {
                        picker = null;
                        updateControls();
                    }
                });
        this.updateControls();
    }

    private void openLocalPicker() {
        if (this.pendingUpload != null || LOCAL_GALLERY.isEmpty()) { return; }
        List<String> keys = new ArrayList<>();
        for (Path path : LOCAL_GALLERY.paths()) {
            keys.add(path.toAbsolutePath().normalize().toString());
        }
        Path selected = LOCAL_GALLERY.selected();
        String selectedKey = selected == null ? "" : selected.toAbsolutePath().normalize().toString();
        this.setFocused(null);
        this.picker = new ImagePickerOverlay(ImagePickerOverlay.Source.LOCAL, keys, selectedKey,
                new ImagePickerOverlay.Handler() {
                    @Override
                    public void onPicked(ImagePickerOverlay.Source source, String key) {
                        picker = null;
                        previewPickedLocal(key);
                        updateControls();
                    }

                    @Override
                    public void onCancelled() {
                        picker = null;
                        updateControls();
                    }
                });
        this.updateControls();
    }

    /** Forget only the session's staged file; the path stays available in the local shelf. */
    private void dropStagedLocal() {
        this.localPngBytes = null;
        this.hasLocalPreview = false;
        this.showingLocalPreview = false;
        LOCAL_GALLERY.deactivate();
    }

    private void stageLocalPreview(LocalPng loaded) {
        this.localPngBytes = loaded.bytes();
        this.hasLocalPreview = true;
        this.showingLocalPreview = true;
        this.pendingUpload = null;
        this.draft.setPreviewGallery(false);
        ClientImageCache.putLocalPreview(loaded.image());
    }

    private void restoreLocalSelectionIfNeeded() {
        if (!LOCAL_GALLERY.active() || this.hasLocalPreview) { return; }
        Path selected = LOCAL_GALLERY.selected();
        LocalPng loaded = selected == null ? null : readLocalPng(selected);
        if (loaded == null || loaded.result() != RequestResult.OK) {
            this.dropStagedLocal();
            this.lastResult = loaded == null ? RequestResult.IMAGE_INVALID : loaded.result();
            return;
        }
        this.stageLocalPreview(loaded);
    }

    private void sendStyle(String imageId, FlagTransform transform, boolean appliesImage) {
        // A staged local file is a separate, unsent choice. Submitting a style discards
        // that preview, but never resets any typed numeric/mirror setting.
        this.dropStagedLocal();
        this.draft.setPreviewGallery(false);
        ModNetwork.sendStyleToServer(new FlagStylePacket(this.target, imageId, transform.offsetX(),
                transform.offsetY(), transform.offsetZ(), transform.scale(), transform.yaw(),
                transform.pitch(), transform.roll(), transform.waveAmplitude(), transform.symmetry(), appliesImage));
    }

    private void chooseLocalImages() {
        if (!this.writable()) { return; }
        List<File> picked;
        try {
            picked = NativeImageChooser.pickPngFiles(
                    Component.translatable("gui.yutong_flag.choose_local").getString());
        } catch (java.io.IOException | RuntimeException exception) {
            this.lastResult = RequestResult.IMAGE_INVALID;
            this.updateControls();
            return;
        }
        if (picked.isEmpty()) { return; }
        List<Path> valid = new java.util.ArrayList<>();
        RequestResult firstError = RequestResult.OK;
        for (File file : picked) {
            if (file == null || file.isDirectory()) {
                if (firstError == RequestResult.OK) { firstError = RequestResult.IMAGE_INVALID; }
                continue;
            }
            LocalPng loaded = readLocalPng(file.toPath());
            if (loaded.result() == RequestResult.OK) {
                valid.add(loaded.path());
            } else if (firstError == RequestResult.OK) {
                firstError = loaded.result();
            }
        }
        if (valid.isEmpty()) {
            this.lastResult = firstError;
            this.updateControls();
            return;
        }
        LOCAL_GALLERY.addAll(valid);
        LocalPng selected = readLocalPng(LOCAL_GALLERY.selected());
        if (selected.result() != RequestResult.OK) {
            this.dropStagedLocal();
            this.lastResult = selected.result();
        } else {
            this.stageLocalPreview(selected);
            this.lastResult = firstError;
        }
        this.updateControls();
    }

    private void previewPickedLocal(String key) {
        if (this.pendingUpload != null) { return; }
        Path selected;
        try {
            selected = Path.of(key);
        } catch (RuntimeException exception) {
            this.lastResult = RequestResult.IMAGE_INVALID;
            return;
        }
        if (!LOCAL_GALLERY.select(selected)) {
            this.lastResult = RequestResult.IMAGE_INVALID;
            return;
        }
        LocalPng loaded = readLocalPng(selected);
        if (loaded == null || loaded.result() != RequestResult.OK) {
            this.dropStagedLocal();
            this.lastResult = loaded == null ? RequestResult.IMAGE_INVALID : loaded.result();
        } else {
            this.stageLocalPreview(loaded);
            this.lastResult = RequestResult.OK;
        }
    }

    private void removeLocalSelection() {
        if (this.pendingUpload != null) { return; }
        boolean wasPreviewingLocal = LOCAL_GALLERY.active();
        if (!LOCAL_GALLERY.removeSelected()) { return; }
        if (wasPreviewingLocal) {
            this.dropStagedLocal();
            this.draft.setPreviewGallery(false);
            this.lastResult = RequestResult.OK;
        }
        this.updateControls();
    }

    private static LocalPng readLocalPng(Path path) {
        try {
            long length = Files.size(path);
            if (length <= 0) { return new LocalPng(path, null, null, RequestResult.IMAGE_INVALID); }
            if (length > LOCAL_UPLOAD_LIMIT) { return new LocalPng(path, null, null, RequestResult.IMAGE_TOO_LARGE); }
            byte[] bytes = Files.readAllBytes(path);
            if (!isPng(bytes)) { return new LocalPng(path, null, null, RequestResult.IMAGE_INVALID); }
            BufferedImage image = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0
                    || (long) image.getWidth() * image.getHeight() > LOCAL_PREVIEW_MAX_PIXELS) {
                return new LocalPng(path, null, null, RequestResult.IMAGE_INVALID);
            }
            return new LocalPng(path, bytes, image, RequestResult.OK);
        } catch (java.io.IOException | RuntimeException exception) {
            return new LocalPng(path, null, null, RequestResult.IMAGE_INVALID);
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
        if (!this.writable() || !this.snapshot.canUpload()
                || !LOCAL_GALLERY.active() || this.localPngBytes == null || this.localPngBytes.length == 0) {
            return;
        }
        FlagTransform transform = this.readTransform();
        if (transform == null) {
            this.lastResult = RequestResult.INVALID_PARAMS;
            this.updateControls();
            return;
        }
        int total = (this.localPngBytes.length + ClientImageCache.CHUNK_BYTES - 1) / ClientImageCache.CHUNK_BYTES;
        // Capture the editable fields now, together with the bytes. Other players can change
        // the live draft while the transfer is running; the operator's request must not drift.
        this.pendingUpload = new PendingUpload(UUID.randomUUID(), this.localPngBytes.clone(), transform, total);
        this.showingLocalPreview = true;
        this.draft.setPreviewGallery(false);
        this.updateControls();
    }

    /** Discard a staged local choice, and clear the server image too if one is actually stored. */
    private void clearImage() {
        boolean hadStoredImage = !this.snapshot.imageId().isEmpty();
        this.dropStagedLocal();
        this.draft.setPreviewGallery(false);
        this.pendingUpload = null;
        if (hadStoredImage) {
            FlagTransform transform = this.readTransform();
            if (transform == null) {
                this.lastResult = RequestResult.INVALID_PARAMS;
            } else {
                this.sendStyle("", transform, false);
            }
        } else {
            this.lastResult = RequestResult.OK;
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
            ModNetwork.sendUploadToServer(new ImageUploadPacket(this.pendingUpload.transferId, this.target,
                    this.pendingUpload.transform, this.pendingUpload.totalChunks, index, part));
        }
        this.updateControls();
    }

    @Override
    public void onClose() {
        this.pendingUpload = null;
        super.onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.picker != null) {
            return this.picker.keyPressed(keyCode);
        }
        if (!this.redstonePage && this.renaming && this.renameBox != null) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                this.submitRename();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.cancelRename();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static FlagScreenFit fit() {
        return FlagScreenFit.fit(Minecraft.getInstance().getWindow().getGuiScaledWidth(),
                Minecraft.getInstance().getWindow().getGuiScaledHeight());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.picker != null) {
            return this.picker.mouseClicked(mouseX, mouseY, button, this.width, this.height);
        }
        FlagScreenFit fit = fit();
        return fit.containsLogical(mouseX, mouseY) && super.mouseClicked(fit.toDesignX(mouseX), fit.toDesignY(mouseY), button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.picker != null) { return true; }
        FlagScreenFit fit = fit();
        return super.mouseReleased(fit.toDesignX(mouseX), fit.toDesignY(mouseY), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.picker != null) { return true; }
        FlagScreenFit fit = fit();
        return super.mouseDragged(fit.toDesignX(mouseX), fit.toDesignY(mouseY), button,
                fit.toDesignDelta(dragX), fit.toDesignDelta(dragY));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.picker != null) {
            return this.picker.mouseScrolled(delta);
        }
        FlagScreenFit fit = fit();
        return fit.containsLogical(mouseX, mouseY)
                && super.mouseScrolled(fit.toDesignX(mouseX), fit.toDesignY(mouseY), fit.toDesignDelta(delta));
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        if (this.picker != null) { return; }
        FlagScreenFit fit = fit();
        super.mouseMoved(fit.toDesignX(mouseX), fit.toDesignY(mouseY));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        if (this.picker != null) {
            this.picker.render(graphics, mouseX, mouseY, this.width, this.height);
            return;
        }
        FlagScreenFit fit = fit();
        graphics.pose().pushPose();
        graphics.pose().translate((float) fit.originX(), (float) fit.originY(), 0.0F);
        graphics.pose().scale(fit.scale(), fit.scale(), 1.0F);
        int virtualMouseX = (int) Math.floor(fit.toDesignX(mouseX));
        int virtualMouseY = (int) Math.floor(fit.toDesignY(mouseY));
        try {
            this.renderConsole(graphics, virtualMouseX, virtualMouseY, partialTicks);
        } finally {
            graphics.pose().popPose();
        }
    }

    private void renderConsole(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = 0;
        int y = 0;
        graphics.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, BORDER);
        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, BG);
        graphics.fill(x + 12, y + 21, x + PANEL_W - 12, y + 22, BORDER);
        graphics.drawCenteredString(this.font, this.title, x + PANEL_W / 2, y + 8, ACCENT);
        if (this.redstonePage) {
            this.renderRedstone(graphics, x, y);
            super.render(graphics, mouseX, mouseY, partialTicks);
            return;
        }

        int lx = x + 14;
        String name = this.snapshot.name().isEmpty() ? "-" : this.snapshot.name();
        if (!this.renaming) {
            String prefix = tr("gui.yutong_flag.state.name") + ": ";
            int available = Math.max(0, x + 170 - (lx + this.font.width(prefix)));
            String visible = name;
            if (this.font.width(visible) > available) {
                visible = this.font.plainSubstrByWidth(visible,
                        Math.max(0, available - this.font.width("…"))) + "…";
            }
            graphics.drawString(this.font, prefix + visible, lx, y + 29, VALUE, false);
        }
        graphics.drawString(this.font, tr("gui.yutong_flag.state.activated") + ": "
                + tr(this.snapshot.activated() ? "gui.yutong_flag.activated" : "gui.yutong_flag.state.offline")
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
        label(graphics, lx, y + 178, "gui.yutong_flag.wave_amplitude");
        Component selectedAmount = this.amplitudeSlider.getMessage();
        graphics.drawString(this.font, selectedAmount, lx + 224 - this.font.width(selectedAmount),
                y + 178, this.writable() ? VALUE : MUTED, false);
        graphics.drawString(this.font, this.panelHand >= 0 ? panelStateHint() : tr("gui.yutong_flag.wave_hint"), lx, y + 262, MUTED, false);
        String visibility = tr("gui.yutong_flag.state.visibility") + ": "
                + tr(this.snapshot.visible() ? "gui.yutong_flag.visible" : "gui.yutong_flag.hidden");
        graphics.drawString(this.font, visibility, x + 132, y + 285, this.snapshot.visible() ? OK_COLOR : MUTED, false);

        int rx = x + 252;
        label(graphics, rx, y + 176, "gui.yutong_flag.offset");
        label(graphics, rx, y + 214, "gui.yutong_flag.scale");
        label(graphics, rx + 82, y + 214, "gui.yutong_flag.rotate_y");
        label(graphics, rx + 164, y + 214, "gui.yutong_flag.rotate_x");
        label(graphics, rx + 246, y + 214, "gui.yutong_flag.rotate_z");
        label(graphics, rx + 150, y + 88, "gui.yutong_flag.symmetry");
        this.renderPreview(graphics, rx, y + 28, 140, 140);

        int statusY = y + 348;
        if (this.pendingUpload != null) {
            graphics.drawString(this.font, tr("gui.yutong_flag.uploading",
                    (int) (100L * this.pendingUpload.nextChunk / this.pendingUpload.totalChunks)),
                    lx, statusY, ACCENT, false);
        } else if (this.lastResult != RequestResult.OK) {
            String result = tr("gui.yutong_flag.result", tr("message.yutong_flag.result."
                    + this.lastResult.name().toLowerCase(Locale.ROOT)));
            graphics.drawString(this.font, result, lx, statusY,
                    ERROR_COLOR, false);
        } else if (this.snapshot.allowed() && !this.snapshot.canUpload()) {
            graphics.drawString(this.font, tr("gui.yutong_flag.upload_op_only"), lx, statusY, ACCENT, false);
        } else if (this.showingLocalPreview && this.hasLocalPreview && LOCAL_GALLERY.active()) {
            graphics.drawString(this.font, tr("gui.yutong_flag.local_ready"), lx, statusY, ACCENT, false);
        } else {
            String result = tr("gui.yutong_flag.result", tr("message.yutong_flag.result."
                    + this.lastResult.name().toLowerCase(Locale.ROOT)));
            graphics.drawString(this.font, result, lx, statusY, OK_COLOR, false);
        }
        if (this.panelHand < 0) {
            String hint = this.snapshot.allowed()
                    ? tr("gui.yutong_flag.server_note")
                    : tr("gui.yutong_flag.readonly_hint", tr("message.yutong_flag.result."
                            .concat(this.snapshot.reason().name().toLowerCase(Locale.ROOT))));
            graphics.drawString(this.font, hint, lx, y + 364, MUTED, false);
        }
        super.render(graphics, mouseX, mouseY, partialTicks);
    }

    private String panelStateHint() {
        return tr(this.bound && this.snapshot.name().isEmpty() ? "gui.yutong_flag.panel.stale"
                : this.bound ? "gui.yutong_flag.panel.bound" : "gui.yutong_flag.panel.unbound");
    }

    private void renderRedstone(GuiGraphics graphics, int x, int y) {
        int lx = x + 14;
        graphics.drawString(this.font, tr("gui.yutong_flag.redstone.title", this.snapshot.name().isEmpty() ? "-" : this.snapshot.name()),
                lx, y + 32, VALUE, false);
        graphics.drawString(this.font, tr("gui.yutong_flag.redstone.hint"), lx, y + 48, MUTED, false);
        graphics.drawString(this.font, tr("gui.yutong_flag.redstone.rising"), lx, y + 78, this.snapshot.allowed() ? OK_COLOR : MUTED, false);
        label(graphics, x + 148, y + 100, "gui.yutong_flag.redstone.distance");
        label(graphics, x + 240, y + 100, "gui.yutong_flag.redstone.duration");
        graphics.drawString(this.font, tr("gui.yutong_flag.redstone.falling"), lx, y + 140, VALUE, false);
        label(graphics, x + 148, y + 156, "gui.yutong_flag.redstone.distance");
        label(graphics, x + 240, y + 156, "gui.yutong_flag.redstone.duration");
        graphics.drawString(this.font, tr("gui.yutong_flag.redstone.sample"), lx, y + 200, MUTED, false);
        if (this.lastResult != RequestResult.OK) {
            graphics.drawString(this.font, tr("gui.yutong_flag.result", tr("message.yutong_flag.result."
                    + this.lastResult.name().toLowerCase(Locale.ROOT))), lx, y + 250, ERROR_COLOR, false);
        } else {
            graphics.drawString(this.font, tr("gui.yutong_flag.result", tr("message.yutong_flag.result.ok")), lx, y + 250, OK_COLOR, false);
        }
        if (!this.snapshot.allowed()) {
            graphics.drawString(this.font, tr("gui.yutong_flag.readonly_hint", tr("message.yutong_flag.result."
                    .concat(this.snapshot.reason().name().toLowerCase(Locale.ROOT)))), lx, y + 270, MUTED, false);
        } else {
            graphics.drawString(this.font, tr("gui.yutong_flag.redstone.applied", tr("gui.yutong_flag.redstone.saved_rising", actionName(this.snapshot.redstoneRule().rising().action())),
                    tr("gui.yutong_flag.redstone.saved_falling", actionName(this.snapshot.redstoneRule().falling().action()))), lx, y + 270, MUTED, false);
        }
    }

    private static String actionName(FlagRedstoneAction action) {
        return tr("gui.yutong_flag.redstone.action." + action.name().toLowerCase(Locale.ROOT));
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
            if (this.draft.previewGallery() && !this.draft.selectedGalleryId().isEmpty()) {
                previewId = this.draft.selectedGalleryId();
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
