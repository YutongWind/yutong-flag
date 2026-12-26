package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagSymmetry;
import com.yutong.flag.logic.FlagTransform;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

public record ImageUploadPacket(UUID transferId, ControlTarget target, FlagTransform transform,
                                int totalChunks, int index, byte[] data) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.transferId);
        this.target.write(buf);
        // r15: the staged pose travels with every chunk and is applied with the image atomically.
        buf.writeFloat(this.transform.offsetX());
        buf.writeFloat(this.transform.offsetY());
        buf.writeFloat(this.transform.offsetZ());
        buf.writeFloat(this.transform.scale());
        buf.writeFloat(this.transform.yaw());
        buf.writeFloat(this.transform.pitch());
        buf.writeFloat(this.transform.roll());
        buf.writeFloat(this.transform.waveAmplitude());
        buf.writeVarInt(this.transform.symmetry().id());
        buf.writeVarInt(this.totalChunks);
        buf.writeVarInt(this.index);
        buf.writeByteArray(this.data);
    }
    public static ImageUploadPacket decode(FriendlyByteBuf buf) {
        UUID transferId = buf.readUUID();
        ControlTarget target = ControlTarget.read(buf);
        FlagTransform transform = new FlagTransform(buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                FlagSymmetry.fromId(buf.readVarInt()));
        return new ImageUploadPacket(transferId, target, transform, buf.readVarInt(), buf.readVarInt(), buf.readByteArray(32767));
    }
}
