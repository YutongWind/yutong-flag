package com.yutong.flag.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yutong.flag.YutongFlag;
import com.yutong.flag.logic.FlagSoftWave;
import com.yutong.flag.logic.FlagSymmetry;
import com.yutong.flag.logic.FlagTransform;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * One alpha-cutout cloth mesh shared by the normal entity renderer and the
 * distance-independent world pass. The caller places the mast-top origin;
 * this renderer adds the saved offsets, rotations, scale and soft wave.
 */
@OnlyIn(Dist.CLIENT)
final class FlagShapeRenderer {
    static final ResourceLocation FALLBACK =
            new ResourceLocation(YutongFlag.MODID, "textures/entity/flag_entity.png");
    static final float HEIGHT = 1.5F;
    private final float[] waveVertices = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];

    /** @return false while the requested server image is still unavailable, true after submitting the cloth. */
    boolean render(PoseStack poseStack, MultiBufferSource buffers, String imageId, FlagTransform transform,
                   float nativeYaw, double waveSeconds) {
        ResourceLocation texture;
        float width;
        if (imageId == null || imageId.isEmpty()) {
            texture = FALLBACK;
            width = 1.0F;
        } else {
            ClientImageCache.TrackedTexture tracked = ClientImageCache.get(imageId);
            if (tracked == null) { return false; }
            texture = tracked.location();
            width = HEIGHT * tracked.width() / tracked.height();
        }

        poseStack.pushPose();
        try {
            poseStack.translate(transform.offsetX(), transform.offsetY(), transform.offsetZ());
            poseStack.mulPose(Axis.YP.rotationDegrees(nativeYaw));
            poseStack.mulPose(Axis.YP.rotationDegrees(transform.yaw()));
            poseStack.mulPose(Axis.XP.rotationDegrees(transform.pitch()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(transform.roll()));
            float scale = transform.scale();
            poseStack.scale(scale, scale, scale);
            FlagSoftWave.fillGrid(width, HEIGHT, waveSeconds, transform.waveAmplitude(), this.waveVertices);
            FlagSymmetry symmetry = transform.symmetry();
            boolean mirrorU = symmetry.mirrorsU();
            boolean mirrorV = symmetry.mirrorsV();
            PoseStack.Pose pose = poseStack.last();
            // PNG alpha stays an opaque cutout so shadows and shader packs see a normal solid surface.
            VertexConsumer vertex = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
            for (int row = 0; row < FlagSoftWave.ROWS; row++) {
                for (int col = 0; col < FlagSoftWave.COLUMNS; col++) {
                    addVertex(vertex, pose, vertexAt(col, row + 1),
                            uv(col, FlagSoftWave.COLUMNS), uv(row + 1, FlagSoftWave.ROWS), mirrorU, mirrorV);
                    addVertex(vertex, pose, vertexAt(col + 1, row + 1),
                            uv(col + 1, FlagSoftWave.COLUMNS), uv(row + 1, FlagSoftWave.ROWS), mirrorU, mirrorV);
                    addVertex(vertex, pose, vertexAt(col + 1, row),
                            uv(col + 1, FlagSoftWave.COLUMNS), uv(row, FlagSoftWave.ROWS), mirrorU, mirrorV);
                    addVertex(vertex, pose, vertexAt(col, row),
                            uv(col, FlagSoftWave.COLUMNS), uv(row, FlagSoftWave.ROWS), mirrorU, mirrorV);
                }
            }
            return true;
        } finally {
            poseStack.popPose();
        }
    }

    private static int vertexAt(int col, int row) {
        return (row * (FlagSoftWave.COLUMNS + 1) + col) * FlagSoftWave.STRIDE;
    }

    private static float uv(int index, int subdivisions) { return index / (float) subdivisions; }

    private void addVertex(VertexConsumer vertex, PoseStack.Pose pose, int at, float u, float v,
                           boolean mirrorU, boolean mirrorV) {
        Matrix4f position = pose.pose();
        Matrix3f normal = pose.normal();
        int brightness = Math.round(this.waveVertices[at + 6] * 255.0F);
        u = mirrorU ? 1.0F - u : u;
        v = mirrorV ? 1.0F - v : v;
        vertex.vertex(position, this.waveVertices[at], this.waveVertices[at + 1], this.waveVertices[at + 2])
                .color(brightness, brightness, brightness, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(normal, this.waveVertices[at + 3], this.waveVertices[at + 4], this.waveVertices[at + 5]).endVertex();
    }
}
