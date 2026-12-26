package com.yutong.flag.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.logic.FlagRenderLod;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.FlagViewState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Normal tracked entity path: retains vanilla shadow casting and sub-tick
 * motion interpolation. Far flags use the same shape through FlagWorldRenderer.
 */
@OnlyIn(Dist.CLIENT)
public final class FlagEntityRenderer extends EntityRenderer<FlagEntity> {
    private final FlagShapeRenderer shape = new FlagShapeRenderer();

    public FlagEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.6F;
    }

    @Override
    public void render(FlagEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        BlockPos bound = entity.getBoundPos();
        // One core has one cloth owner even if an old save still contains duplicate bound entities.
        // The lowest entity id is canonical; the same rule is used on every render pass and shadow pass.
        if (bound == null || !isCanonical(entity, bound)) { return; }
        long probeStarted = ClientPerformanceProbe.beginNear();
        double originY = entity.getPosition(partialTicks).y;
        double renderY = entity.getRenderY(partialTicks);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        int lodStep = FlagRenderLod.stepForDistanceSquared(camera.distanceToSqr(entity.getX(), renderY, entity.getZ()));
        FlagTransform transform = new FlagTransform(entity.getOffsetX(), entity.getOffsetY(), entity.getOffsetZ(),
                entity.getScale(), entity.getYaw(), entity.getPitch(), entity.getRoll(), entity.getWaveAmplitude(),
                entity.getSymmetry());
        // The dispatcher already applied entity.getPosition(partialTicks). Only
        // replace its height with the sub-tick sample, then let the shared shape
        // add offsets and rotate around the mast attachment.
        double waveSeconds = (entity.level().getGameTime() + partialTicks) / 20.0D;
        boolean drawn;
        poseStack.pushPose();
        try {
            poseStack.translate(0.0D, renderY - originY, 0.0D);
            drawn = this.shape.render(poseStack, buffers, entity.getImageId(), transform,
                    FlagViewState.nativeYawDegrees(entity.getFacing().getSerializedName()), waveSeconds, lodStep);
            ClientPerformanceProbe.endNear(probeStarted, drawn, lodStep);
        } finally {
            poseStack.popPose();
        }
        if (drawn) { super.render(entity, entityYaw, partialTicks, poseStack, buffers, packedLight); }
    }

    private static boolean isCanonical(FlagEntity entity, BlockPos bound) {
        if (!(entity.level() instanceof ClientLevel level)) { return false; }
        int owner = Integer.MAX_VALUE;
        for (Entity candidate : level.entitiesForRendering()) {
            if (candidate.isAlive() && candidate instanceof FlagEntity flag && flag.isBoundTo(bound)) {
                owner = Math.min(owner, candidate.getId());
            }
        }
        return entity.isAlive() && entity.getId() == owner;
    }

    @Override
    public ResourceLocation getTextureLocation(FlagEntity entity) { return FlagShapeRenderer.FALLBACK; }
}
