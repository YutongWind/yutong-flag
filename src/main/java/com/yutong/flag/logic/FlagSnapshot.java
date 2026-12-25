package com.yutong.flag.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Immutable server-to-client view of one flagpole. The client only displays
 * these fields and never derives simulation state from them.
 */
public record FlagSnapshot(
        BlockPos pos,
        boolean activated,
        boolean hasEntity,
        double entityY,
        double targetY,
        boolean isMoving,
        double defaultY,
        boolean allowed,
        RequestResult reason) {

    public FlagSnapshot {
        pos = pos.immutable();
        reason = reason == null ? RequestResult.INVALID_PARAMS : reason;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(activated);
        buf.writeBoolean(hasEntity);
        buf.writeDouble(entityY);
        buf.writeDouble(targetY);
        buf.writeBoolean(isMoving);
        buf.writeDouble(defaultY);
        buf.writeBoolean(allowed);
        buf.writeVarInt(reason.ordinal());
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
        return new FlagSnapshot(pos, activated, hasEntity, entityY, targetY, moving, defaultY, allowed, reason);
    }
}
