package com.yutong.flag.network;

import com.yutong.flag.logic.FlagAction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Client-to-server request. The client sends raw parameters; only the server
 * validates permission, distance, activation, entity presence and ranges.
 */
public record FlagActionRequestPacket(BlockPos pos, int actionId, double distance, double duration) {
    public FlagActionRequestPacket {
        pos = pos.immutable();
    }

    public static FlagActionRequestPacket forAction(BlockPos pos, FlagAction action,
                                                    double distance, double duration) {
        return new FlagActionRequestPacket(pos, action.id(), distance, duration);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.pos);
        buf.writeVarInt(this.actionId);
        buf.writeDouble(this.distance);
        buf.writeDouble(this.duration);
    }

    public static FlagActionRequestPacket decode(FriendlyByteBuf buf) {
        return new FlagActionRequestPacket(buf.readBlockPos(), buf.readVarInt(),
                buf.readDouble(), buf.readDouble());
    }
}
