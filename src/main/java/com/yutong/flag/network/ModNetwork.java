package com.yutong.flag.network;

import com.yutong.flag.YutongFlag;
import com.yutong.flag.client.ClientPacketHandler;
import com.yutong.flag.logic.FlagAction;
import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.logic.ServerImageLibrary;
import com.yutong.flag.logic.ServerPerformanceProbe;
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
import java.util.function.Supplier;

/** Single simple-channel registration and all C2S/S2C endpoints. */
public final class ModNetwork {
    // r27: server-authoritative render budget. Protocol 12 requires both sides to use r27.
    private static final String PROTOCOL = "12";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(YutongFlag.MODID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static int nextId;

    private ModNetwork() { }

    public static void register() {
        CHANNEL.registerMessage(nextId++, OpenControlGuiPacket.class, OpenControlGuiPacket::encode, OpenControlGuiPacket::decode, ModNetwork::handleOpen, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, FlagActionRequestPacket.class, FlagActionRequestPacket::encode, FlagActionRequestPacket::decode, ModNetwork::handleAction, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, FlagStateSyncPacket.class, FlagStateSyncPacket::encode, FlagStateSyncPacket::decode, ModNetwork::handleSync, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, FlagStylePacket.class, FlagStylePacket::encode, FlagStylePacket::decode, ModNetwork::handleStyle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, GallerySyncPacket.class, GallerySyncPacket::encode, GallerySyncPacket::decode, ModNetwork::handleGallery, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, ImageUploadPacket.class, ImageUploadPacket::encode, ImageUploadPacket::decode, ModNetwork::handleUpload, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, ImageRequestPacket.class, ImageRequestPacket::encode, ImageRequestPacket::decode, ModNetwork::handleImageRequest, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, ImageChunkPacket.class, ImageChunkPacket::encode, ImageChunkPacket::decode, ModNetwork::handleImageChunk, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, FlagRedstonePacket.class, FlagRedstonePacket::encode, FlagRedstonePacket::decode, ModNetwork::handleRedstone, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, FlagPanelBindPacket.class, FlagPanelBindPacket::encode, FlagPanelBindPacket::decode, ModNetwork::handlePanelBind, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, FlagPanelBindResultPacket.class, FlagPanelBindResultPacket::encode, FlagPanelBindResultPacket::decode, ModNetwork::handlePanelBindResult, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, FlagRenamePacket.class, FlagRenamePacket::encode, FlagRenamePacket::decode, ModNetwork::handleRename, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, FlagRenameResultPacket.class, FlagRenameResultPacket::encode, FlagRenameResultPacket::decode, ModNetwork::handleRenameResult, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, FlagViewSyncPacket.class, FlagViewSyncPacket::encode, FlagViewSyncPacket::decode, ModNetwork::handleFlagView, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, RenderSettingsPacket.class, RenderSettingsPacket::encode, RenderSettingsPacket::decode, ModNetwork::handleRenderSettings, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendOpenGui(ServerPlayer player, OpenControlGuiPacket packet) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet); }
    public static void sendToServer(FlagActionRequestPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendStyleToServer(FlagStylePacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendUploadToServer(ImageUploadPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendRedstoneToServer(FlagRedstonePacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendPanelBindToServer(FlagPanelBindPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendRenameToServer(FlagRenamePacket packet) { CHANNEL.sendToServer(packet); }
    public static void requestImage(ImageRequestPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendSync(ServerPlayer player, FlagStateSyncPacket packet) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet); }
    public static void sendGallery(ServerPlayer player, GallerySyncPacket packet) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet); }
    public static void sendFlagView(ServerPlayer player, FlagViewSyncPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        ServerPerformanceProbe.recordViewPacket(packet.present());
    }
    public static void sendRenderSettings(ServerPlayer player, int maxRenderDistance) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RenderSettingsPacket(maxRenderDistance)); }

    private static void client(NetworkEvent.Context context, Runnable runnable) {
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> runnable));
        context.setPacketHandled(true);
    }
    private static void server(Supplier<NetworkEvent.Context> supplier, java.util.function.Consumer<ServerPlayer> action) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> { ServerPlayer player = context.getSender(); if (player != null) { action.accept(player); } });
        context.setPacketHandled(true);
    }
    public static void sendResult(ServerPlayer player, ControlTarget target, RequestResult result, java.util.UUID uploadId) {
        FlagSnapshot snapshot = FlagService.snapshot(player, target);
        sendSync(player, new FlagStateSyncPacket(target, snapshot, result, uploadId));
    }

    private static void handleOpen(OpenControlGuiPacket packet, Supplier<NetworkEvent.Context> ctx) {
        client(ctx.get(), () -> ClientPacketHandler.handleOpenGui(packet));
    }
    private static void handleSync(FlagStateSyncPacket packet, Supplier<NetworkEvent.Context> ctx) {
        client(ctx.get(), () -> ClientPacketHandler.handleStateSync(packet));
    }
    private static void handleGallery(GallerySyncPacket packet, Supplier<NetworkEvent.Context> ctx) {
        client(ctx.get(), () -> ClientPacketHandler.handleGallery(packet));
    }
    private static void handleImageChunk(ImageChunkPacket packet, Supplier<NetworkEvent.Context> ctx) {
        client(ctx.get(), () -> ClientPacketHandler.handleImageChunk(packet));
    }
    private static void handlePanelBindResult(FlagPanelBindResultPacket packet, Supplier<NetworkEvent.Context> ctx) {
        client(ctx.get(), () -> ClientPacketHandler.handlePanelBindResult(packet));
    }
    private static void handleRenameResult(FlagRenameResultPacket packet, Supplier<NetworkEvent.Context> ctx) {
        client(ctx.get(), () -> ClientPacketHandler.handleRenameResult(packet));
    }
    private static void handleFlagView(FlagViewSyncPacket packet, Supplier<NetworkEvent.Context> ctx) {
        client(ctx.get(), () -> ClientPacketHandler.handleFlagView(packet));
    }
    private static void handleRenderSettings(RenderSettingsPacket packet, Supplier<NetworkEvent.Context> ctx) {
        client(ctx.get(), () -> ClientPacketHandler.handleRenderSettings(packet));
    }
    private static void handleRename(FlagRenamePacket packet, Supplier<NetworkEvent.Context> ctx) {
        server(ctx, player -> {
            RequestResult result = FlagService.renameByTarget(player, packet.target(), packet.newName());
            FlagSnapshot snapshot = FlagService.snapshot(player, packet.target());
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FlagRenameResultPacket(packet.target(), result, snapshot.name()));
            sendResult(player, packet.target(), result, null);
        });
    }
    private static void handleAction(FlagActionRequestPacket packet, Supplier<NetworkEvent.Context> ctx) {
        server(ctx, player -> {
            FlagAction action = FlagAction.fromId(packet.actionId());
            RequestResult result = FlagService.execute(player, packet.target(), action, packet.distance(), packet.duration());
            sendResult(player, packet.target(), result, null);
        });
    }
    private static void handleStyle(FlagStylePacket packet, Supplier<NetworkEvent.Context> ctx) {
        server(ctx, player -> {
            RequestResult result = FlagService.applyStyle(player, packet.target(), packet.imageId(), packet.ox(), packet.oy(),
                    packet.oz(), packet.scale(), packet.yaw(), packet.pitch(), packet.roll(), packet.waveAmplitude(), packet.symmetry());
            sendResult(player, packet.target(), result, null);
        });
    }
    private static void handleRedstone(FlagRedstonePacket packet, Supplier<NetworkEvent.Context> ctx) {
        server(ctx, player -> {
            RequestResult result = FlagService.setRedstoneRule(player, packet.target(), packet.rule());
            sendResult(player, packet.target(), result, null);
        });
    }
    private static void handlePanelBind(FlagPanelBindPacket packet, Supplier<NetworkEvent.Context> ctx) {
        server(ctx, player -> {
            RequestResult result = FlagService.bindPanelByName(player, packet.hand(), packet.name());
            if (result == RequestResult.OK) {
                com.yutong.flag.item.FlagControlPanelItem.openPanel(player,
                        packet.hand() == 1 ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
            } else {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FlagPanelBindResultPacket(packet.hand(), result));
            }
        });
    }
    private static void handleUpload(ImageUploadPacket packet, Supplier<NetworkEvent.Context> ctx) {
        server(ctx, player -> ImageTransferManager.accept(player, packet));
    }
    private static void handleImageRequest(ImageRequestPacket packet, Supplier<NetworkEvent.Context> ctx) {
        server(ctx, player -> {
            if (!player.isAlive() || !ImageTransferManager.allowImageRead(player)) { return; }
            String id = packet.imageId();
            if (!ServerImageLibrary.ID.matcher(id).matches() || !ServerImageLibrary.exists(id)) { return; }
            try {
                byte[] data = ServerImageLibrary.readStored(id);
                int total = Math.max(1, (data.length + ServerImageLibrary.CHUNK_BYTES - 1) / ServerImageLibrary.CHUNK_BYTES);
                for (int i = 0; i < total; i++) {
                    int from = i * ServerImageLibrary.CHUNK_BYTES;
                    int to = Math.min(data.length, from + ServerImageLibrary.CHUNK_BYTES);
                    byte[] part = java.util.Arrays.copyOfRange(data, from, to);
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ImageChunkPacket(id, i, total, part));
                }
                ServerPerformanceProbe.recordImageRequest(total, data.length);
            } catch (java.io.IOException ex) { FlagService.debug("image {} could not be read", id); }
        });
    }
}
