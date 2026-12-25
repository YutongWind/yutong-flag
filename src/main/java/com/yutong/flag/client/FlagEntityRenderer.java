package com.yutong.flag.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yutong.flag.YutongFlag;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.logic.FlagSoftWave;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Native-alpha flag surface with a free rigid transform and a client-only soft wave.
 * The image remains flat in its own pose; only render-time vertices leave that plane.
 */
@OnlyIn(Dist.CLIENT)
public final class FlagEntityRenderer extends EntityRenderer<FlagEntity> {
    private static final ResourceLocation FALLBACK =
            new ResourceLocation(YutongFlag.MODID, "textures/entity/flag_entity.png");
    private static final float HEIGHT = 1.5F;
    private final float[] waveVertices = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];

    public FlagEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(FlagEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        String imageId = entity.getImageId();
        ResourceLocation texture;
        float width;
        if (imageId == null || imageId.isEmpty()) {
            texture = FALLBACK;
            width = 1.0F;
        } else {
            ClientImageCache.TrackedTexture tracked = ClientImageCache.get(imageId);
            if (tracked == null) {
                return;
            }
            texture = tracked.location();
            width = HEIGHT * tracked.width() / tracked.height();
        }

        // The dispatcher placed us at the entity's network position. Replace only
        // its height with the sub-tick sample of the authoritative motion plan.
        double originY = entity.getPosition(partialTicks).y;
        double renderY = entity.getRenderY(partialTicks);
        poseStack.pushPose();
        poseStack.translate(entity.getOffsetX(), renderY - originY + entity.getOffsetY(), entity.getOffsetZ());
        // The entity origin is the top fastening point; transform around the quad centre.
        poseStack.translate(0.0D, -HEIGHT / 2.0D, 0.0D);
        // Native art faces north. Turn its XY plane with the crank before applying
        // the player's local yaw/pitch/roll offsets, so all three axes follow facing.
        poseStack.mulPose(Axis.YP.rotationDegrees(nativeYawDegrees(entity.getFacing())));
        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getYaw()));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getPitch()));
        poseStack.mulPose(Axis.ZP.rotationDegrees(entity.getRoll()));
        poseStack.scale(entity.getScale(), entity.getScale(), entity.getScale());

        // The wave is a visual sampling of the cloth surface only. Its clock is
        // the interpolated client age, so it stays smooth between server ticks
        // and never changes the authoritative position used by movement.
        double waveSeconds = (entity.tickCount + partialTicks) / 20.0D;
        FlagSoftWave.fillGrid(width, HEIGHT, waveSeconds, waveVertices);

        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vertex = buffers.getBuffer(RenderType.entityTranslucent(texture));
        for (int row = 0; row < FlagSoftWave.ROWS; row++) {
            for (int col = 0; col < FlagSoftWave.COLUMNS; col++) {
                // Counter-clockwise from the bottom-left of each cell, matching
                // the winding of the former single quad.
                addVertex(vertex, pose, vertexAt(col, row + 1),
                        uv(col, FlagSoftWave.COLUMNS), uv(row + 1, FlagSoftWave.ROWS));
                addVertex(vertex, pose, vertexAt(col + 1, row + 1),
                        uv(col + 1, FlagSoftWave.COLUMNS), uv(row + 1, FlagSoftWave.ROWS));
                addVertex(vertex, pose, vertexAt(col + 1, row),
                        uv(col + 1, FlagSoftWave.COLUMNS), uv(row, FlagSoftWave.ROWS));
                addVertex(vertex, pose, vertexAt(col, row),
                        uv(col, FlagSoftWave.COLUMNS), uv(row, FlagSoftWave.ROWS));
            }
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffers, packedLight);
    }

    private int vertexAt(int col, int row) {
        return (row * (FlagSoftWave.COLUMNS + 1) + col) * FlagSoftWave.STRIDE;
    }

    private static float uv(int index, int subdivisions) {
        return index / (float) subdivisions;
    }

    private void addVertex(VertexConsumer vertex, PoseStack.Pose pose, int at, float u, float v) {
        Matrix4f position = pose.pose();
        Matrix3f normal = pose.normal();
        int brightness = Math.round(waveVertices[at + 6] * 255.0F);
        vertex.vertex(position, waveVertices[at], waveVertices[at + 1], waveVertices[at + 2])
                .color(brightness, brightness, brightness, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(normal, waveVertices[at + 3], waveVertices[at + 4], waveVertices[at + 5]).endVertex();
    }

    /** Same clockwise quarter turns as the blockstate model variants (y=0/90/180/270). */
    private static float nativeYawDegrees(Direction facing) {
        return switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> -180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(FlagEntity entity) {
        return FALLBACK;
    }
}
