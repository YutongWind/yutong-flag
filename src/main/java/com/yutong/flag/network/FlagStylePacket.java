package com.yutong.flag.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Full, non-optimistic appearance submission from the local GUI. */
public record FlagStylePacket(BlockPos pos, String imageId, float ox, float oy, float oz,
                              float scale, float yaw, float pitch, float roll,
                              float waveAmplitude,
                              com.yutong.flag.logic.FlagSymmetry symmetry) {
    public FlagStylePacket {
        pos = pos.immutable(); imageId = imageId == null ? "" : imageId;
        symmetry = symmetry == null ? com.yutong.flag.logic.FlagSymmetry.NONE : symmetry;
    }
    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos); buf.writeUtf(imageId, 64);
        buf.writeFloat(ox); buf.writeFloat(oy); buf.writeFloat(oz); buf.writeFloat(scale);
        buf.writeFloat(yaw); buf.writeFloat(pitch); buf.writeFloat(roll);
        buf.writeFloat(waveAmplitude);
        buf.writeVarInt(symmetry.id());
    }
    public static FlagStylePacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos(); String image = buf.readUtf(64);
        float ox = buf.readFloat(), oy = buf.readFloat(), oz = buf.readFloat(), scale = buf.readFloat();
        float yaw = buf.readFloat(), pitch = buf.readFloat(), roll = buf.readFloat();
        float waveAmplitude = buf.readFloat();
        var symmetry = com.yutong.flag.logic.FlagSymmetry.fromId(buf.readVarInt());
        return new FlagStylePacket(pos, image, ox, oy, oz, scale, yaw, pitch, roll, waveAmplitude, symmetry);
    }
}
