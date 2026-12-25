package com.yutong.flag.client;

import com.yutong.flag.logic.FlagAction;
import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.network.FlagActionRequestPacket;
import com.yutong.flag.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Elementary, screen-only control console. It renders only authoritative
 * snapshots, sends raw requests over the network and never changes the entity,
 * inputs or button availability optimistically.
 */
@OnlyIn(Dist.CLIENT)
public class FlagControlScreen extends Screen {
    private static final int PANEL_W = 356;
    private static final int PANEL_H = 236;
    private static final int BG = 0xF0131D2B;
    private static final int BORDER = 0xFF3D5675;
    private static final int ACCENT = 0xFFFF5D55;
    private static final int LABEL = 0xFFAFC0D6;
    private static final int VALUE = 0xFFF4F7FB;
    private static final int OK_COLOR = 0xFF7FE3A2;
    private static final int ERROR_COLOR = 0xFFFFB08F;
    private static final int MUTED = 0xFF8195AC;
    private static final Pattern DECIMAL_FILTER = Pattern.compile("\\d*(\\.\\d*)?");

    private final BlockPos polePos;
    private FlagSnapshot snapshot;
    private RequestResult lastResult;
    private EditBox distanceBox;
    private EditBox durationBox;
    private Button upButton;
    private Button downButton;
    private Button moveButton;
    private Button stopButton;
    private Button resetButton;
    private boolean upSelected = true;

    public FlagControlScreen(BlockPos polePos, FlagSnapshot snapshot) {
        super(Component.translatable("gui.yutong_flag.title"));
        this.polePos = polePos.immutable();
        this.snapshot = snapshot;
        this.lastResult = snapshot.reason();
    }

    public boolean matches(BlockPos pos) {
        return this.polePos.equals(pos);
    }

    /** Called from the client packet handler on the render thread. */
    public void applyServerSync(FlagSnapshot newSnapshot, RequestResult newResult) {
        this.snapshot = newSnapshot;
        this.lastResult = newResult;
        this.updateControls();
    }

