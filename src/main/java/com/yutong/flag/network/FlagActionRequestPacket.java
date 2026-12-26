package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import net.minecraft.network.FriendlyByteBuf;

/** Client-to-server request; all authority is revalidated on the server. */
public record FlagActionRequestPacket(ControlTarget target, int actionId, double distance, double duration) {
    public void encode(FriendlyByteBuf buf) {
        this.target.write(buf);
        buf.writeVarInt(this.actionId);
        buf.writeDouble(this.distance);
        buf.writeDouble(this.duration);
    }

    public static FlagActionRequestPacket decode(FriendlyByteBuf buf) {
        return new FlagActionRequestPacket(ControlTarget.read(buf), buf.readVarInt(), buf.readDouble(), buf.readDouble());
    }
}
