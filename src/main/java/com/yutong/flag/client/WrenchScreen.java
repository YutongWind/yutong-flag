package com.yutong.flag.client;

import com.yutong.flag.logic.WrenchState;
import com.yutong.flag.logic.FlagBatchPrompt;
import com.yutong.flag.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;
import java.util.List;

/** Operator debug console. It only sends action tokens; the server owns templates, previews and undo. */
@OnlyIn(Dist.CLIENT)
public final class WrenchScreen extends Screen {
    private static final int PANEL_W = 432;
    private static final int PANEL_H = 290;
    private static final float[] WAVES = {0.0F, 0.5F, 1.0F, 1.5F, 2.0F};
    private WrenchState state;
    private EditBox imageBox;
    private String imageText = "";
    private Button confirmButton;
    private Button undoButton;
    private Button clearButton;
    private Button waveButton;
    private Button galleryButton;
    private int waveIndex;
    /** Latest server gallery pushed to the client; also carries it across screen replacement. */
    private static List<String> GALLERY_IDS = List.of();
    private ImagePickerOverlay picker;

    public WrenchScreen(WrenchState state) {
        super(Component.translatable("gui.yutong_flag.wrench.title"));
        this.state = state;
    }

    public void acceptState(WrenchState next) {
        this.state = next;
        this.updateControls();
    }

