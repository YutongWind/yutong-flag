package com.yutong.flag.logic;

import java.util.Locale;

/**
 * Pure log formatting for the opt-in performance probes. Keeping the complete
 * records here lets ordinary JUnit tests exercise the exact strings without a
 * game client or server.
 */
public final class ProbeLogFormat {
    private static final String CLIENT_ENVIRONMENT =
            "client window=%.2fs connection=%s mods=[%s] effectiveFarLimit=%d loadedViews=%d renderer=[%s]";
    private static final String CLIENT_WINDOW =
            "client window=%.2fs frames=%d fps=%.1f frameAvg=%.2fms frameMax=%.2fms slow>=33/50/100ms=%d/%d/%d gameTicks=%d "
                    + "| farPass calls=%d avg=%.3fms max=%.3fms drawnFlags=%d | farScene statesPerFrame=%.1f trackedPerFrame=%.1f "
                    + "placed=%d missingTexture=%d skippedTracked=%d outsideRange=%d lod1/2/4/8=%d/%d/%d/%d "
                    + "| near calls=%d drawn=%d triangles=%d avgMesh=%.3fms maxMesh=%.3fms "
                    + "| net viewRx=%d removeRx=%d settingsRx=%d imageChunksRx=%d texturesUploaded=%d imageWorkAvg=%.3fms max=%.3fms";
    private static final String SERVER_WINDOW =
            "server window=%.2fs dedicated=%s players=%d directoryEntries=%d maxRenderDistance=%d "
                    + "tickIntervals=%d tickRate=%.1f tickGapAvg=%.2fms tickGapMax=%.2fms slowGap>=60/100/250ms=%d/%d/%d "
                    + "tickWorkCalls=%d tickWorkAvg=%.3fms tickWorkMax=%.3fms "
                    + "viewTx upserts=%d removals=%d imageRequests=%d imageChunks=%d imageBytes=%d";

    private ProbeLogFormat() { }

    public static String clientEnvironment(double seconds, String connection, String graphicsMods,
                                           int effectiveFarLimit, int loadedViews, String rendererInfo) {
        return String.format(Locale.ROOT, CLIENT_ENVIRONMENT, seconds, connection, graphicsMods,
                effectiveFarLimit, loadedViews, rendererInfo);
    }

    public static String clientWindow(Object... values) {
        return String.format(Locale.ROOT, CLIENT_WINDOW, values);
    }

    public static String serverWindow(Object... values) {
        return String.format(Locale.ROOT, SERVER_WINDOW, values);
    }
}
