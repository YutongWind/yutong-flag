package com.yutong.flag.client;

import com.yutong.flag.logic.FlagWaveDetents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * A compact mouse slider with four discrete, equally spaced stops.
 * Pointer positions are snapped immediately to a notch; no free-form value is produced.
 */
@OnlyIn(Dist.CLIENT)
public final class FlagAmplitudeSlider extends AbstractWidget {
    private static final int TRACK_PADDING = 8;
    private static final int KNOB_HALF_WIDTH = 6;
    private static final int SURFACE = 0xFF101A26;
    private static final int SURFACE_DISABLED = 0xFF17212D;
    private static final int EDGE = 0xFF3D5675;
    private static final int EDGE_DISABLED = 0xFF2B394B;
    private static final int GROOVE = 0xFF09111A;
    private static final int GROOVE_DISABLED = 0xFF131C27;
    private static final int FILL = 0xFF5A8FB8;
    private static final int FILL_DISABLED = 0xFF46586B;
    private static final int TICK_ON = 0xFFB8D7EE;
    private static final int TICK_OFF = 0xFF6E8196;
    private static final int TICK_DISABLED = 0xFF465568;
    private static final int KNOB_EDGE = 0xFF203247;
    private static final int KNOB = 0xFFD7E3EF;
    private static final int KNOB_HOVER = 0xFFFFFFFF;
    private static final int KNOB_DISABLED = 0xFF738194;
    private static final int GRIP = 0xFF3D6485;
    private static final int GRIP_DISABLED = 0xFF4B5868;
    private static final int LABEL_ACTIVE = 0xFFFFB0A8;
    private static final int LABEL_IDLE = 0xFF8195AC;
    private static final int LABEL_DISABLED = 0xFF566578;

    private final IntConsumer onIndexChanged;
    private int index;
    private boolean dragging;

    public FlagAmplitudeSlider(int x, int y, int width, int height, int initialIndex, IntConsumer onIndexChanged) {
        super(x, y, width, height, Component.empty());
        this.index = FlagWaveDetents.clampIndex(initialIndex);
        this.onIndexChanged = onIndexChanged;
        this.setMessage(this.describe());
    }

    public int index() {
        return this.index;
    }

    /** Programmatic selection (for example restoring a draft); stays within the four notches. */
    public void setIndex(int selected) {
        int clamped = FlagWaveDetents.clampIndex(selected);
        if (clamped != this.index) {
            this.index = clamped;
            this.setMessage(this.describe());
            this.onIndexChanged.accept(clamped);
        }
    }

    private Component describe() {
        String amount = String.format(Locale.ROOT, "%.1f×", FlagWaveDetents.valueAt(this.index));
        return Component.translatable(FlagWaveDetents.labelKey(this.index)).append(" · ").append(amount);
    }

    private void selectFromPointer(double mouseX) {
        if (!this.active) {
            return;
        }
        double fromCenter = mouseX - (this.getX() + TRACK_PADDING);
        double span = Math.max(1, this.getWidth() - 2 * TRACK_PADDING);
        this.setIndex(FlagWaveDetents.indexAt(fromCenter / span));
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (!this.active) {
            return;
        }
        this.dragging = true;
        this.selectFromPointer(mouseX);
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        if (this.dragging) {
            this.selectFromPointer(mouseX);
        }
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        if (!this.dragging) {
            return;
        }
        this.dragging = false;
        if (this.active) {
            this.selectFromPointer(mouseX);
            this.playDownSound(Minecraft.getInstance().getSoundManager());
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        boolean handled = super.mouseReleased(mouseX, mouseY, button);
        this.dragging = false;
        return handled;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = this.getX();
        int y = this.getY();
        int width = this.getWidth();
        int height = this.getHeight();
        int left = x + TRACK_PADDING;
        int right = x + width - TRACK_PADDING;
        int middleY = y + height / 2;
        boolean enabled = this.active;
        boolean hot = enabled && (this.dragging || this.isHovered);

        graphics.fill(x, y, x + width, y + height, enabled ? SURFACE : SURFACE_DISABLED);
        int border = enabled ? (hot ? FILL : EDGE) : EDGE_DISABLED;
        graphics.fill(x, y, x + width, y + 1, border);
        graphics.fill(x, y + height - 1, x + width, y + height, border);
        graphics.fill(x, y + 1, x + 1, y + height - 1, border);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, border);

        graphics.fill(left, middleY - 3, right, middleY + 3, enabled ? GROOVE : GROOVE_DISABLED);
        int knobX = left + Mth.floor(FlagWaveDetents.position(this.index) * (right - left) + 0.5F);
        graphics.fill(left, middleY - 1, knobX, middleY + 1, enabled ? FILL : FILL_DISABLED);

        Minecraft minecraft = Minecraft.getInstance();
        for (int stop = 0; stop < FlagWaveDetents.COUNT; stop++) {
            int centerX = this.stopX(stop, left, right);
            int tickColor = !enabled ? TICK_DISABLED : (stop <= this.index ? TICK_ON : TICK_OFF);
            graphics.fill(centerX - 1, middleY - 5, centerX + 1, middleY + 5, tickColor);
            int textColor = !enabled ? LABEL_DISABLED : (stop == this.index ? LABEL_ACTIVE : LABEL_IDLE);
            String label = Component.translatable(FlagWaveDetents.labelKey(stop)).getString();
            graphics.drawCenteredString(minecraft.font, label, centerX, y + height + 4, textColor);
        }

        int knobFace = !enabled ? KNOB_DISABLED : (hot ? KNOB_HOVER : KNOB);
        graphics.fill(knobX - KNOB_HALF_WIDTH, y + 1, knobX + KNOB_HALF_WIDTH, y + height - 1,
                enabled ? KNOB_EDGE : EDGE_DISABLED);
        graphics.fill(knobX - KNOB_HALF_WIDTH + 1, y + 2, knobX + KNOB_HALF_WIDTH - 1, y + height - 2, knobFace);
        graphics.fill(knobX - 1, y + 5, knobX + 1, y + height - 5, enabled ? GRIP : GRIP_DISABLED);
    }

    private int stopX(int stop, int left, int right) {
        return left + Mth.floor(FlagWaveDetents.position(stop) * (right - left) + 0.5F);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
