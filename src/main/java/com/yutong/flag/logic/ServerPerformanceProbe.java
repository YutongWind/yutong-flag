package com.yutong.flag.logic;

import com.yutong.flag.config.FlagConfig;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * Opt-in server-side counters for the multiplayer investigation. It reports
 * only aggregate counts and timing, never player names, UUIDs or positions.
 */
public final class ServerPerformanceProbe {
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong-flag-probe");
    // A healthy server ticks every 50 ms. Use tick-specific thresholds rather
    // than the client frame thresholds (33/50/100 ms), which would flag nearly
    // every normal tick as slow. Reports are tick-spacing outliers only.
    private static final PerformanceProbeWindow WINDOW = new PerformanceProbeWindow(
            PerformanceProbeWindow.DEFAULT_INTERVAL_NANOS, 60_000_000L, 100_000_000L, 250_000_000L);
    private static MinecraftServer server;
    private static boolean inTick;
    private static long tickStartedNanos;
    private static long viewUpserts;
    private static long viewRemovals;
    private static long imageRequests;
    private static long imageChunks;
    private static long imageBytes;

    private ServerPerformanceProbe() { }

    public static void beginTick(MinecraftServer currentServer, long nowNanos) {
        if (!FlagConfig.performanceProbeEnabled()) {
            clear();
            return;
        }
        server = currentServer;
        WINDOW.recordSample(nowNanos);
        tickStartedNanos = nowNanos;
        inTick = true;
    }

    public static void endTick(long nowNanos) {
        if (!inTick) { return; }
        inTick = false;
        long duration = nowNanos - tickStartedNanos;
        WINDOW.recordWork(duration);
        if (!WINDOW.isDue(nowNanos)) { return; }
        logWindow(nowNanos);
        WINDOW.roll(nowNanos);
        clearWindowCounters();
    }

    public static void recordViewPacket(boolean upsert) {
        if (!FlagConfig.performanceProbeEnabled()) { return; }
        if (upsert) { viewUpserts++; } else { viewRemovals++; }
    }

    public static void recordImageRequest(int chunks, long bytes) {
        if (!FlagConfig.performanceProbeEnabled()) { return; }
        imageRequests++;
        imageChunks += Math.max(0, chunks);
        imageBytes += Math.max(0L, bytes);
    }

    public static void clear() {
        WINDOW.discard();
        inTick = false;
        tickStartedNanos = 0L;
        server = null;
        clearWindowCounters();
    }

    private static void clearWindowCounters() {
        viewUpserts = 0L;
        viewRemovals = 0L;
        imageRequests = 0L;
        imageChunks = 0L;
        imageBytes = 0L;
    }

    private static void logWindow(long nowNanos) {
        MinecraftServer current = server;
        if (current == null) { return; }
        long ticks = WINDOW.samples();
        long windowNanos = nowNanos - WINDOW.windowStartNanos();
        double seconds = windowNanos <= 0L ? 0.0D : windowNanos / 1_000_000_000.0D;
        double ticksPerSecond = seconds > 0.0D ? ticks / seconds : 0.0D;
        LOGGER.info(String.format(Locale.ROOT,
                "server window=%.2fs dedicated=%s players=%d directoryEntries=%d maxRenderDistance=%d "
                        + "tickIntervals=%d tickRate=%.1f tickGapAvg=%.2fms tickGapMax=%.2fms slowGap>=60/100/250ms=%d/%d/%d "
                        + "tickWorkCalls=%d tickWorkAvg=%.3fms tickWorkMax=%.3fms "
                        + "viewTx upserts=%d removals=%d imageRequests=%d imageChunks=%d imageBytes=%d",
                seconds, current.isDedicatedServer(), current.getPlayerList().getPlayerCount(),
                FlagDirectorySavedData.get(current).entries().size(), FlagConfig.maxRenderDistance(),
                ticks, ticksPerSecond, WINDOW.averageSampleNanos() / 1_000_000.0D,
                WINDOW.maxSampleNanos() / 1_000_000.0D, WINDOW.slowSamples(), WINDOW.verySlowSamples(),
                WINDOW.severeSamples(), WINDOW.workSamples(), WINDOW.averageWorkNanos() / 1_000_000.0D,
                WINDOW.maxWorkNanos() / 1_000_000.0D, viewUpserts, viewRemovals, imageRequests,
                imageChunks, imageBytes));
    }
}
