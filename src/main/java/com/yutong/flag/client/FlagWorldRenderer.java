package com.yutong.flag.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.yutong.flag.YutongFlag;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.logic.FlagMotion;
import com.yutong.flag.logic.FlagRenderLod;
import com.yutong.flag.logic.FlagRenderPolicy;
import com.yutong.flag.logic.FlagRenderDistance;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.FlagViewState;
import com.yutong.flag.logic.FlagViewStore;
import com.yutong.flag.network.FlagViewSyncPacket;
import com.yutong.flag.network.RenderSettingsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bounded world-space cloth pass. Within the server-authorised radius (or the
 * local fallback while offline) it can
 * reach beyond entity tracking distance, chunk visibility and fog. Outside that
 * radius it creates no cloth and requests no textures. Nearby tracked flags keep
 * using FlagEntityRenderer with normal shadows, governed by vanilla rendering.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = YutongFlag.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class FlagWorldRenderer {
    private static final FlagViewStore VIEWS = new FlagViewStore();
    private static final Map<UUID, MotionSample> MOTION = new HashMap<>();
    private static final FlagShapeRenderer SHAPE = new FlagShapeRenderer();
    private static final FlagRenderPolicy RENDER_POLICY = new FlagRenderPolicy();
    private static final double NANOS_PER_TICK = 1_000_000_000.0D / FlagMotion.TICKS_PER_SECOND;
    private static final float NEAR_PLANE = 0.05F;
    private static final float MAX_FAR_PLANE = 250_000_000.0F;

    private FlagWorldRenderer() { }

    private record MotionSample(FlagViewState state, long startNanos) { }
    private record Placement(FlagViewState state, double renderY, int lodStep) { }

    /** Called on the client thread by ClientPacketHandler. */
    public static void handleSync(FlagViewSyncPacket packet) {
        if (!packet.present()) {
            VIEWS.remove(packet.flagId());
            MOTION.remove(packet.flagId());
            return;
        }
        FlagViewState state = packet.state();
        if (state != null && FlagViewState.isValid(state)) { VIEWS.upsert(state); }
    }

    public static void clearSession() {
        VIEWS.clear();
        MOTION.clear();
    }

    /** Drop the previous connection's authority; called on logout, not again on login. */
    public static void resetRenderPolicy() {
        RENDER_POLICY.clearServerLimit();
    }

    /** Server-owned limit from login/reload; the local file is no longer consulted while connected. */
    public static void handleRenderSettings(RenderSettingsPacket packet) {
        RENDER_POLICY.acceptServerLimit(packet.maxRenderDistance());
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) { return; }
        long probeStarted = ClientPerformanceProbe.beginFrame();
        try {
            renderDistant(event, probeStarted != 0L);
        } finally {
            ClientPerformanceProbe.endFrame(probeStarted);
        }
    }

    private static void renderDistant(RenderLevelStageEvent event, boolean probe) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) { return; }
        List<FlagViewState> states = VIEWS.forDimension(level.dimension().location().toString());
        if (states.isEmpty()) {
            if (probe) { ClientPerformanceProbe.recordFarScene(0, 0); }
            return;
        }
        MOTION.keySet().removeIf(id -> VIEWS.find(id) == null);
        int maxRenderDistance = RENDER_POLICY.effectiveDistance(FlagConfig.maxRenderDistance());
        if (maxRenderDistance <= 0) {
            if (probe) { ClientPerformanceProbe.recordFarScene(states.size(), 0); }
            return;
        }

        List<FlagEntity> trackedEntities = new ArrayList<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof FlagEntity flag) { trackedEntities.add(flag); }
        }
        if (probe) { ClientPerformanceProbe.recordFarScene(states.size(), trackedEntities.size()); }

        long now = System.nanoTime();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        double waveSeconds = (level.getGameTime() + event.getPartialTick()) / 20.0D;
        List<Placement> placements = new ArrayList<>();
        double farthestReach = 0.0D;
        for (FlagViewState state : states) {
            double renderY = renderY(state, now);
            double dx = state.poleX() + 0.5D - camera.x;
            double dy = renderY - camera.y;
            double dz = state.poleZ() + 0.5D - camera.z;
            if (!FlagRenderDistance.isWithin(dx, dy, dz, maxRenderDistance)) {
                if (probe) { ClientPerformanceProbe.recordFarOutOfRange(); }
                continue;
            }
            // Only the canonical tracked entity draws the near cloth. A stale
            // non-owner must not suppress this pass while that owner is not tracked.
            int trackedOwner = Integer.MAX_VALUE;
            for (FlagEntity flag : trackedEntities) {
                if (flag.isAlive() && flag.isBoundTo(state.poleX(), state.poleY(), state.poleZ())) {
                    trackedOwner = Math.min(trackedOwner, flag.getId());
                }
            }
            if (trackedOwner != Integer.MAX_VALUE) {
                if (probe) { ClientPerformanceProbe.recordFarSkippedTracked(); }
                continue;
            }
            int lodStep = FlagRenderLod.stepForDistanceSquared(dx * dx + dy * dy + dz * dz);
            if (probe) { ClientPerformanceProbe.recordFarPlaced(lodStep); }
            placements.add(new Placement(state, renderY, lodStep));
            farthestReach = Math.max(farthestReach, reachFromCamera(state, camera, renderY));
        }
        if (placements.isEmpty()) { return; }

        // Ordinary entity rendering is clipped at the vanilla far plane and fades into fog.
        // For the distant-only pass extend just the projection used while flushing this batch.
        // The projection and fog values are restored before later world-render stages run.
        Matrix4f projection = event.getProjectionMatrix();
        float vanillaFar = minecraft.gameRenderer.getDepthFar();
        float wantedFar = (float) Math.min(MAX_FAR_PLANE, Math.max(vanillaFar, Math.ceil(farthestReach * 1.10D + 16.0D)));
        boolean extended = wantedFar > vanillaFar && wantedFar > 0.0F;
        Matrix4f farProjection = extended ? extendedProjection(projection, wantedFar) : projection;
        if (farProjection == null) {
            extended = false;
            farProjection = projection;
        }
        Matrix4f previousProjection = RenderSystem.getProjectionMatrix();
        float previousFogStart = RenderSystem.getShaderFogStart();
        float previousFogEnd = RenderSystem.getShaderFogEnd();
        FogShape previousFogShape = RenderSystem.getShaderFogShape();
        boolean drew = false;
        try {
            if (extended) { RenderSystem.setProjectionMatrix(farProjection, VertexSorting.DISTANCE_TO_ORIGIN); }
            // The cutout shader still runs its fog stage, so move the range beyond this batch.
            RenderSystem.setShaderFogStart(wantedFar);
            RenderSystem.setShaderFogEnd(wantedFar * 2.0F);
            RenderSystem.setShaderFogShape(FogShape.SPHERE);
            for (Placement placement : placements) {
                FlagViewState state = placement.state();
                poseStack.pushPose();
                try {
                    poseStack.translate(state.poleX() + 0.5D - camera.x, placement.renderY() - camera.y,
                            state.poleZ() + 0.5D - camera.z);
                    boolean submitted = SHAPE.render(poseStack, buffers, state.imageId(), state.transform(),
                            FlagViewState.nativeYawDegrees(state.facing()), waveSeconds,
                            placement.lodStep());
                    if (probe) { ClientPerformanceProbe.recordFarResult(submitted); }
                    if (submitted) { drew = true; }
                } finally {
                    poseStack.popPose();
                }
            }
            if (drew) { buffers.endBatch(); }
        } finally {
            if (extended) { RenderSystem.setProjectionMatrix(previousProjection, VertexSorting.DISTANCE_TO_ORIGIN); }
            RenderSystem.setShaderFogStart(previousFogStart);
            RenderSystem.setShaderFogEnd(previousFogEnd);
            RenderSystem.setShaderFogShape(previousFogShape);
        }
    }

    /** Distance at which the complete transformed cloth can still lie, including its offsets and wave. */
    private static double reachFromCamera(FlagViewState state, Vec3 camera, double renderY) {
        FlagTransform transform = state.transform();
        float width = 1.0F;
        if (!state.imageId().isEmpty()) {
            ClientImageCache.TrackedTexture tracked = ClientImageCache.get(state.imageId());
            width = tracked == null ? FlagShapeRenderer.HEIGHT
                    : FlagShapeRenderer.HEIGHT * tracked.width() / tracked.height();
        }
        double dx = state.poleX() + 0.5D - camera.x;
        double dy = renderY - camera.y;
        double dz = state.poleZ() + 0.5D - camera.z;
        double offsetReach = Math.abs(transform.offsetX()) + Math.abs(transform.offsetY()) + Math.abs(transform.offsetZ());
        double geometryReach = transform.scale() * (Math.hypot(width, FlagShapeRenderer.HEIGHT) + 2.0D);
        return Math.sqrt(dx * dx + dy * dy + dz * dz) + offsetReach + geometryReach;
    }

    /**
     * Rebuild the current perspective with a farther clip plane, preserving its effective
     * vertical field of view (including zoom/FOV effects). Returns null for unexpected projections.
     */
    private static Matrix4f extendedProjection(Matrix4f original, float farPlane) {
        double fx = original.m01();
        double fy = original.m11();
        double fz = original.m21();
        float focal = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.getWindow().getWidth();
        int height = minecraft.getWindow().getHeight();
        if (!(focal > 0.0F) || !Float.isFinite(focal) || width <= 0 || height <= 0) { return null; }
        float fov = (float) (2.0D * Math.atan(1.0D / focal));
        return new Matrix4f().setPerspective(fov, (float) width / height, NEAR_PLANE, farPlane);
    }

    private static double renderY(FlagViewState state, long now) {
        if (!state.moving()) { return state.anchorY(); }
        MotionSample sample = MOTION.get(state.flagId());
        if (sample == null || !sample.state().equals(state)) {
            sample = new MotionSample(state, now);
            MOTION.put(state.flagId(), sample);
        }
        double elapsedTicks = (now - sample.startNanos()) / NANOS_PER_TICK;
        return FlagMotion.sampleY(state.anchorY(), state.targetY(), state.remainingTicks(), elapsedTicks);
    }

    static int probeEffectiveDistance() { return RENDER_POLICY.effectiveDistance(FlagConfig.maxRenderDistance()); }

    static int probeViewCount() { return VIEWS.size(); }
}
