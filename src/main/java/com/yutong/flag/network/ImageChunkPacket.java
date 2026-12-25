package com.yutong.flag.network;

import net.minecraft.network.FriendlyByteBuf;

public record ImageChunkPacket(String imageId, int index, int total, byte[] data) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(imageId, 64); buf.writeVarInt(index); buf.writeVarInt(total); buf.writeByteArray(data);
    }
    public static ImageChunkPacket decode(FriendlyByteBuf buf) {
        return new ImageChunkPacket(buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(32767));
    }
}
