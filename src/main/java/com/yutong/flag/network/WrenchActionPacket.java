package com.yutong.flag.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Operator wrench console command. The action string is parsed and authorized server-side. */
public record WrenchActionPacket(String action) {
    public WrenchActionPacket { action = action == null ? "" : action; }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(action, 160); }
    public static WrenchActionPacket decode(FriendlyByteBuf buf) { return new WrenchActionPacket(buf.readUtf(160)); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.server(ctx, player -> com.yutong.flag.debug.DebugService.handleClientAction(player, action));
    }
}
