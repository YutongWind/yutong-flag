package com.yutong.flag.network;

import com.yutong.flag.logic.RequestResult;
import net.minecraft.network.FriendlyByteBuf;

/** Non-destructive feedback for a rejected panel name lookup; successful binds reopen with the new snapshot. */
public record FlagPanelBindResultPacket(int hand, RequestResult result) {
    public void encode(FriendlyByteBuf buf) { buf.writeByte(this.hand); buf.writeVarInt(this.result.ordinal()); }
    public static FlagPanelBindResultPacket decode(FriendlyByteBuf buf) { return new FlagPanelBindResultPacket(buf.readUnsignedByte(), RequestResult.fromId(buf.readVarInt())); }
}