    @Override
    protected void init() {
        int x = this.panelX();
        int y = this.panelY();
        this.distanceBox = new EditBox(this.font, x + 72, y + 100, 54, 16,
                Component.translatable("gui.yutong_flag.distance"));
        this.distanceBox.setMaxLength(12);
        this.distanceBox.setFilter(text -> DECIMAL_FILTER.matcher(text).matches());
        this.distanceBox.setValue("5");
        this.addRenderableWidget(this.distanceBox);

        this.durationBox = new EditBox(this.font, x + 194, y + 100, 54, 16,
                Component.translatable("gui.yutong_flag.duration"));
        this.durationBox.setMaxLength(12);
        this.durationBox.setFilter(text -> DECIMAL_FILTER.matcher(text).matches());
        this.durationBox.setValue("10");
        this.addRenderableWidget(this.durationBox);

        this.upButton = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.yutong_flag.up"), button -> {
                    this.upSelected = true;
                    this.updateDirectionLabels();
                }).bounds(x + 72, y + 122, 46, 20).build());
        this.downButton = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.yutong_flag.down"), button -> {
                    this.upSelected = false;
                    this.updateDirectionLabels();
                }).bounds(x + 124, y + 122, 46, 20).build());
        this.moveButton = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.yutong_flag.move"), button -> {
                    double distance = this.parseInput(this.distanceBox);
                    double duration = this.parseInput(this.durationBox);
                    this.sendAction(this.upSelected ? FlagAction.MOVE_UP : FlagAction.MOVE_DOWN,
                            distance, duration);
                }).bounds(x + 208, y + 122, 132, 20).build());
        this.stopButton = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.yutong_flag.stop"), button ->
                        this.sendAction(FlagAction.STOP, 0.0, 0.0))
                .bounds(x + 72, y + 148, 76, 20).build());
        this.resetButton = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.yutong_flag.reset"), button ->
                        this.sendAction(FlagAction.RESET, 0.0, 0.0))
                .bounds(x + 158, y + 148, 76, 20).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.yutong_flag.refresh"), button ->
                        this.sendAction(FlagAction.REQUEST_STATE, 0.0, 0.0))
                .bounds(x + 244, y + 148, 96, 20).build());
        this.updateDirectionLabels();
        this.updateControls();
    }

    private double parseInput(EditBox box) {
        String text = box.getValue().trim();
        if (text.isEmpty()) {
            return Double.NaN;
        }
        try {
            // NaN / Infinity are deliberately left for the server to reject.
            return Double.parseDouble(text);
        } catch (NumberFormatException ex) {
            return Double.NaN;
        }
    }

    private void sendAction(FlagAction action, double distance, double duration) {
        ModNetwork.sendToServer(FlagActionRequestPacket.forAction(this.polePos, action,
                distance, duration));
    }

    private void updateDirectionLabels() {
        if (this.upButton == null || this.downButton == null) {
            return;
        }
        this.upButton.setMessage(Component.translatable(this.upSelected
                ? "gui.yutong_flag.up.selected" : "gui.yutong_flag.up"));
        this.downButton.setMessage(Component.translatable(!this.upSelected
                ? "gui.yutong_flag.down.selected" : "gui.yutong_flag.down"));
    }

    private void updateControls() {
        if (this.distanceBox == null) {
            return;
        }
        boolean allowed = this.snapshot.allowed();
        this.distanceBox.setEditable(allowed);
        this.durationBox.setEditable(allowed);
        this.upButton.active = allowed;
        this.downButton.active = allowed;
        this.moveButton.active = allowed;
        this.stopButton.active = allowed;
        this.resetButton.active = allowed;
    }

    private int panelX() {
        return Math.max(2, (this.width - PANEL_W) / 2);
    }

    private int panelY() {
        return Math.max(2, (this.height - PANEL_H) / 2);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.distanceBox != null) {
            this.distanceBox.tick();
            this.durationBox.tick();
        }
    }

    /** Keep the single-player world running while the console is open. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        int x = this.panelX();
        int y = this.panelY();
        graphics.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, BORDER);
        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, BG);
        graphics.fill(x, y, x + PANEL_W, y + 3, ACCENT);
        graphics.drawCenteredString(this.font, Component.translatable("gui.yutong_flag.title"),
                x + PANEL_W / 2, y + 11, VALUE);

        FlagSnapshot view = this.snapshot;
        // Three compact rows, each with two label/value pairs.
        state(graphics, x + 16, x + 94, y + 29, "state.activated", yesNo(view.activated()),
                view.activated() ? OK_COLOR : ERROR_COLOR);
        state(graphics, x + 192, x + 272, y + 29, "state.entity", yesNo(view.hasEntity()),
                view.hasEntity() ? OK_COLOR : ERROR_COLOR);
        state(graphics, x + 16, x + 94, y + 43, "state.entity_y", number(view.entityY()), VALUE);
        state(graphics, x + 192, x + 272, y + 43, "state.target_y", number(view.targetY()), VALUE);
        state(graphics, x + 16, x + 94, y + 57, "state.moving", yesNo(view.isMoving()),
                view.isMoving() ? OK_COLOR : VALUE);
        state(graphics, x + 192, x + 272, y + 57, "state.default_y", number(view.defaultY()), VALUE);
        state(graphics, x + 16, x + 94, y + 71, "state.access",
                Component.translatable(view.allowed() ? "gui.yutong_flag.access.allowed"
                        : "gui.yutong_flag.access.readonly"),
                view.allowed() ? OK_COLOR : ERROR_COLOR);
        state(graphics, x + 192, x + 250, y + 71, "state.position",
                Component.literal(view.pos().getX() + ", " + view.pos().getY() + ", " + view.pos().getZ()),
                VALUE);

        graphics.fill(x + 16, y + 88, x + PANEL_W - 16, y + 89, 0x663D5675);
        label(graphics, x + 16, y + 104, "distance");
        label(graphics, x + 146, y + 104, "duration");
        label(graphics, x + 16, y + 128, "direction");
        label(graphics, x + 16, y + 154, "operation");

        graphics.fill(x + 16, y + 174, x + PANEL_W - 16, y + 175, 0x663D5675);
        Component result = Component.translatable("message.yutong_flag.result."
                + this.lastResult.name().toLowerCase(Locale.ROOT));
        graphics.drawString(this.font, Component.translatable("gui.yutong_flag.result",
                result), x + 16, y + 184,
                this.lastResult == RequestResult.OK ? OK_COLOR : ERROR_COLOR, false);
        if (!view.allowed()) {
            graphics.drawString(this.font, Component.translatable("gui.yutong_flag.readonly_hint",
                    Component.translatable("message.yutong_flag.result."
                            + view.reason().name().toLowerCase(Locale.ROOT))),
                    x + 16, y + 198, ERROR_COLOR, false);
        } else {
            graphics.drawString(this.font, Component.translatable("gui.yutong_flag.ready_hint"),
                    x + 16, y + 198, MUTED, false);
        }
        graphics.drawString(this.font, Component.translatable("gui.yutong_flag.server_note"),
                x + 16, y + 220, MUTED, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void state(GuiGraphics graphics, int labelX, int valueX, int baseline, String key,
                       Component value, int valueColor) {
        label(graphics, labelX, baseline, "state." + key.substring("state.".length()));
        graphics.drawString(this.font, value, valueX, baseline, valueColor, false);
    }

    private void label(GuiGraphics graphics, int x, int baseline, String key) {
        graphics.drawString(this.font, Component.translatable("gui.yutong_flag." + key),
                x, baseline, LABEL, false);
    }

    private static Component yesNo(boolean value) {
        return Component.translatable(value ? "gui.yutong_flag.yes" : "gui.yutong_flag.no");
    }

    private static Component number(double value) {
        return Component.literal(String.format(Locale.ROOT, "%.2f", value));
    }
}
