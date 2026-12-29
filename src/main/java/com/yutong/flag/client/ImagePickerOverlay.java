package com.yutong.flag.client;

import com.yutong.flag.logic.ImagePickerGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Modal, bounded 2 x 5 gallery window shared by the core console and debug
 * wrench. It only reports the clicked key; parents keep their existing preview
 * and submission rules.
 */
@OnlyIn(Dist.CLIENT)
public final class ImagePickerOverlay {
    public enum Source {
        LOCAL,
        SERVER
    }

    public interface Handler {
        void onPicked(Source source, String key);

        void onCancelled();
    }

    public static final int PANEL_WIDTH = 568;
    public static final int PANEL_HEIGHT = 270;
    private static final int GRID_LEFT = 14;
    private static final int GRID_TOP = 31;
    private static final int THUMB_WIDTH = 96;
    private static final int THUMB_HEIGHT = 66;
    private static final int FOOTER_Y = 240;
    private static final int BUTTON_HEIGHT = 20;
    private static final int PREV_X = 14;
    private static final int NEXT_X = 104;
    private static final int PAGE_BUTTON_WIDTH = 86;
    private static final int CLOSE_X = 454;
    private static final int CLOSE_WIDTH = 100;
    private static final int OVERLAY = 0xB4000000;
    private static final int PANEL_BG = 0xF21A2534;
    private static final int PANEL_BORDER = 0xFF7088A5;
    private static final int TITLE = 0xFFFFD47A;
    private static final int TEXT = 0xFFF4F7FB;
    private static final int MUTED = 0xFF9FB0C5;
    private static final int GOLD = 0xFFFFD47A;
    private static final int HOVER = 0xFF8BC7F5;
    private static final int CELL_BG = 0xFF12202D;
    private static final int CELL_HOVER = 0xFF20364B;
    private static final int CELL_SELECTED = 0xFF1B3A50;
    private static final int CELL_BORDER = 0xFF34495F;

    private final Source source;
    private final Handler handler;
    private final String selectedKey;
    private final Font font;
    private List<String> items = List.of();
    private int page;

    public ImagePickerOverlay(Source source, List<String> items, String selectedKey, Handler handler) {
        this.source = source;
        this.handler = handler;
        this.selectedKey = selectedKey == null ? "" : selectedKey;
        this.font = Minecraft.getInstance().font;
        this.setItems(items);
    }

    public Source source() {
        return this.source;
    }

    /** A gallery sync can add or remove entries while this modal is already open. */
    public void setItems(List<String> next) {
        List<String> clean = new ArrayList<>();
        if (next != null) {
            for (String item : next) {
                if (item != null && !item.isEmpty()) {
                    clean.add(item);
                }
            }
        }
        this.items = List.copyOf(clean);
        this.page = ImagePickerGrid.clampPage(this.page, this.items.size());
    }

