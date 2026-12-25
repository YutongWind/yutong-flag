package com.yutong.flag.network;

import net.minecraft.network.FriendlyByteBuf;

public record ImageRequestPacket(String imageId) {
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(imageId, 64); }
    public static ImageRequestPacket decode(FriendlyByteBuf buf) { return new ImageRequestPacket(buf.readUtf(64)); }
}
