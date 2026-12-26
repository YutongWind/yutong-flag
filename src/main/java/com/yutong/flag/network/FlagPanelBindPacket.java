package com.yutong.flag.network;

import net.minecraft.network.FriendlyByteBuf;

/** Binds only the held panel stack to an existing flag name; empty name explicitly unbinds. */
public record FlagPanelBindPacket(int hand, String name) {
    public FlagPanelBindPacket {
        name = name == null ? "" : name.trim();
        if (name.length() > 32) { name = name.substring(0, 32); }
    }
    public void encode(FriendlyByteBuf buf) { buf.writeByte(this.hand); buf.writeUtf(this.name, 32); }
    public static FlagPanelBindPacket decode(FriendlyByteBuf buf) { return new FlagPanelBindPacket(buf.readUnsignedByte(), buf.readUtf(32)); }
}
