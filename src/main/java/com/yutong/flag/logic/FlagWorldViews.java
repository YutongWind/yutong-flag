package com.yutong.flag.logic;

import com.yutong.flag.block.SpecialFlagBlockEntity;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.network.FlagViewSyncPacket;
import com.yutong.flag.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Replicates the small public description needed to draw an active flag even
 * when its vanilla entity is outside every viewer's tracking distance.
 */
public final class FlagWorldViews {
    private FlagWorldViews() { }

    /** Build a fresh snapshot from the saved appearance and the live server-side motion plan. */
    public static FlagViewState capture(FlagDirectorySavedData.Entry entry, FlagRecord record, FlagEntity entity) {
        double targetY;
        double anchorY;
        boolean moving;
        int remainingTicks;
        if (entity == null) {
            targetY = anchorY = entry.pole().getY() + 2.0D;
            moving = false;
            remainingTicks = 0;
        } else {
            moving = entity.isMoving() && entity.getMoveTicksRemaining() > 0;
            anchorY = entity.getY();
            targetY = moving ? entity.getTargetY() : anchorY;
            remainingTicks = moving ? entity.getMoveTicksRemaining() : 0;
        }
        return new FlagViewState(record.id(), entry.dimension().location().toString(), entry.pole().getX(),
                entry.pole().getY(), entry.pole().getZ(), record.imageId(), record.transform(),
                record.facing().getSerializedName(), anchorY, targetY, moving, remainingTicks);
    }

    /**
     * Refresh the durable render description from the live core and broadcast
     * only when it actually changed. Missing/invalid records never publish.
     */
    public static void refreshAndBroadcast(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (server == null) { return; }
        FlagDirectorySavedData directory = FlagDirectorySavedData.get(server);
        FlagDirectorySavedData.Entry entry = directory.findAt(level.dimension(), pos);
        if (entry == null || !(level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity pole)
                || !FlagService.isCoreStillValid(level, pos, pole)) { return; }
        FlagRecord record = pole.getRecord();
        if (record == null || !entry.id().equals(record.id())) { return; }
        FlagViewState view = capture(entry, record, FlagService.findBoundFlag(level, pos));
        if (directory.updateView(entry.id(), view)) { broadcast(server, FlagViewSyncPacket.upsert(view)); }
    }

    /** A destroyed or replaced identity must disappear remotely even when its entity was unloaded. */
    public static void removed(MinecraftServer server, UUID id, ResourceKey<Level> dimension) {
        if (server == null || id == null || dimension == null) { return; }
        broadcast(server, FlagViewSyncPacket.remove(id, dimension.location().toString()));
    }

    public static void removed(MinecraftServer server, FlagDirectorySavedData.Entry entry) {
        if (entry != null) { removed(server, entry.id(), entry.dimension()); }
    }

    /** Send the durable catalogue on login; loaded cores are reconciled first to repair an interrupted move. */
    public static void syncAll(ServerPlayer player) {
        if (player == null) { return; }
        MinecraftServer server = player.server;
        FlagDirectorySavedData directory = FlagDirectorySavedData.get(server);
        for (FlagDirectorySavedData.Entry entry : directory.entries()) {
            ServerLevel level = server.getLevel(entry.dimension());
            if (level != null && level.hasChunkAt(entry.pole())) { refreshAndBroadcast(level, entry.pole()); }
        }
        for (FlagDirectorySavedData.Entry entry : directory.entries()) {
            FlagViewState view = entry.view();
            if (view != null && FlagViewState.isValid(view)) {
                ModNetwork.sendFlagView(player, FlagViewSyncPacket.upsert(view));
            }
        }
    }

    private static void broadcast(MinecraftServer server, FlagViewSyncPacket packet) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isAlive() && !player.isRemoved()) { ModNetwork.sendFlagView(player, packet); }
        }
    }
}
