package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagSymmetry;
import net.minecraft.network.FriendlyByteBuf;

/** Full appearance submission, addressed to either the core GUI or the bound handheld panel. */
public record FlagStylePacket(ControlTarget target, String imageId, float ox, float oy, float oz,
                              float scale, float yaw, float pitch, float roll, float waveAmplitude, FlagSymmetry symmetry,
                              boolean appliesImage) {
    public FlagStylePacket {
        imageId = imageId == null ? "" : imageId;
        symmetry = symmetry == null ? FlagSymmetry.NONE : symmetry;
    }
    public void encode(FriendlyByteBuf buf) {
        this.target.write(buf);
        buf.writeUtf(this.imageId, 64);
        buf.writeFloat(this.ox); buf.writeFloat(this.oy); buf.writeFloat(this.oz); buf.writeFloat(this.scale);
        buf.writeFloat(this.yaw); buf.writeFloat(this.pitch); buf.writeFloat(this.roll);
        buf.writeFloat(this.waveAmplitude);
        buf.writeVarInt(this.symmetry.id());
        buf.writeBoolean(this.appliesImage);
    }
    public static FlagStylePacket decode(FriendlyByteBuf buf) {
        ControlTarget target = ControlTarget.read(buf);
        String image = buf.readUtf(64);
        float ox = buf.readFloat(), oy = buf.readFloat(), oz = buf.readFloat(), scale = buf.readFloat();
        float yaw = buf.readFloat(), pitch = buf.readFloat(), roll = buf.readFloat(), amplitude = buf.readFloat();
        FlagSymmetry symmetry = FlagSymmetry.fromId(buf.readVarInt());
        boolean appliesImage = buf.readBoolean();
        return new FlagStylePacket(target, image, ox, oy, oz, scale, yaw, pitch, roll, amplitude, symmetry, appliesImage);
    }
}
