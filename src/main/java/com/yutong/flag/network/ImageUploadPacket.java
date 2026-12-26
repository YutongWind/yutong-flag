package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

public record ImageUploadPacket(UUID transferId, ControlTarget target, int totalChunks, int index, byte[] data) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.transferId);
        this.target.write(buf);
        buf.writeVarInt(this.totalChunks);
        buf.writeVarInt(this.index);
        buf.writeByteArray(this.data);
    }
    public static ImageUploadPacket decode(FriendlyByteBuf buf) {
        return new ImageUploadPacket(buf.readUUID(), ControlTarget.read(buf), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(32767));
    }
}
