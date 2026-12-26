package com.yutong.flag.logic;

/**
 * Fits the fixed 600x384 console canvas into Minecraft's current GUI-scaled viewport.
 * Rendering and pointer coordinates use the same mapping, so a smaller x4 window
 * keeps every control reachable without changing the player's global GUI-scale option.
 */
public record FlagScreenFit(float scale, int originX, int originY, int width, int height) {
    public static final int DESIGN_WIDTH = 600;
    public static final int DESIGN_HEIGHT = 384;
    private static final int EDGE_MARGIN = 4;

    public static FlagScreenFit fit(int guiWidth, int guiHeight) {
        int viewWidth = Math.max(1, guiWidth);
        int viewHeight = Math.max(1, guiHeight);
        float availableWidth = Math.max(1, viewWidth - 2 * EDGE_MARGIN);
        float availableHeight = Math.max(1, viewHeight - 2 * EDGE_MARGIN);
        float fitted = Math.min(1.0F, Math.min(availableWidth / DESIGN_WIDTH, availableHeight / DESIGN_HEIGHT));
        float scale = Float.isFinite(fitted) && fitted > 0.0F ? fitted : 1.0F;
        int width = Math.max(1, Math.round(DESIGN_WIDTH * scale));
        int height = Math.max(1, Math.round(DESIGN_HEIGHT * scale));
        int originX = Math.max(0, (viewWidth - width) / 2);
        int originY = Math.max(0, (viewHeight - height) / 2);
        return new FlagScreenFit(scale, originX, originY, width, height);
    }

    public double toDesignX(double logicalMouseX) {
        return (logicalMouseX - this.originX) / this.scale;
    }

    public double toDesignY(double logicalMouseY) {
        return (logicalMouseY - this.originY) / this.scale;
    }

    public double toDesignDelta(double logicalDelta) {
        return logicalDelta / this.scale;
    }

    public boolean containsLogical(double logicalMouseX, double logicalMouseY) {
        double x = toDesignX(logicalMouseX);
        double y = toDesignY(logicalMouseY);
        return x >= 0.0D && y >= 0.0D && x <= DESIGN_WIDTH && y <= DESIGN_HEIGHT;
    }
}
