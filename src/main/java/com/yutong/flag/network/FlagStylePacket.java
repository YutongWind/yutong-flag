package com.yutong.flag.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Full, non-optimistic appearance submission from the local GUI. */
public record FlagStylePacket(BlockPos pos, String imageId, float ox, float oy, float oz,
                              float scale, float yaw, float pitch, float roll) {
    public FlagStylePacket { pos = pos.immutable(); imageId = imageId == null ? "" : imageId; }
    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos); buf.writeUtf(imageId, 64);
        buf.writeFloat(ox); buf.writeFloat(oy); buf.writeFloat(oz); buf.writeFloat(scale);
        buf.writeFloat(yaw); buf.writeFloat(pitch); buf.writeFloat(roll);
    }
    public static FlagStylePacket decode(FriendlyByteBuf buf) {
        return new FlagStylePacket(buf.readBlockPos(), buf.readUtf(64), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }
}
