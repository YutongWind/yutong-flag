package com.yutong.flag.network;

import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.RequestRateLimiter;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.logic.ServerImageLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server-thread transfer assembly. Memory is bounded per player and stale transfers expire. */
public final class ImageTransferManager {
    private static final class Upload {
        final UUID transfer; final ControlTarget target; final FlagTransform transform; final int total; final List<byte[]> chunks = new ArrayList<>();
        long lastTick;
        Upload(UUID transfer, ControlTarget target, FlagTransform transform, int total, long lastTick) {
            this.transfer = transfer; this.target = target; this.transform = transform; this.total = total; this.lastTick = lastTick;
        }
    }
    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();
    private static final RequestRateLimiter IMAGE_READS = new RequestRateLimiter(System::nanoTime);
    private static final int MAX_CHUNKS = (64 * 1024 * 1024) / ServerImageLibrary.CHUNK_BYTES;

    private ImageTransferManager() { }

    public static void accept(ServerPlayer player, ImageUploadPacket packet) {
        MinecraftServer server = player.server;
        long now = server.getTickCount();
        if (!player.hasPermissions(FlagConfig.requiredPermissionLevel())) { return; }
        if (packet.transferId() == null || packet.target() == null || packet.transform() == null) { return; }
        FlagTransform style = packet.transform();
        if (FlagTransform.validate(style.offsetX(), style.offsetY(), style.offsetZ(), style.scale(), style.yaw(),
                style.pitch(), style.roll(), style.waveAmplitude()) != RequestResult.OK) {
            Upload current = UPLOADS.get(player.getUUID());
            if (current != null && current.transfer.equals(packet.transferId())) {
                UPLOADS.remove(player.getUUID());
                respond(player, current.target, RequestResult.INVALID_PARAMS, current.transfer);
            } else if (packet.index() == 0) {
                respond(player, packet.target(), RequestResult.INVALID_PARAMS, packet.transferId());
            }
            return;
        }
        Upload upload = UPLOADS.get(player.getUUID());
        if (upload == null || !upload.transfer.equals(packet.transferId())) {
            if (packet.index() != 0) { return; }
            upload = new Upload(packet.transferId(), packet.target(), style, packet.totalChunks(), now);
            UPLOADS.put(player.getUUID(), upload);
        }
        if (!upload.target.equals(packet.target()) || !upload.transform.equals(style)) {
            UPLOADS.remove(player.getUUID());
            respond(player, upload.target, RequestResult.IMAGE_INVALID, upload.transfer);
            return;
        }
        int maxChunks = Math.max(1, FlagConfig.maxUploadBytes() / ServerImageLibrary.CHUNK_BYTES);
        if (upload.total < 1 || upload.total > Math.min(maxChunks + 1, MAX_CHUNKS) || packet.index() != upload.chunks.size()) {
            UPLOADS.remove(player.getUUID());
            if (packet.index() == 0) { respond(player, packet.target(), RequestResult.IMAGE_TOO_LARGE, packet.transferId()); }
            return;
        }
        byte[] data = packet.data();
        if (data == null || data.length == 0 || data.length > ServerImageLibrary.CHUNK_BYTES
                || (packet.index() < upload.total - 1 && data.length != ServerImageLibrary.CHUNK_BYTES)) {
            UPLOADS.remove(player.getUUID());
            respond(player, packet.target(), RequestResult.IMAGE_INVALID, upload.transfer);
            return;
        }
        upload.chunks.add(data);
        upload.lastTick = now;
        if (upload.chunks.size() < upload.total) { return; }
        UPLOADS.remove(player.getUUID());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] chunk : upload.chunks) { out.writeBytes(chunk); }
        RequestResult[] reason = {RequestResult.IMAGE_INVALID};
        String id = ServerImageLibrary.store(out.toByteArray(), reason);
        RequestResult result = id == null ? reason[0] : FlagService.assignUploadedImage(player, upload.target, id, upload.transform);
        respond(player, upload.target, result, upload.transfer);
        if (result == RequestResult.OK) { broadcastGallery(server); }
    }

    private static void respond(ServerPlayer player, ControlTarget target, RequestResult result, UUID uploadId) {
        ModNetwork.sendResult(player, target, result, uploadId);
    }

    public static void broadcastGallery(MinecraftServer server) {
        GallerySyncPacket packet = new GallerySyncPacket(FlagService.galleryIds());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) { ModNetwork.sendGallery(player, packet); }
    }

    public static void tick(MinecraftServer server) {
        if (UPLOADS.isEmpty()) { return; }
        long now = server.getTickCount();
        Iterator<Map.Entry<UUID, Upload>> iterator = UPLOADS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Upload> entry = iterator.next();
            if (now - entry.getValue().lastTick > 2400L) {
                iterator.remove();
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player != null) { respond(player, entry.getValue().target, RequestResult.IMAGE_INVALID, entry.getValue().transfer); }
            }
        }
    }

    /** Download responses can be much larger than control replies, so they get their own per-player budget. */
    public static boolean allowImageRead(ServerPlayer player) {
        return IMAGE_READS.tryAcquire(player.getUUID(), FlagConfig.maxRequestsPerSecond());
    }

    public static void onLogout(UUID player) { UPLOADS.remove(player); IMAGE_READS.clear(player); }
    public static void clear() { UPLOADS.clear(); IMAGE_READS.clearAll(); }
}
