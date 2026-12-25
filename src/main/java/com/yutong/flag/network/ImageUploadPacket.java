package com.yutong.flag.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

public record ImageUploadPacket(UUID transferId, BlockPos pos, int totalChunks, int index, byte[] data) {
    public ImageUploadPacket { pos = pos.immutable(); }
    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(transferId); buf.writeBlockPos(pos); buf.writeVarInt(totalChunks); buf.writeVarInt(index);
        buf.writeByteArray(data);
    }
    public static ImageUploadPacket decode(FriendlyByteBuf buf) {
        return new ImageUploadPacket(buf.readUUID(), buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(32767));
    }
}
