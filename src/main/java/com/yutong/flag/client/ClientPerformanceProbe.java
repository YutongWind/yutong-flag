package com.yutong.flag.client;

import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.logic.FlagRenderLod;
import com.yutong.flag.logic.FlagSoftWave;
import com.yutong.flag.logic.PerformanceProbeWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.ModList;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * Opt-in, render-thread timing for the multiplayer stutter investigation.
 * Disabled by default; when enabled it only counts and logs, never changes a
 * draw, request, distance, animation or network decision.
 */
@OnlyIn(Dist.CLIENT)
public final class ClientPerformanceProbe {
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong-flag-probe");
    private static final PerformanceProbeWindow WINDOW = new PerformanceProbeWindow();

    private static boolean active;
    private static String rendererInfo;
    private static String graphicsMods;
    private static long lastGameTime = -1L;
    private static long gameTimeDelta;

    // Last completed/current reporting window. Only the client render thread mutates these.
    private static long stateSamples;
    private static long trackedSamples;
    private static long outOfRangeFlags;
    private static long skippedTrackedFlags;
    private static long placedFarFlags;
    private static long drawnFarFlags;
    private static long missingTextures;
    private static long farLod1;
    private static long farLod2;
    private static long farLod4;
    private static long farLod8;
    private static long nearCalls;
    private static long nearDrawn;
    private static long nearTriangles;
    private static long nearTotalNanos;
    private static long nearMaxNanos;
    private static long viewUpserts;
    private static long viewRemovals;
    private static long renderSettingPackets;
    private static long imageChunks;
    private static long imageWorkNanos;
    private static long imageWorkMaxNanos;
    private static long texturesUploaded;

    private ClientPerformanceProbe() { }

    /** Starts timing one AFTER_ENTITIES frame. Returns zero without touching the clock while disabled. */
    static long beginFrame() {
        if (!FlagConfig.performanceProbeEnabled()) {
            active = false;
            WINDOW.discard();
            clearWindowCounters();
            return 0L;
        }
        active = true;
        return System.nanoTime();
    }

    static void endFrame(long startedNanos) {
        active = false;
        if (startedNanos == 0L) { return; }
        long now = System.nanoTime();
        WINDOW.recordWork(now - startedNanos);
        WINDOW.recordSample(now);
        observeGameTime();
        if (!WINDOW.isDue(now)) { return; }
        logWindow(now);
        WINDOW.roll(now);
        clearWindowCounters();
    }

    static void recordFarScene(int states, int tracked) {
        if (!active) { return; }
        stateSamples += states;
        trackedSamples += tracked;
    }

    static void recordFarOutOfRange() {
        if (active) { outOfRangeFlags++; }
    }

    static void recordFarSkippedTracked() {
        if (active) { skippedTrackedFlags++; }
    }

    static void recordFarPlaced(int lodStep) {
        if (!active) { return; }
        placedFarFlags++;
        if (lodStep == 1) { farLod1++; }
        else if (lodStep == 2) { farLod2++; }
        else if (lodStep == 4) { farLod4++; }
        else if (lodStep == 8) { farLod8++; }
    }

    static void recordFarResult(boolean drawn) {
        if (!active) { return; }
        if (drawn) { drawnFarFlags++; } else { missingTextures++; }
    }

    /** Times only our shared cloth mesh submission, not the shader pack's later GPU work. */
    static long beginNear() {
        return FlagConfig.performanceProbeEnabled() ? System.nanoTime() : 0L;
    }

    static void endNear(long startedNanos, boolean drawn, int lodStep) {
        if (startedNanos == 0L) { return; }
        long elapsed = System.nanoTime() - startedNanos;
        nearCalls++;
        if (drawn) {
            nearDrawn++;
            nearTriangles += triangles(lodStep);
        }
        nearTotalNanos += elapsed;
        if (elapsed > nearMaxNanos) { nearMaxNanos = elapsed; }
    }

    static void countViewPacket(boolean upsert) {
        if (!FlagConfig.performanceProbeEnabled()) { return; }
        if (upsert) { viewUpserts++; } else { viewRemovals++; }
    }

    static void countRenderSettings() {
        if (FlagConfig.performanceProbeEnabled()) { renderSettingPackets++; }
    }

    static void countTextureUpload() {
        if (FlagConfig.performanceProbeEnabled()) { texturesUploaded++; }
    }

    static long beginImageWork() {
        if (!FlagConfig.performanceProbeEnabled()) { return 0L; }
        imageChunks++;
        return System.nanoTime();
    }

    static void endImageWork(long startedNanos) {
        if (startedNanos == 0L) { return; }
        long elapsed = System.nanoTime() - startedNanos;
        imageWorkNanos += elapsed;
        if (elapsed > imageWorkMaxNanos) { imageWorkMaxNanos = elapsed; }
    }

    static void clearSession() {
        active = false;
        WINDOW.discard();
        clearWindowCounters();
    }

    private static void clearWindowCounters() {
        stateSamples = 0L; trackedSamples = 0L; outOfRangeFlags = 0L; skippedTrackedFlags = 0L;
        placedFarFlags = 0L; drawnFarFlags = 0L; missingTextures = 0L;
        farLod1 = 0L; farLod2 = 0L; farLod4 = 0L; farLod8 = 0L;
        nearCalls = 0L; nearDrawn = 0L; nearTriangles = 0L; nearTotalNanos = 0L; nearMaxNanos = 0L;
        viewUpserts = 0L; viewRemovals = 0L; renderSettingPackets = 0L;
        imageChunks = 0L; imageWorkNanos = 0L; imageWorkMaxNanos = 0L; texturesUploaded = 0L;
        lastGameTime = -1L; gameTimeDelta = 0L;
    }