    public boolean keyPressed(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.handler.onCancelled();
        } else if (keyCode == GLFW.GLFW_KEY_LEFT) {
            this.page = ImagePickerGrid.clampPage(this.page - 1, this.items.size());
        } else if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            this.page = ImagePickerGrid.clampPage(this.page + 1, this.items.size());
        }
        // The modal owns the keyboard while open; no text field or parent shortcut receives it.
        return true;
    }

    public boolean mouseScrolled(double delta) {
        if (delta != 0.0D) {
            this.page = ImagePickerGrid.clampPage(this.page + (delta < 0.0D ? 1 : -1), this.items.size());
        }
        return true;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button,
                                int viewportWidth, int viewportHeight) {
        Frame frame = Frame.fit(viewportWidth, viewportHeight);
        double localX = frame.localX(mouseX);
        double localY = frame.localY(mouseY);
        if (localX < 0.0D || localX >= PANEL_WIDTH || localY < 0.0D || localY >= PANEL_HEIGHT) {
            this.handler.onCancelled();
            return true;
        }
        if (button != 0) {
            return true;
        }
        if (inside(localX, localY, CLOSE_X, FOOTER_Y, CLOSE_WIDTH, BUTTON_HEIGHT)) {
            this.handler.onCancelled();
            return true;
        }
        if (inside(localX, localY, PREV_X, FOOTER_Y, PAGE_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            this.page = ImagePickerGrid.clampPage(this.page - 1, this.items.size());
            return true;
        }
        if (inside(localX, localY, NEXT_X, FOOTER_Y, PAGE_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            this.page = ImagePickerGrid.clampPage(this.page + 1, this.items.size());
            return true;
        }
        int cell = ImagePickerGrid.cellAt(localX - GRID_LEFT, localY - GRID_TOP);
        int index = ImagePickerGrid.itemIndex(this.page, cell, this.items.size());
        if (index >= 0) {
            this.handler.onPicked(this.source, this.items.get(index));
        }
        return true;
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       int viewportWidth, int viewportHeight) {
        graphics.fill(0, 0, viewportWidth, viewportHeight, OVERLAY);
        Frame frame = Frame.fit(viewportWidth, viewportHeight);
        int localMouseX = (int) Math.floor(frame.localX(mouseX));
        int localMouseY = (int) Math.floor(frame.localY(mouseY));
        graphics.pose().pushPose();
        graphics.pose().translate(frame.x(), frame.y(), 0.0F);
        graphics.pose().scale(frame.scale(), frame.scale(), 1.0F);
        try {
            graphics.fill(-1, -1, PANEL_WIDTH + 1, PANEL_HEIGHT + 1, PANEL_BORDER);
            graphics.fill(0, 0, PANEL_WIDTH, PANEL_HEIGHT, PANEL_BG);
            graphics.fill(12, 23, PANEL_WIDTH - 12, 24, PANEL_BORDER);
            String titleKey = this.source == Source.LOCAL
                    ? "gui.yutong_flag.picker.local_title" : "gui.yutong_flag.picker.server_title";
            graphics.drawCenteredString(this.font,
                    Component.translatable(titleKey, this.items.size()),
                    PANEL_WIDTH / 2, 9, TITLE);
            int pages = ImagePickerGrid.pageCount(this.items.size());
            if (this.items.isEmpty()) {
                graphics.drawCenteredString(this.font,
                        Component.translatable("gui.yutong_flag.picker.empty"),
                        PANEL_WIDTH / 2, GRID_TOP + ImagePickerGrid.GRID_HEIGHT / 2 - 4, MUTED);
            } else {
                int hoverCell = ImagePickerGrid.cellAt(localMouseX - GRID_LEFT, localMouseY - GRID_TOP);
                boolean allowLocalDecode = true;
                for (int cell = 0; cell < ImagePickerGrid.PAGE_SIZE; cell++) {
                    int index = ImagePickerGrid.itemIndex(this.page, cell, this.items.size());
                    if (index >= 0) {
                        allowLocalDecode = this.renderCell(graphics, cell, index, cell == hoverCell, allowLocalDecode);
                    }
                }
            }
            this.drawButton(graphics, PREV_X, FOOTER_Y, PAGE_BUTTON_WIDTH, BUTTON_HEIGHT,
                    "gui.yutong_flag.picker.prev", this.page > 0, localMouseX, localMouseY);
            this.drawButton(graphics, NEXT_X, FOOTER_Y, PAGE_BUTTON_WIDTH, BUTTON_HEIGHT,
                    "gui.yutong_flag.picker.next", this.page + 1 < pages, localMouseX, localMouseY);
            graphics.drawCenteredString(this.font,
                    Component.translatable("gui.yutong_flag.picker.page", this.page + 1, pages),
                    320, FOOTER_Y + 6, MUTED);
            this.drawButton(graphics, CLOSE_X, FOOTER_Y, CLOSE_WIDTH, BUTTON_HEIGHT,
                    "gui.yutong_flag.picker.close", true, localMouseX, localMouseY);
        } finally {
            graphics.pose().popPose();
        }
    }

    private boolean renderCell(GuiGraphics graphics, int cell, int index, boolean hovered, boolean allowLocalDecode) {
        int column = cell % ImagePickerGrid.COLUMNS;
        int row = cell / ImagePickerGrid.COLUMNS;
        int x = GRID_LEFT + column * (ImagePickerGrid.CELL_WIDTH + ImagePickerGrid.GAP_X);
        int y = GRID_TOP + row * (ImagePickerGrid.CELL_HEIGHT + ImagePickerGrid.GAP_Y);
        String key = this.items.get(index);
        boolean selected = key.equals(this.selectedKey);
        int border = selected ? GOLD : hovered ? HOVER : CELL_BORDER;
        int thickness = selected ? 2 : 1;
        graphics.fill(x - thickness, y - thickness,
                x + ImagePickerGrid.CELL_WIDTH + thickness,
                y + ImagePickerGrid.CELL_HEIGHT + thickness, border);
        graphics.fill(x, y, x + ImagePickerGrid.CELL_WIDTH, y + ImagePickerGrid.CELL_HEIGHT,
                selected ? CELL_SELECTED : hovered ? CELL_HOVER : CELL_BG);

        int thumbX = x + 4;
        int thumbY = y + 4;
        for (int ty = 0; ty < THUMB_HEIGHT; ty += 8) {
            for (int tx = 0; tx < THUMB_WIDTH; tx += 8) {
                int shade = ((tx / 8) + (ty / 8)) % 2 == 0 ? 0xFF0D1822 : 0xFF172634;
                graphics.fill(thumbX + tx, thumbY + ty,
                        Math.min(thumbX + THUMB_WIDTH, thumbX + tx + 8),
                        Math.min(thumbY + THUMB_HEIGHT, thumbY + ty + 8), shade);
            }
        }

        ClientImageCache.TrackedTexture texture = null;
        if (this.source == Source.LOCAL) {
            try {
                texture = LocalThumbnailCache.get(Path.of(key), allowLocalDecode);
                if (texture == null && allowLocalDecode) {
                    allowLocalDecode = false;
                }
            } catch (RuntimeException ignored) {
                texture = null;
                allowLocalDecode = false;
            }
        } else {
            texture = ClientImageCache.get(key);
        }
        if (texture == null) {
            String messageKey = this.source == Source.SERVER
                    ? "gui.yutong_flag.picker.loading" : "gui.yutong_flag.picker.unavailable";
            graphics.drawCenteredString(this.font, Component.translatable(messageKey),
                    thumbX + THUMB_WIDTH / 2, thumbY + THUMB_HEIGHT / 2 - 4, MUTED);
        } else {
            ImagePickerGrid.Fit fit = ImagePickerGrid.fit(texture.width(), texture.height(),
                    THUMB_WIDTH, THUMB_HEIGHT);
            graphics.blit(texture.location(), thumbX + fit.x(), thumbY + fit.y(), fit.width(), fit.height(),
                    0.0F, 0.0F, texture.width(), texture.height(), texture.width(), texture.height());
        }

        String fullLabel = this.source == Source.LOCAL ? localLabel(key) : shortId(key);
        String label = this.ellipsize(fullLabel, ImagePickerGrid.CELL_WIDTH - 8);
        graphics.drawString(this.font, label, x + 4, y + 75,
                selected ? GOLD : hovered ? TEXT : 0xFFC7D3E2, false);
        return allowLocalDecode;
    }

    private void drawButton(GuiGraphics graphics, int x, int y, int width, int height, String key,
                            boolean enabled, int mouseX, int mouseY) {
        boolean hot = enabled && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        int border = !enabled ? 0xFF2B394B : hot ? HOVER : 0xFF4D6A8A;
        int background = !enabled ? 0xFF18212D : hot ? 0xFF344F6C : 0xFF263C55;
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, border);
        graphics.fill(x, y, x + width, y + height, background);
        graphics.drawCenteredString(this.font, Component.translatable(key),
                x + width / 2, y + (height - 8) / 2, enabled ? TEXT : 0xFF617185);
    }

    private String ellipsize(String value, int maxWidth) {
        if (this.font.width(value) <= maxWidth) {
            return value;
        }
        String dots = "…";
        return this.font.plainSubstrByWidth(value, Math.max(0, maxWidth - this.font.width(dots))) + dots;
    }

    private static String localLabel(String key) {
        try {
            Path fileName = Path.of(key).getFileName();
            return fileName == null ? key : fileName.toString();
        } catch (RuntimeException ignored) {
            return key;
        }
    }

    private static String shortId(String key) {
        return key.length() <= 12 ? key : key.substring(0, 12) + "…";
    }

    private static boolean inside(double x, double y, int rx, int ry, int width, int height) {
        return x >= rx && x < rx + width && y >= ry && y < ry + height;
    }

    private record Frame(float scale, int x, int y) {
        static Frame fit(int viewportWidth, int viewportHeight) {
            int usableWidth = Math.max(1, viewportWidth - 8);
            int usableHeight = Math.max(1, viewportHeight - 8);
            float scale = Math.min(1.0F, Math.min(usableWidth / (float) PANEL_WIDTH,
                    usableHeight / (float) PANEL_HEIGHT));
            int width = Math.max(1, Math.round(PANEL_WIDTH * scale));
            int height = Math.max(1, Math.round(PANEL_HEIGHT * scale));
            return new Frame(scale, Math.max(0, (viewportWidth - width) / 2),
                    Math.max(0, (viewportHeight - height) / 2));
        }

        double localX(double mouseX) {
            return (mouseX - this.x) / this.scale;
        }

        double localY(double mouseY) {
            return (mouseY - this.y) / this.scale;
        }
    }
}
