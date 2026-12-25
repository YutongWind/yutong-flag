package com.yutong.flag.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Immutable server-to-client view. The client never predicts or edits authoritative state. */
public record FlagSnapshot(
        BlockPos pos, boolean activated, boolean hasEntity, double entityY, double targetY,
        boolean isMoving, double defaultY, boolean allowed, RequestResult reason,
        String name, String imageId, float offsetX, float offsetY, float offsetZ,
        float scale, float yaw, float pitch, float roll) {

    public FlagSnapshot {
        pos = pos.immutable();
        reason = reason == null ? RequestResult.INVALID_PARAMS : reason;
        name = name == null ? "" : name;
        imageId = imageId == null ? "" : imageId;
    }

    public FlagTransform transform() {
        return new FlagTransform(this.offsetX, this.offsetY, this.offsetZ, this.scale, this.yaw, this.pitch, this.roll);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.pos);
        buf.writeBoolean(this.activated);
        buf.writeBoolean(this.hasEntity);
        buf.writeDouble(this.entityY);
        buf.writeDouble(this.targetY);
        buf.writeBoolean(this.isMoving);
        buf.writeDouble(this.defaultY);
        buf.writeBoolean(this.allowed);
        buf.writeVarInt(this.reason.ordinal());
        buf.writeUtf(this.name, 32);
        buf.writeUtf(this.imageId, 64);
        buf.writeFloat(this.offsetX); buf.writeFloat(this.offsetY); buf.writeFloat(this.offsetZ);
        buf.writeFloat(this.scale); buf.writeFloat(this.yaw); buf.writeFloat(this.pitch); buf.writeFloat(this.roll);
    }

    public static FlagSnapshot read(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean activated = buf.readBoolean();
        boolean hasEntity = buf.readBoolean();
        double entityY = buf.readDouble();
        double targetY = buf.readDouble();
        boolean moving = buf.readBoolean();
        double defaultY = buf.readDouble();
        boolean allowed = buf.readBoolean();
        RequestResult reason = RequestResult.fromId(buf.readVarInt());
        String name = buf.readUtf(32);
        String image = buf.readUtf(64);
        return new FlagSnapshot(pos, activated, hasEntity, entityY, targetY, moving, defaultY, allowed, reason,
                name, image, buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }
}