    private static void observeGameTime() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) { return; }
        long now = level.getGameTime();
        if (lastGameTime >= 0L && now >= lastGameTime) { gameTimeDelta += now - lastGameTime; }
        lastGameTime = now;
    }

    private static void logWindow(long now) {
        long frames = WINDOW.samples();
        long windowNanos = now - WINDOW.windowStartNanos();
        double seconds = windowNanos <= 0L ? 0.0D : windowNanos / 1_000_000_000.0D;
        double fps = windowNanos <= 0L ? 0.0D : frames * 1_000_000_000.0D / windowNanos;
        double frameScale = frames == 0L ? 1.0D : 1.0D / frames;
        double nearAvgMs = nearCalls == 0L ? 0.0D : nearTotalNanos / (double) nearCalls / 1_000_000.0D;
        double imageAvgMs = imageChunks == 0L ? 0.0D : imageWorkNanos / (double) imageChunks / 1_000_000.0D;
        Minecraft minecraft = Minecraft.getInstance();
        String connection = minecraft.getSingleplayerServer() != null ? "integrated" : "remote";
        if (rendererInfo == null) { rendererInfo = readRendererInfo(); }
        if (graphicsMods == null) { graphicsMods = readGraphicsMods(); }
        LOGGER.info(String.format(Locale.ROOT,
                "client window=%.2fs connection=%s mods=[%s] effectiveFarLimit=%d loadedViews=%d renderer=[%s]",
                seconds, connection, graphicsMods, FlagWorldRenderer.probeEffectiveDistance(),
                FlagWorldRenderer.probeViewCount(), rendererInfo));
        LOGGER.info(String.format(Locale.ROOT,
                "client window=%.2fs frames=%d fps=%.1f frameAvg=%.2fms frameMax=%.2fms slow>=33/50/100ms=%d/%d/%d gameTicks=%d "
                        + "| farPass calls=%d avg=%.3fms max=%.3fms drawnFlags=%d | farScene statesPerFrame=%.1f trackedPerFrame=%.1f "
                        + "placed=%d missingTexture=%d skippedTracked=%d outsideRange=%d lod1/2/4/8=%d/%d/%d "
                        + "| near calls=%d drawn=%d triangles=%d avgMesh=%.3fms maxMesh=%.3fms "
                        + "| net viewRx=%d removeRx=%d settingsRx=%d imageChunksRx=%d texturesUploaded=%d imageWorkAvg=%.3fms max=%.3fms",
                seconds,
                frames, fps, WINDOW.averageSampleNanos() / 1_000_000.0D, WINDOW.maxSampleNanos() / 1_000_000.0D,
                WINDOW.slowSamples(), WINDOW.verySlowSamples(), WINDOW.severeSamples(), gameTimeDelta,
                WINDOW.workSamples(), WINDOW.averageWorkNanos() / 1_000_000.0D, WINDOW.maxWorkNanos() / 1_000_000.0D,
                drawnFarFlags, stateSamples * frameScale, trackedSamples * frameScale, placedFarFlags,
                missingTextures, skippedTrackedFlags, outOfRangeFlags, farLod1, farLod2, farLod4, farLod8,
                nearCalls, nearDrawn, nearTriangles, nearAvgMs, nearMaxNanos / 1_000_000.0D,
                viewUpserts, viewRemovals, renderSettingPackets, imageChunks, texturesUploaded,
                imageAvgMs, imageWorkMaxNanos / 1_000_000.0D));
    }

    private static long triangles(int lodStep) {
        int step = FlagSoftWave.gridStep(lodStep);
        return 2L * (FlagSoftWave.sampledColumns(step) - 1) * (FlagSoftWave.sampledRows(step) - 1);
    }

    private static String readGraphicsMods() {
        StringBuilder ids = new StringBuilder();
        for (var mod : ModList.get().getMods()) {
            String id = mod.getModId().toLowerCase(Locale.ROOT);
            if (id.contains("oculus") || id.contains("iris") || id.contains("embeddium") || id.contains("rubidium")
                    || id.contains("sodium") || id.contains("distant") || id.contains("optifine")
                    || id.contains("entityculling") || id.contains("ferritecore") || id.contains("modernfix")
                    || id.contains("mohist") || id.contains("mixin") || id.contains("chloride")) {
                if (ids.length() > 0) { ids.append(','); }
                ids.append(id).append('=').append(mod.getVersion());
            }
        }
        return ids.length() == 0 ? "none-detected" : ids.toString().replace('\n', ' ');
    }

    private static String readRendererInfo() {
        try {
            String vendor = cleanGlString(GL11.glGetString(GL11.GL_VENDOR));
            String renderer = cleanGlString(GL11.glGetString(GL11.GL_RENDERER));
            String version = cleanGlString(GL11.glGetString(GL11.GL_VERSION));
            return vendor + " / " + renderer + " / " + version;
        } catch (RuntimeException | LinkageError error) {
            return "unavailable";
        }
    }

    private static String cleanGlString(String value) {
        if (value == null) { return "unknown"; }
        return value.replace('\n', ' ').replace('\r', ' ').trim();
    }
}
