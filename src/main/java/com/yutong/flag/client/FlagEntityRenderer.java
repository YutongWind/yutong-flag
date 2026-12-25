package com.yutong.flag.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Matrix3f;
import com.yutong.flag.YutongFlag;
import com.yutong.flag.entity.FlagEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Draws a fixed world-oriented fabric plane hanging down from the entity
 * position. Deliberately ignores entity yaw and pitch and runs no animation.
 */
@OnlyIn(Dist.CLIENT)
public class FlagEntityRenderer extends EntityRenderer<FlagEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(YutongFlag.MODID, "textures/entity/flag_entity.png");

    public FlagEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(FlagEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        // Fixed world plane z=0, horizontal span [-0.5, 0.5], top at y=0, bottom at y=-1.5.
        vertex(consumer, pose, normal, -0.5F, -1.5F, 0.0F, 0.0F, 1.0F, packedLight);
        vertex(consumer, pose, normal, 0.5F, -1.5F, 0.0F, 1.0F, 1.0F, packedLight);
        vertex(consumer, pose, normal, 0.5F, 0.0F, 0.0F, 1.0F, 0.0F, packedLight);
        vertex(consumer, pose, normal, -0.5F, 0.0F, 0.0F, 0.0F, 0.0F, packedLight);
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose, Matrix3f normal,
                               float x, float y, float z, float u, float v, int packedLight) {
        consumer.vertex(pose, x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(packedLight)
                .normal(normal, 0.0F, 0.0F, 1.0F)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(FlagEntity entity) {
        return TEXTURE;
    }
}
