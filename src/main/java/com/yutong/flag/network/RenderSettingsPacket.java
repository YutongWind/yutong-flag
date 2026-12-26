package com.yutong.flag.network;

import net.minecraft.network.FriendlyByteBuf;

/** Server-owned render budget sent on login and after a Forge config reload. */
public record RenderSettingsPacket(int maxRenderDistance) {
    public void encode(FriendlyByteBuf buffer) { buffer.writeVarInt(this.maxRenderDistance); }

    public static RenderSettingsPacket decode(FriendlyByteBuf buffer) {
        return new RenderSettingsPacket(buffer.readVarInt());
    }
}
