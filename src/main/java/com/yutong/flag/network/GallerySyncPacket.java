package com.yutong.flag.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

public record GallerySyncPacket(List<String> ids) {
    public GallerySyncPacket {
        ids = List.copyOf(ids);
    }
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(ids.size());
        for (String id : ids) { buf.writeUtf(id, 64); }
    }
    public static GallerySyncPacket decode(FriendlyByteBuf buf) {
        int size = Math.min(buf.readVarInt(), 4096);
        List<String> ids = new ArrayList<>(size);
        for (int i = 0; i < size; i++) { ids.add(buf.readUtf(64)); }
        return new GallerySyncPacket(ids);
    }
}
