package com.yutong.flag.network;

import com.yutong.flag.YutongFlag;
import com.yutong.flag.client.ClientPacketHandler;
import com.yutong.flag.logic.FlagAction;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.RequestResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Single simple-channel registration and send entry points. */
public final class ModNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(YutongFlag.MODID, "main"), () -> PROTOCOL,
            PROTOCOL::equals, PROTOCOL::equals);
    private static int nextId;

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(nextId++, OpenControlGuiPacket.class,
                OpenControlGuiPacket::encode, OpenControlGuiPacket::decode,
                ModNetwork::handleOpen, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, FlagActionRequestPacket.class,
                FlagActionRequestPacket::encode, FlagActionRequestPacket::decode,
                ModNetwork::handleAction, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, FlagStateSyncPacket.class,
                FlagStateSyncPacket::encode, FlagStateSyncPacket::decode,
                ModNetwork::handleSync, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendOpenGui(ServerPlayer player, OpenControlGuiPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToServer(FlagActionRequestPacket packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendSync(ServerPlayer player, FlagStateSyncPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    private static void handleOpen(OpenControlGuiPacket packet, java.util.function.Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientPacketHandler.handleOpenGui(packet)));
        context.setPacketHandled(true);
    }

    private static void handleSync(FlagStateSyncPacket packet, java.util.function.Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientPacketHandler.handleStateSync(packet)));
        context.setPacketHandled(true);
    }

    private static void handleAction(FlagActionRequestPacket packet, java.util.function.Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            FlagAction action = FlagAction.fromId(packet.actionId());
            RequestResult result = FlagService.execute(player, packet.pos(), action,
                    packet.distance(), packet.duration());
            FlagSnapshot snapshot = FlagService.snapshot(player, packet.pos());
            sendSync(player, new FlagStateSyncPacket(packet.pos(), snapshot, result));
        });
        context.setPacketHandled(true);
    }
}
