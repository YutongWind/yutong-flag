package com.yutong.flag.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yutong.flag.YutongFlag;
import com.yutong.flag.entity.FlagEntity;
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

/** Integer-space quadrilateral with native-alpha RGBA texture and a free rigid transform. */
@OnlyIn(Dist.CLIENT)
public final class FlagEntityRenderer extends EntityRenderer<FlagEntity> {
    private static final ResourceLocation FALLBACK =
            new ResourceLocation(YutongFlag.MODID, "textures/entity/flag_entity.png");
    private static final float HEIGHT = 1.5F;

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

        PoseStack.Pose pose = poseStack.last();
        Matrix4f position = pose.pose();
        Matrix3f normal = pose.normal();
        VertexConsumer vertex = buffers.getBuffer(RenderType.entityTranslucent(texture));
        float left = -width / 2.0F;
        float right = width / 2.0F;
        float bottom = -HEIGHT / 2.0F;
        float top = HEIGHT / 2.0F;
        addVertex(vertex, position, normal, left, bottom, 0.0F, 0.0F, 1.0F);
        addVertex(vertex, position, normal, right, bottom, 0.0F, 1.0F, 1.0F);
        addVertex(vertex, position, normal, right, top, 0.0F, 1.0F, 0.0F);
        addVertex(vertex, position, normal, left, top, 0.0F, 0.0F, 0.0F);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffers, packedLight);
    }

    private static void addVertex(VertexConsumer vertex, Matrix4f position, Matrix3f normal,
                                  float x, float y, float z, float u, float v) {
        vertex.vertex(position, x, y, z).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(normal, 0.0F, 0.0F, 1.0F).endVertex();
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
