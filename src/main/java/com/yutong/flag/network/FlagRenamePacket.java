package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import net.minecraft.network.FriendlyByteBuf;

/** Rename from the unified console. Authority is checked against the core or the held panel UUID. */
public record FlagRenamePacket(ControlTarget target, String newName) {
    public void encode(FriendlyByteBuf buf) {
        this.target.write(buf);
        buf.writeUtf(this.newName == null ? "" : this.newName, 64);
    }

    public static FlagRenamePacket decode(FriendlyByteBuf buf) {
        return new FlagRenamePacket(ControlTarget.read(buf), buf.readUtf(64));
    }
}
