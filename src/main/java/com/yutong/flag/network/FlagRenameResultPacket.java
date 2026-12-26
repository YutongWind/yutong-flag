package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.RequestResult;
import net.minecraft.network.FriendlyByteBuf;

/** The result and authoritative current name for one console rename request. */
public record FlagRenameResultPacket(ControlTarget target, RequestResult result, String currentName) {
    public void encode(FriendlyByteBuf buf) {
        this.target.write(buf);
        buf.writeVarInt(this.result.ordinal());
        buf.writeUtf(this.currentName == null ? "" : this.currentName, 64);
    }

    public static FlagRenameResultPacket decode(FriendlyByteBuf buf) {
        return new FlagRenameResultPacket(ControlTarget.read(buf), RequestResult.fromId(buf.readVarInt()), buf.readUtf(64));
    }
}
