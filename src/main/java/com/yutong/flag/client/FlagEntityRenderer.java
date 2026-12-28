package com.yutong.flag.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yutong.flag.YutongFlag;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.logic.FlagSoftWave;
import com.yutong.flag.logic.FlagSymmetry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import net.minecraft.world.phys.Vec3;

/**
 * Alpha-cutout, non-translucent flag surface rendered only through vanilla entity rendering.
 * Exactly one live entity carrying the same synced core position (the lowest entity id)
 * may draw the cloth and shadow. The core position arrives through entity metadata;
 * server-only NBT or binding fields are never used to decide whether a client may draw.
 * Geometry is born in the mast frame: +X flies toward the player's right hand,
 * +Y is the mast's up axis and +Z faces the player who placed the core. The
 * origin is the hoist's top attachment on the mast axis. Wave samples are
 * generated there before the pose is rotated, so the animation turns with it.
 */
@OnlyIn(Dist.CLIENT)
public final class FlagEntityRenderer extends EntityRenderer<FlagEntity> {
    private static final ResourceLocation FALLBACK =
            new ResourceLocation(YutongFlag.MODID, "textures/entity/flag_entity.png");
    private static final float HEIGHT = 1.5F;
    private final float[] waveVertices = new float[FlagSoftWave.vertexCount() * FlagSoftWave.STRIDE];

    public FlagEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        // 0 disables vanilla's shadow pass completely. Keep a normal entity-sized
        // footprint (and opaque rendering below) so shadow maps also see the flag.
        this.shadowRadius = 0.6F;
    }

    /**
     * Hidden flags and non-owning duplicates must not enter vanilla entity dispatch.
     * render() alone only skips the cloth: the dispatcher draws its shadow afterwards.
     */
    @Override
    public boolean shouldRender(FlagEntity entity, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        BlockPos bound = entity.getBoundPos();
        return bound != null && entity.isVisible() && isCanonical(entity, bound)
                && super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public void render(FlagEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        BlockPos bound = entity.getBoundPos();
        if (bound == null || !entity.isVisible() || !isCanonical(entity, bound)) {
            return;
        }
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

        // The dispatcher already applied getRenderOffset's continuous plan height.
        // Offsets stay in world axes; all rotations pivot at the mast attachment.
        poseStack.pushPose();
        poseStack.translate(entity.getOffsetX(), entity.getOffsetY(), entity.getOffsetZ());
        // The mast frame is defined from the core's saved horizontal facing.
        // Apply it first; user rotations and the complete wave are then in this
        // same frame. Yaw is a rotation about the mast's vertical axis.
        poseStack.mulPose(Axis.YP.rotationDegrees(nativeYawDegrees(entity.getFacing())));
        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getYaw()));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getPitch()));
        poseStack.mulPose(Axis.ZP.rotationDegrees(entity.getRoll()));
        poseStack.scale(entity.getScale(), entity.getScale(), entity.getScale());

        // The wave is a visual sampling in the same mast-local coordinates.
        // Its clock is the interpolated client age, smooth between server ticks.
        double waveSeconds = (entity.tickCount + partialTicks) / 20.0D;
        FlagSoftWave.fillGrid(width, HEIGHT, waveSeconds, entity.getWaveAmplitude(), waveVertices);
        FlagSymmetry symmetry = entity.getSymmetry();
        boolean mirrorU = symmetry.mirrorsU();
        boolean mirrorV = symmetry.mirrorsV();

        PoseStack.Pose pose = poseStack.last();
        // PNG alpha is preserved as an alpha-tested cutout, not blended translucency.
        // Shader packs can therefore cast the flag in shadow maps like a normal mob.
        VertexConsumer vertex = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        for (int row = 0; row < FlagSoftWave.ROWS; row++) {
            for (int col = 0; col < FlagSoftWave.COLUMNS; col++) {
                // Counter-clockwise from the bottom-left of each cell, matching
                // the winding of the former single quad.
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
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffers, packedLight);
    }

    /**
     * Vanilla supplies the render origin from quantized network positions. Offset
     * only the visual entity by the difference to the continuous sampled height;
     * the authoritative entity coordinates and vanilla shadow dispatch stay put.
     */
    @Override
    public Vec3 getRenderOffset(FlagEntity entity, float partialTicks) {
        double originY = entity.getPosition(partialTicks).y;
        return new Vec3(0.0D, entity.getRenderY(partialTicks) - originY, 0.0D);
    }

    /**
     * Select one owner from the client's loaded entity list. Rendering a duplicate is
     * never allowed to contribute a second cloth or shadow in vanilla's entity pass.
     */
    private static boolean isCanonical(FlagEntity entity, BlockPos bound) {
        if (!(entity.level() instanceof ClientLevel level) || !entity.isAlive()) {
            return false;
        }
        int owner = Integer.MAX_VALUE;
        for (Entity candidate : level.entitiesForRendering()) {
            if (candidate.isAlive() && candidate instanceof FlagEntity flag && flag.isBoundTo(bound)) {
                owner = Math.min(owner, flag.getId());
            }
        }
        return entity.getId() == owner;
    }

    private int vertexAt(int col, int row) {
        return (row * (FlagSoftWave.COLUMNS + 1) + col) * FlagSoftWave.STRIDE;
    }

    private static float uv(int index, int subdivisions) {
        return index / (float) subdivisions;
    }

    private void addVertex(VertexConsumer vertex, PoseStack.Pose pose, int at, float u, float v,
                           boolean mirrorU, boolean mirrorV) {
        Matrix4f position = pose.pose();
        Matrix3f normal = pose.normal();
        int brightness = Math.round(waveVertices[at + 6] * 255.0F);
        // Mirror the sampled picture inside the same cloth footprint. The hoist
        // stays on the mast and the wind still travels from hoist to free edge.
        u = mirrorU ? 1.0F - u : u;
        v = mirrorV ? 1.0F - v : v;
        vertex.vertex(position, waveVertices[at], waveVertices[at + 1], waveVertices[at + 2])
                .color(brightness, brightness, brightness, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(normal, waveVertices[at + 3], waveVertices[at + 4], waveVertices[at + 5]).endVertex();
    }

    /**
     * Turns the mast-local +X axis onto the saved Facing vector. Facing is the
     * player's right-hand direction when the core was placed, so +Z (the art's
     * front) ends up facing toward that player for every placement direction.
     */
    private static float nativeYawDegrees(Direction facing) {
        return switch (facing) {
            case EAST -> 0.0F;
            case SOUTH -> -90.0F;
            case WEST -> 180.0F;
            case NORTH -> 90.0F;
            default -> 0.0F;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(FlagEntity entity) {
        return FALLBACK;
    }
}