    /** Gallery packets can arrive just before the wrench screen opens, so remember them statically. */
    public static void rememberGallery(List<String> ids) {
        GALLERY_IDS = List.copyOf(ids);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof WrenchScreen screen && screen.picker != null) {
            screen.picker.setItems(GALLERY_IDS);
        }
    }

    public static void clearSessionState() {
        GALLERY_IDS = List.of();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        int x = (this.width - PANEL_W) / 2;
        int y = Math.max(8, (this.height - PANEL_H) / 2);
        int cell = 98;
        int gap = 4;
        int start = x + 14;
        this.addButton(start, y + 66, cell, 20, "debug.yutong_flag.show", "show");
        this.addButton(start + (cell + gap), y + 66, cell, 20, "debug.yutong_flag.hide", "hide");
        this.addButton(start + 2 * (cell + gap), y + 66, cell, 20, "debug.yutong_flag.stop", "stop");
        this.addButton(start + 3 * (cell + gap), y + 66, cell, 20, "debug.yutong_flag.reset", "reset");
        this.addButton(start, y + 90, cell, 20, "debug.yutong_flag.template", "template");
        this.addButton(start + (cell + gap), y + 90, cell, 20, "debug.yutong_flag.transform", "transform");
        this.addButton(start + 2 * (cell + gap), y + 90, cell, 20, "debug.yutong_flag.animation", "animation");
        this.waveButton = this.addButton(start + 3 * (cell + gap), y + 90, cell, 20, "debug.yutong_flag.wave", "wave");

        this.imageBox = new EditBox(this.font, start, y + 114, 178, 20, Component.translatable("debug.yutong_flag.image_hint"));
        this.imageBox.setMaxLength(128);
        this.imageBox.setValue(this.imageText);
        this.imageBox.setResponder(value -> this.imageText = value);
        this.addRenderableWidget(this.imageBox);
        this.galleryButton = this.addButton(start + 182, y + 114, 88, 20,
                "debug.yutong_flag.pick_gallery", "gallery");
        this.addButton(start + 270, y + 114, 42, 20, "debug.yutong_flag.clear_image", "image:");
        Button apply = Button.builder(Component.translatable("debug.yutong_flag.apply_image"), button -> this.submitImage())
                .bounds(start + 316, y + 114, 88, 20).build();
        this.addRenderableWidget(apply);

        this.confirmButton = this.addButton(start, y + 146, cell, 20, "debug.yutong_flag.confirm", "confirm");
        this.undoButton = this.addButton(start + (cell + gap), y + 146, cell, 20, "debug.yutong_flag.undo", "undo");
        this.clearButton = this.addButton(start + 2 * (cell + gap), y + 146, cell, 20, "debug.yutong_flag.clear_source", "clear");
        this.addButton(start + 3 * (cell + gap), y + 146, cell, 20, "gui.yutong_flag.close", null);
        this.updateControls();
    }

    private void openGalleryPicker() {
        if (this.picker != null) { return; }
        this.setFocused(null);
        this.picker = new ImagePickerOverlay(ImagePickerOverlay.Source.SERVER, GALLERY_IDS,
                this.imageText.trim(), new ImagePickerOverlay.Handler() {
                    @Override
                    public void onPicked(ImagePickerOverlay.Source source, String key) {
                        picker = null;
                        imageText = key;
                        if (imageBox != null) {
                            imageBox.setValue(key);
                            setFocused(imageBox);
                        }
                        updateControls();
                    }

                    @Override
                    public void onCancelled() {
                        picker = null;
                        updateControls();
                    }
                });
    }

    private void submitImage() {
        String id = this.imageBox == null ? "" : this.imageBox.getValue().trim();
        if (!id.isEmpty()) { ModNetwork.sendWrenchAction("image:" + id); }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.picker != null) {
            return this.picker.keyPressed(keyCode);
        }
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
                && this.imageBox != null && this.imageBox.isFocused()) {
            this.submitImage();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private Button addButton(int x, int y, int width, int height, String key, String action) {
        Button button = Button.builder(Component.translatable(key), value -> {
            if (action == null) { this.onClose(); return; }
            if ("gallery".equals(action)) { this.openGalleryPicker(); return; }
            if ("wave".equals(action)) {
                float amplitude = WAVES[this.waveIndex % WAVES.length];
                this.waveIndex++;
                ModNetwork.sendWrenchAction("wave:" + amplitude);
                return;
            }
            if ("confirm".equals(action)) {
                if (!this.state.pendingToken().isEmpty()) { ModNetwork.sendWrenchAction("confirm:" + this.state.pendingToken()); }
                return;
            }
            ModNetwork.sendWrenchAction(action);
        }).bounds(x, y, width, height).build();
        this.addRenderableWidget(button);
        return button;
    }

    private void updateControls() {
        if (this.confirmButton != null) {
            boolean pending = this.state != null && !this.state.pendingToken().isEmpty();
            this.confirmButton.active = pending;
            this.confirmButton.setMessage(pending
                    ? Component.translatable("debug.yutong_flag.confirm_token", this.state.pendingToken())
                    : Component.translatable("debug.yutong_flag.confirm"));
        }
        if (this.undoButton != null) { this.undoButton.active = this.state != null && this.state.undoCount() > 0; }
        if (this.clearButton != null) {
            this.clearButton.active = this.state != null
                    && (this.state.template() != null || !this.state.pendingToken().isEmpty());
        }
        if (this.waveButton != null) {
            float next = WAVES[this.waveIndex % WAVES.length];
            this.waveButton.setMessage(Component.translatable("debug.yutong_flag.wave.next", next));
        }
        if (this.galleryButton != null) {
            this.galleryButton.active = !GALLERY_IDS.isEmpty();
            this.galleryButton.setMessage(Component.translatable("debug.yutong_flag.pick_gallery", GALLERY_IDS.size()));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.picker != null) {
            return this.picker.mouseClicked(mouseX, mouseY, button, this.width, this.height);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return this.picker != null || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return this.picker != null || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.picker != null) {
            return this.picker.mouseScrolled(delta);
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        if (this.picker == null) {
            super.mouseMoved(mouseX, mouseY);
        }
    }

    private void text(GuiGraphics graphics, String value, int x, int y, int color, int maxWidth) {
        graphics.drawString(this.font, this.font.plainSubstrByWidth(value == null ? "" : value, maxWidth), x, y, color, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.picker != null) {
            this.picker.render(graphics, mouseX, mouseY, this.width, this.height);
            return;
        }
        graphics.fill(0, 0, this.width, this.height, 0x99000000);
        int x = (this.width - PANEL_W) / 2;
        int y = Math.max(8, (this.height - PANEL_H) / 2);
        graphics.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, 0xFF697586);
        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, 0xF21B2029);
        super.render(graphics, mouseX, mouseY, partialTicks);
        if (this.state == null) { return; }
        int left = x + 14;
        int max = PANEL_W - 28;
        graphics.drawCenteredString(this.font, this.title, x + PANEL_W / 2, y + 10, 0xFFFFD47A);
        this.text(graphics, tr("debug.yutong_flag.source", this.state.sourceName().isEmpty() ? "-" : this.state.sourceName()), left, y + 29, 0xFFB8E6FF, max);
        String pending = this.state.pendingToken().isEmpty() ? tr("debug.yutong_flag.no_pending")
                : tr("debug.yutong_flag.pending", this.state.pendingToken(), this.state.pendingCount(), this.state.pendingSkipped());
        this.text(graphics, tr("debug.yutong_flag.scope", this.state.radius(), pending), left, y + 43, 0xFFFFFFFF, max);
        int color = this.state.noticeKey().isEmpty() ? 0xFFCCCCCC : 0xFF9FE7A8;
        this.text(graphics, feedback(this.state), left, y + 172, color, max);
        this.text(graphics, tr("debug.yutong_flag.undo_available", this.state.undoCount()), left, y + 188, 0xFFCCCCCC, max);
        this.text(graphics, tr("debug.yutong_flag.tip.preview"), left, y + 206, 0xFFB0B7C3, max);
        this.text(graphics, tr("debug.yutong_flag.tip.copy_source"), left, y + 220, 0xFFB0B7C3, max);
        this.text(graphics, tr("debug.yutong_flag.tip.copy_paste"), left, y + 234, 0xFFB0B7C3, max);
        this.text(graphics, tr("debug.yutong_flag.tip.command"), left, y + 248, 0xFFB0B7C3, max);
        this.text(graphics, tr("debug.yutong_flag.tip.image"), left, y + 262, 0xFFB0B7C3, max);
    }

    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    private static String feedback(WrenchState state) {
        if (state.noticeKey().isEmpty()) { return ""; }
        if (FlagBatchPrompt.isPreviewNotice(state.noticeKey())) {
            return tr(FlagBatchPrompt.PREVIEW_KEY, state.noticeArg(), state.noticeCount(), state.noticeSkipped())
                    + FlagBatchPrompt.confirmCommand(state.pendingToken()) + tr(FlagBatchPrompt.SUFFIX_KEY);
        }
        return Component.translatable(state.noticeKey(), state.noticeArg(), state.noticeCount(),
                state.noticeSkipped(), state.pendingToken(), state.lastCount()).getString();
    }
}
