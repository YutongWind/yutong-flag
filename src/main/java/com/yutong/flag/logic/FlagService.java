package com.yutong.flag.logic;

import com.yutong.flag.block.SpecialFlagBlock;
import com.yutong.flag.block.SpecialFlagBlockEntity;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.entity.FlagEntityFactory;
import com.yutong.flag.item.FlagControlPanelItem;
import com.yutong.flag.network.GallerySyncPacket;
import com.yutong.flag.network.FlagStateSyncPacket;
import com.yutong.flag.network.ModNetwork;
import com.yutong.flag.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Single authoritative executor. Each core's block entity owns its record; the directory only routes names and UUIDs. */
public final class FlagService {
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong_flag");
    private static final RequestRateLimiter RATE_LIMITER = new RequestRateLimiter(System::nanoTime);

    private FlagService() { }

    private static boolean validPlayer(ServerPlayer player) { return player != null && player.isAlive() && !player.isRemoved(); }
    private static boolean permitted(ServerPlayer player) { return player != null && player.hasPermissions(FlagConfig.requiredPermissionLevel()); }
    private static FlagDirectorySavedData directory(MinecraftServer server) { return FlagDirectorySavedData.get(server); }

    private static boolean rate(ServerPlayer player, String what) {
        if (!RATE_LIMITER.tryAcquire(player.getUUID(), FlagConfig.maxRequestsPerSecond())) {
            debug(what + " rejected: rate limited");
            return false;
        }
        return true;
    }

    public static boolean withinInteractionRange(ServerPlayer player, BlockPos pos) {
        double limit = FlagConfig.maxInteractDistance();
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= limit * limit;
    }

    /** Only the core itself and its own saved identity matter; neighbouring decorations are never consulted. */
    public static boolean isCoreStillValid(ServerLevel level, BlockPos pos, SpecialFlagBlockEntity pole) {
        FlagRecord record = pole.getRecord();
        return pole.isActivated() && record != null && record.dimension().equals(level.dimension())
                && record.pole().equals(pos) && pole.getBlockPos().equals(pos)
                && level.getBlockState(pos).is(ModBlocks.FLAG_POLE_SPECIAL.get());
    }

    /**
     * Idempotently start or restore the system owned by one placed core. No star, structure,
     * decoration or activation step is involved. A fresh core gets one identity and one visual.
     */
    public static RequestResult ensureCore(ServerLevel level, BlockPos pos, SpecialFlagBlockEntity pole) {
        if (!pole.getBlockPos().equals(pos) || !level.getBlockState(pos).is(ModBlocks.FLAG_POLE_SPECIAL.get())) {
            return RequestResult.WRONG_BLOCK;
        }
        FlagRecord existing = pole.getRecord();
        if (existing != null) {
            if (!existing.dimension().equals(level.dimension()) || !existing.pole().equals(pos)) {
                invalidateCore(level, pole, "core record has a mismatched dimension or position");
                return RequestResult.INVALID_PARAMS;
            }
            if (!restoreDirectoryEntry(level, pole, existing)) { return RequestResult.INVALID_PARAMS; }
            FlagEntity entity = findBoundFlag(level, pos); // also removes any older duplicate bound entities
            if (entity != null) { entity.applyAppearance(existing); }
            return RequestResult.OK;
        }

        // This is a fresh core. Remove any stale index entry or orphaned visuals at the same position first.
        FlagDirectorySavedData dir = directory(level.getServer());
        FlagDirectorySavedData.Entry stale = dir.findAt(level.dimension(), pos);
        if (stale != null) {
            dir.remove(stale.id());
        }
        discardBoundFlags(level, pos);
        FlagDirectorySavedData.Entry entry = dir.create(level.dimension(), pos);
        FlagRecord record = new FlagRecord(entry.id(), entry.name(), level.dimension(), pos);
        record.setFacing(level.getBlockState(pos).getValue(SpecialFlagBlock.FACING));
        record.setVisible(FlagConfig.defaultFlagVisible());
        pole.setRecord(record);
        pole.setRedstoneRule(FlagRedstoneRule.NONE);
        FlagEntity entity = FlagEntityFactory.create(level, pos);
        entity.applyAppearance(record);
        level.addFreshEntity(entity);
        debug("initialized core {} as {}", pos, record.name());
        notifyViewers(level, pos, null);
        return RequestResult.OK;
    }

    /** Reconnect a saved core record to its single routing identity. Only a corrupt/conflicting identity is rejected. */
    private static boolean restoreDirectoryEntry(ServerLevel level, SpecialFlagBlockEntity pole, FlagRecord record) {
        FlagDirectorySavedData dir = directory(level.getServer());
        FlagDirectorySavedData.Entry entry = dir.findAt(level.dimension(), record.pole());
        if (entry != null && entry.id().equals(record.id())) {
            if (!entry.name().equals(record.name())) {
                record.rename(entry.name());
                pole.setRecord(record);
            }
            return true;
        }
        // The per-core copy is authoritative for appearance. Replace only an index entry for this exact location.
        if (entry != null) {
            dir.remove(entry.id());
        }
        if (!dir.restore(record)) {
            invalidateCore(level, pole, "could not restore a unique identity in directory");
            return false;
        }
        return true;
    }

    /** Resolved control authority for one request. Remote panels are matched by UUID, never by a client-supplied name. */
    private record Access(RequestResult result, ServerLevel level, SpecialFlagBlockEntity pole, FlagRecord record) { }

    private static Access deny(RequestResult result, ServerLevel level, SpecialFlagBlockEntity pole, FlagRecord record) {
        return new Access(result, level, pole, record);
    }

    private static Access authorize(ServerPlayer player, ControlTarget target) {
        if (!validPlayer(player) || target == null) { return deny(RequestResult.INVALID_PLAYER, null, null, null); }
        if (!target.isBound()) { return deny(RequestResult.UNKNOWN_FLAG, null, null, null); }
        ServerLevel level;
        if (target.remote()) {
            if (heldPanelForTarget(player, target) == null) { return deny(RequestResult.NO_PERMISSION, null, null, null); }
            ResourceLocation dimension = ResourceLocation.tryParse(target.dimension().toString());
            level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
        } else {
            if (!target.dimension().equals(player.serverLevel().dimension().location())) { return deny(RequestResult.NO_PERMISSION, null, null, null); }
            level = player.serverLevel();
            if (!withinInteractionRange(player, target.pos())) { return deny(RequestResult.TOO_FAR, level, null, null); }
        }
        if (level == null || !level.hasChunkAt(target.pos())) { return deny(RequestResult.NOT_LOADED, level, null, null); }
        FlagDirectorySavedData.Entry entry = directory(player.server).findAt(level.dimension(), target.pos());
        if (target.remote() && entry != null && !entry.id().equals(FlagControlPanelItem.boundId(heldPanelForTarget(player, target)))) {
            return deny(RequestResult.NO_PERMISSION, level, null, null);
        }
        if (!(level.getBlockEntity(target.pos()) instanceof SpecialFlagBlockEntity pole)) { return deny(RequestResult.WRONG_BLOCK, level, null, null); }
        FlagRecord record = pole.getRecord();
        if (!pole.isActivated()) {
            if (target.remote()) { return deny(RequestResult.NOT_ACTIVATED, level, pole, null); }
            if (record != null) { invalidateCore(level, pole, "unactivated core still held a record"); }
            return deny(RequestResult.NOT_ACTIVATED, level, pole, null);
        }
        if (record == null || entry == null || !entry.id().equals(record.id()) || !isCoreStillValid(level, target.pos(), pole)) {
            // A stale handheld panel is read-only. It must never tear down a different core that now occupies the address.
            if (target.remote()) { return deny(RequestResult.WRONG_BLOCK, level, pole, null); }
            invalidateCore(level, pole, "invalid structure or mismatched record");
            return deny(RequestResult.WRONG_BLOCK, level, pole, null);
        }
        return new Access(RequestResult.OK, level, pole, record);
    }

    /** GUI action entry point. Core uses proximity; a handheld panel uses its UUID binding and works across dimensions. */
    public static RequestResult execute(ServerPlayer player, ControlTarget target, FlagAction action, double distance, double time) {
        if (!validPlayer(player) || target == null || action == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "action " + action)) { return RequestResult.RATE_LIMITED; }
        Access access = authorize(player, target);
        if (access.result() != RequestResult.OK) { return access.result(); }
        if (action == FlagAction.REQUEST_STATE) { return RequestResult.OK; }
        if (action.isVisibility()) {
            access.record().setVisible(action == FlagAction.SHOW);
            access.pole().setRecord(access.record());
            syncEntity(access.level(), access.record());
            notifyViewers(access.level(), target.pos(), player);
            return RequestResult.OK;
        }
        RequestResult result = applyMotion(access.level(), access.record(), action, distance, time);
        if (result == RequestResult.OK) {
            if (action.isMove()) { access.pole().setMotionInputs(distance, time, action == FlagAction.MOVE_UP); }
            notifyViewers(access.level(), target.pos(), player);
        }
        return result;
    }

    /** Command crosshair wrapper; commands retain their OP checks through executeNamed. */
    public static RequestResult execute(ServerPlayer player, BlockPos pos, FlagAction action, double distance, double time) {
        return execute(player, ControlTarget.core(player.serverLevel().dimension(), pos), action, distance, time);
    }

    private static RequestResult applyMotion(ServerLevel level, FlagRecord record, FlagAction action, double distance, double time) {
        FlagEntity entity = findBoundFlag(level, record.pole());
        if (entity == null) { debug("{} missing for {}", record.name(), record.pole()); return RequestResult.NO_ENTITY; }
        if (action == FlagAction.STOP) { entity.stopMove(); return RequestResult.OK; }
        if (action == FlagAction.RESET) { entity.resetMove(); return RequestResult.OK; }
        if (!action.isMove()) { return RequestResult.INVALID_PARAMS; }
        Optional<FlagMotion.MovePlan> plan = FlagMotion.planMove(action == FlagAction.MOVE_UP, entity.getY(), distance, time,
                FlagConfig.maxMoveDistance(), FlagConfig.minMoveTime(), FlagConfig.maxMoveTime());
        if (plan.isEmpty()) { return RequestResult.INVALID_PARAMS; }
        entity.startMove(plan.get());
        return RequestResult.OK;
    }

    /** Redstone executor called only by the ticking core on a real input edge. */
    public static void runRedstoneAction(ServerLevel level, SpecialFlagBlockEntity pole, FlagRedstoneAction action, FlagRedstoneRule.Edge edge) {
        FlagRecord record = pole.getRecord();
        if (record == null || !pole.isActivated()) { return; }
        FlagEntity entity = findBoundFlag(level, record.pole());
        if (entity == null) { return; }
        if (action == FlagRedstoneAction.STOP) { entity.stopMove(); notifyViewers(level, record.pole(), null); return; }
        if (!action.needsPlan()) { return; }
        Optional<FlagMotion.MovePlan> plan = FlagMotion.planMove(action == FlagRedstoneAction.MOVE_UP, entity.getY(), edge.distance(), edge.duration(),
                FlagConfig.maxMoveDistance(), FlagConfig.minMoveTime(), FlagConfig.maxMoveTime());
        if (plan.isPresent()) {
            entity.startMove(plan.get());
            notifyViewers(level, record.pole(), null);
        }
    }

    /** Named control bypasses proximity only; OP permission and chunk loading still apply. */
    public static RequestResult executeNamed(ServerPlayer player, String name, FlagAction action, double distance, double time) {
        if (!validPlayer(player) || action == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "named action " + action)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Access target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        if (action.isVisibility()) {
            target.record().setVisible(action == FlagAction.SHOW);
            target.pole().setRecord(target.record());
            syncEntity(target.level(), target.record());
            notifyViewers(target.level(), target.record().pole(), player);
            return RequestResult.OK;
        }
        RequestResult result = applyMotion(target.level(), target.record(), action, distance, time);
        if (result == RequestResult.OK) {
            if (action.isMove()) { target.pole().setMotionInputs(distance, time, action == FlagAction.MOVE_UP); }
            notifyViewers(target.level(), target.record().pole(), player);
        }
        return result;
    }

    private static Access resolve(MinecraftServer server, String name) {
        FlagDirectorySavedData.Entry entry = directory(server).findByName(name);
        if (entry == null) { return deny(RequestResult.UNKNOWN_FLAG, null, null, null); }
        ServerLevel level = server.getLevel(entry.dimension());
        if (level == null || !level.hasChunkAt(entry.pole())) { return deny(RequestResult.NOT_LOADED, level, null, null); }
        if (!(level.getBlockEntity(entry.pole()) instanceof SpecialFlagBlockEntity pole)) {
            directory(server).remove(entry.id()); discardBoundFlags(level, entry.pole());
            return deny(RequestResult.WRONG_BLOCK, level, null, null);
        }
        FlagRecord record = pole.getRecord();
        if (!pole.isActivated() || record == null || !entry.id().equals(record.id()) || !isCoreStillValid(level, entry.pole(), pole)) {
            invalidateCore(level, pole, "named resolution failed verification");
            return deny(RequestResult.WRONG_BLOCK, level, null, null);
        }
        return new Access(RequestResult.OK, level, pole, record);
    }

    /** Unified full appearance update from a core GUI or an authenticated remote panel. */
    public static RequestResult applyStyle(ServerPlayer player, ControlTarget target, String imageId, float ox, float oy, float oz,
                                           float scale, float yaw, float pitch, float roll, float waveAmplitude, FlagSymmetry symmetry) {
        return applyStyle(player, target, imageId, ox, oy, oz, scale, yaw, pitch, roll, waveAmplitude, symmetry, false);
    }

    /**
     * @param appliesImage true only for an explicit gallery/image application. Pose,
     * mirror and wave edits keep a hidden flag hidden.
     */
    public static RequestResult applyStyle(ServerPlayer player, ControlTarget target, String imageId, float ox, float oy, float oz,
                                           float scale, float yaw, float pitch, float roll, float waveAmplitude, FlagSymmetry symmetry,
                                           boolean appliesImage) {
        if (!validPlayer(player) || target == null || imageId == null || symmetry == null) { return RequestResult.INVALID_PARAMS; }
        if (!rate(player, "style " + target.pos())) { return RequestResult.RATE_LIMITED; }
        Access access = authorize(player, target);
        if (access.result() != RequestResult.OK) { return access.result(); }
        RequestResult validation = FlagTransform.validate(ox, oy, oz, scale, yaw, pitch, roll, waveAmplitude);
        if (validation != RequestResult.OK) { return validation; }
        if (!imageId.isEmpty() && !ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        FlagRecord record = access.record();
        float limit = (float) FlagConfig.maxRotation();
        record.setImageId(imageId);
        record.setVisible(FlagVisibility.afterImageApplication(record.isVisible(), imageId, appliesImage));
        record.setTransform(new FlagTransform(ox, oy, oz, scale, FlagTransform.normalizeAngle(yaw, limit),
                FlagTransform.normalizeAngle(pitch, limit), FlagTransform.normalizeAngle(roll, limit), waveAmplitude, symmetry));
        access.pole().setRecord(record);
        syncEntity(access.level(), record);
        notifyViewers(access.level(), target.pos(), player);
        return RequestResult.OK;
    }

    public static RequestResult applyStyleNamed(ServerPlayer player, String name, String imageId, float ox, float oy, float oz,
                                                float scale, float yaw, float pitch, float roll) {
        return applyStyleNamed(player, name, imageId, ox, oy, oz, scale, yaw, pitch, roll, null, null);
    }

    public static RequestResult applyStyleNamed(ServerPlayer player, String name, String imageId, float ox, float oy, float oz,
                                                float scale, float yaw, float pitch, float roll, FlagSymmetry symmetry) {
        return applyStyleNamed(player, name, imageId, ox, oy, oz, scale, yaw, pitch, roll, null, symmetry);
    }

    /** Command partial update: null amplitude/symmetry preserve those saved fields. */
    public static RequestResult applyStyleNamed(ServerPlayer player, String name, String imageId, float ox, float oy, float oz,
                                                float scale, float yaw, float pitch, float roll, Float waveAmplitude, FlagSymmetry symmetry) {
        if (!validPlayer(player) || imageId == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "named style " + name)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Access target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        FlagRecord record = target.record();
        float chosenAmplitude = waveAmplitude == null ? record.transform().waveAmplitude() : waveAmplitude;
        RequestResult validation = FlagTransform.validate(ox, oy, oz, scale, yaw, pitch, roll, chosenAmplitude);
        if (validation != RequestResult.OK) { return validation; }
        if (!imageId.isEmpty() && !ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        float limit = (float) FlagConfig.maxRotation();
        FlagSymmetry chosen = symmetry == null ? record.transform().symmetry() : symmetry;
        record.setImageId(imageId);
        record.setVisible(FlagVisibility.afterImageApplication(record.isVisible(), imageId, false));
        record.setTransform(new FlagTransform(ox, oy, oz, scale, FlagTransform.normalizeAngle(yaw, limit),
                FlagTransform.normalizeAngle(pitch, limit), FlagTransform.normalizeAngle(roll, limit), chosenAmplitude, chosen));
        target.pole().setRecord(record);
        syncEntity(target.level(), record);
        notifyViewers(target.level(), record.pole(), player);
        return RequestResult.OK;
    }

    public static RequestResult setSymmetryNamed(ServerPlayer player, String name, FlagSymmetry symmetry) {
        if (!validPlayer(player) || symmetry == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "symmetry " + name)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Access target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        FlagRecord record = target.record();
        record.setTransform(record.transform().withSymmetry(symmetry));
        target.pole().setRecord(record);
        syncEntity(target.level(), record);
        notifyViewers(target.level(), record.pole(), player);
        return RequestResult.OK;
    }

    public static RequestResult setWaveAmplitudeNamed(ServerPlayer player, String name, float waveAmplitude) {
        if (!validPlayer(player)) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "wave " + name)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        RequestResult validation = FlagTransform.validateWaveAmplitude(waveAmplitude);
        if (validation != RequestResult.OK) { return validation; }
        Access target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        FlagRecord record = target.record();
        record.setTransform(record.transform().withWaveAmplitude(waveAmplitude));
        target.pole().setRecord(record);
        syncEntity(target.level(), record);
        notifyViewers(target.level(), record.pole(), player);
        return RequestResult.OK;
    }

    public static RequestResult applyImageNamed(ServerPlayer player, String name, String imageId) {
        if (!validPlayer(player) || imageId == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "named image " + name)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Access target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        if (!imageId.isEmpty() && !ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        target.record().setImageId(imageId);
        target.record().setVisible(FlagVisibility.afterImageApplication(target.record().isVisible(), imageId, true));
        target.pole().setRecord(target.record());
        syncEntity(target.level(), target.record());
        notifyViewers(target.level(), target.record().pole(), player);
        return RequestResult.OK;
    }

    /**
     * Complete an upload on the server thread. Authorization, target state, transform
     * validation and the per-player request budget are checked before the image can be
     * written. A rejected or unauthorized upload therefore cannot leave gallery residue.
     */
    public static RequestResult completeUploadedImage(ServerPlayer player, ControlTarget target, FlagTransform transform, byte[] source) {
        if (!validPlayer(player) || target == null || transform == null || source == null) { return RequestResult.IMAGE_INVALID; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Access access = authorize(player, target);
        if (access.result() != RequestResult.OK) { return access.result(); }
        RequestResult validation = FlagTransform.validate(transform.offsetX(), transform.offsetY(), transform.offsetZ(),
                transform.scale(), transform.yaw(), transform.pitch(), transform.roll(), transform.waveAmplitude());
        if (validation != RequestResult.OK) { return validation; }
        if (!rate(player, "upload apply " + target.pos())) { return RequestResult.RATE_LIMITED; }
        RequestResult[] reason = {RequestResult.IMAGE_INVALID};
        String imageId = ServerImageLibrary.store(source, reason);
        if (imageId == null) { return reason[0]; }
        return assignAuthorizedUpload(player, access, target, imageId, transform);
    }

    private static RequestResult assignAuthorizedUpload(ServerPlayer player, Access access, ControlTarget target, String imageId, FlagTransform transform) {
        FlagRecord record = access.record();
        float limit = (float) FlagConfig.maxRotation();
        record.setImageId(imageId);
        record.setVisible(FlagVisibility.afterImageApplication(record.isVisible(), imageId, true));
        record.setTransform(new FlagTransform(transform.offsetX(), transform.offsetY(), transform.offsetZ(),
                transform.scale(), FlagTransform.normalizeAngle(transform.yaw(), limit),
                FlagTransform.normalizeAngle(transform.pitch(), limit), FlagTransform.normalizeAngle(transform.roll(), limit),
                transform.waveAmplitude(), transform.symmetry()));
        access.pole().setRecord(record);
        syncEntity(access.level(), record);
        notifyViewers(access.level(), target.pos(), player);
        return RequestResult.OK;
    }

    /** OP command helper for a crosshair target. */
    public static RequestResult applyImage(ServerPlayer player, BlockPos pos, String imageId) {
        if (!validPlayer(player) || pos == null || imageId == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "image " + pos)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        if (!withinInteractionRange(player, pos)) { return RequestResult.TOO_FAR; }
        Access access = authorize(player, ControlTarget.core(player.serverLevel().dimension(), pos));
        if (access.result() != RequestResult.OK) { return access.result(); }
        if (!imageId.isEmpty() && !ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        access.record().setImageId(imageId);
        access.record().setVisible(FlagVisibility.afterImageApplication(access.record().isVisible(), imageId, true));
        access.pole().setRecord(access.record());
        syncEntity(access.level(), access.record());
        notifyViewers(access.level(), pos, player);
        return RequestResult.OK;
    }

    private static void syncEntity(ServerLevel level, FlagRecord record) {
        FlagEntity flag = findBoundFlag(level, record.pole());
        if (flag != null) { flag.applyAppearance(record); }
    }

    /** Persist a new redstone edge rule on the same core. */
    public static RequestResult setRedstoneRule(ServerPlayer player, ControlTarget target, FlagRedstoneRule rule) {
        if (!validPlayer(player) || target == null || rule == null) { return RequestResult.INVALID_PARAMS; }
        if (!rate(player, "redstone " + target.pos())) { return RequestResult.RATE_LIMITED; }
        if (FlagRedstoneRule.validate(rule.rising()) != RequestResult.OK || FlagRedstoneRule.validate(rule.falling()) != RequestResult.OK) {
            return RequestResult.INVALID_PARAMS;
        }
        Access access = authorize(player, target);
        if (access.result() != RequestResult.OK) { return access.result(); }
        access.pole().setRedstoneRule(rule);
        notifyViewers(access.level(), target.pos(), player);
        return RequestResult.OK;
    }

    private static RequestResult renameRecord(ServerLevel level, SpecialFlagBlockEntity pole, FlagRecord record, String newName, ServerPlayer actor) {
        RequestResult result = directory(level.getServer()).rename(record.id(), newName);
        if (result != RequestResult.OK) { return result; }
        record.rename(newName);
        pole.setRecord(record);
        // Tooltip text is a cached copy, not ownership. Follow the UUID for every online holder.
        for (ServerPlayer holder : level.getServer().getPlayerList().getPlayers()) {
            boolean changed = false;
            for (int slot = 0; slot < holder.getInventory().getContainerSize(); slot++) {
                ItemStack stack = holder.getInventory().getItem(slot);
                if (record.id().equals(FlagControlPanelItem.boundId(stack))) {
                    FlagControlPanelItem.setBinding(stack, record.id(), newName);
                    changed = true;
                }
            }
            if (changed) {
                holder.getInventory().setChanged();
                holder.inventoryMenu.broadcastChanges();
            }
        }
        notifyViewers(level, pole.getBlockPos(), actor);
        return RequestResult.OK;
    }

    /** The console can rename a core or its UUID-matched held panel; OP stays required for commands only. */
    public static RequestResult renameByTarget(ServerPlayer player, ControlTarget target, String newName) {
        if (!validPlayer(player) || target == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "console rename " + target.pos())) { return RequestResult.RATE_LIMITED; }
        Access access = authorize(player, target);
        if (access.result() != RequestResult.OK) { return access.result(); }
        return renameRecord(access.level(), access.pole(), access.record(), newName, player);
    }

    public static RequestResult renameLocal(ServerPlayer player, BlockPos pos, String newName) {
        if (!validPlayer(player) || pos == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "rename " + pos)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        if (!withinInteractionRange(player, pos)) { return RequestResult.TOO_FAR; }
        Access access = authorize(player, ControlTarget.core(player.serverLevel().dimension(), pos));
        return access.result() == RequestResult.OK ? renameRecord(access.level(), access.pole(), access.record(), newName, player) : access.result();
    }

    public static RequestResult renameNamed(ServerPlayer player, String oldName, String newName) {
        if (!validPlayer(player)) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "rename " + oldName)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Access target = resolve(player.server, oldName);
        if (target.result() != RequestResult.OK) { return target.result(); }
        return renameRecord(target.level(), target.pole(), target.record(), newName, player);
    }

    /**
     * Return the single visual bound to this core. Extra copies from an old save or interrupted
     * placement are discarded immediately, so every client and every control action sees one flag.
     */
    public static FlagEntity findBoundFlag(ServerLevel level, BlockPos pos) {
        FlagEntity found = null;
        List<FlagEntity> duplicates = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof FlagEntity flag) || !flag.isBoundTo(pos)) { continue; }
            if (found == null) { found = flag; } else { duplicates.add(flag); }
        }
        // Defer removals until traversal is complete; entity storage may wrap the live map.
        for (FlagEntity duplicate : duplicates) { duplicate.discard(); }
        return found;
    }

    private static void discardBoundFlags(ServerLevel level, BlockPos pos) {
        List<FlagEntity> bound = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof FlagEntity flag && flag.isBoundTo(pos)) { bound.add(flag); }
        }
        for (FlagEntity flag : bound) { flag.discard(); }
    }

    /** Destructive invalidation: release name/UUID, remove every bound visual entity and clear corrupt core data. */
    public static void invalidateCore(ServerLevel level, SpecialFlagBlockEntity pole, String why) {
        BlockPos pos = pole.getBlockPos();
        FlagRecord record = pole.getRecord();
        MinecraftServer server = level.getServer();
        if (record != null) {
            directory(server).remove(record.id());
            debug("reset {} at {}: {}", record.name(), pos, why);
        }
        FlagDirectorySavedData.Entry stale = directory(server).findAt(level.dimension(), pos);
        if (stale != null) {
            directory(server).remove(stale.id());
        }
        discardBoundFlags(level, pos);
        pole.resetFlagData();
        notifyViewers(level, pos, null);
    }

    /** The special core itself is being removed. The block entity will be discarded by vanilla after this hook. */
    public static void onCoreRemoved(ServerLevel level, SpecialFlagBlockEntity pole) {
        BlockPos pos = pole.getBlockPos();
        FlagRecord record = pole.getRecord();
        MinecraftServer server = level.getServer();
        if (record != null) {
            directory(server).remove(record.id());
            debug("released {} at {}: core removed", record.name(), pos);
        }
        FlagDirectorySavedData.Entry stale = directory(server).findAt(level.dimension(), pos);
        if (stale != null) {
            directory(server).remove(stale.id());
        }
        discardBoundFlags(level, pos);
        pole.resetFlagData();
        notifyViewers(level, pos, null);
    }

    /**
     * A loaded active core keeps its saved identity/appearance even without any decorative parts.
     * An old inactive core or a newly placed one receives its system immediately.
     */
    public static void onCoreLoaded(ServerLevel level, SpecialFlagBlockEntity pole) {
        RequestResult result = ensureCore(level, pole.getBlockPos(), pole);
        if (result != RequestResult.OK) { debug("core at {} could not initialize: {}", pole.getBlockPos(), result); }
    }

    /** One-time r11 migration. A surviving core is sufficient; removed decorations do not invalidate its legacy flag. */
    public static void migrateLegacy(MinecraftServer server) {
        FlagSavedData legacy = FlagSavedData.get(server);
        if (legacy.isMigrated()) { return; }
        FlagDirectorySavedData dir = directory(server);
        dir.seedNextNumber(legacy.nextNumber());
        int moved = 0;
        for (FlagRecord record : legacy.records()) {
            try {
                ServerLevel level = server.getLevel(record.dimension());
                if (level == null) { continue; }
                level.getChunkAt(record.pole());
                if (!(level.getBlockEntity(record.pole()) instanceof SpecialFlagBlockEntity pole)) { continue; }
                FlagRecord installed = pole.getRecord();
                if (installed != null && !installed.id().equals(record.id())) { continue; }
                if (installed == null) {
                    if (!record.dimension().equals(level.dimension()) || !record.pole().equals(pole.getBlockPos())) { continue; }
                    pole.setRecord(record);
                }
                if (ensureCore(level, pole.getBlockPos(), pole) == RequestResult.OK) { moved++; }
            } catch (RuntimeException ex) {
                LOGGER.warn("Could not migrate legacy flag {}", record.id(), ex);
            }
        }
        dir.setDirty();
        legacy.markMigrated();
        LOGGER.info("Migrated {} flag system(s) into core block entities", moved);
    }

    /** Startup sweep touches only loaded chunks. Unloaded systems keep their saved name and state until visited. */
    public static void reconcileLoaded(MinecraftServer server) {
        FlagDirectorySavedData dir = directory(server);
        for (FlagDirectorySavedData.Entry entry : dir.entries()) {
            ServerLevel level = server.getLevel(entry.dimension());
            if (level == null || !level.hasChunkAt(entry.pole())) { continue; }
            if (level.getBlockEntity(entry.pole()) instanceof SpecialFlagBlockEntity pole) {
                FlagRecord record = pole.getRecord();
                if (record == null || !entry.id().equals(record.id()) || !isCoreStillValid(level, entry.pole(), pole)) {
                    invalidateCore(level, pole, "loaded core failed identity verification");
                }
            } else {
                dir.remove(entry.id());
                discardBoundFlags(level, entry.pole());
            }
        }
    }

    /** Blank/read-only view used for an unbound or irrecoverably stale handheld panel. */
    public static FlagSnapshot blankSnapshot(BlockPos pos, RequestResult reason, boolean canUpload) {
        BlockPos at = pos == null ? BlockPos.ZERO : pos;
        double defaultY = at.getY() + 2.0D;
        return new FlagSnapshot(at, false, false, defaultY, defaultY, false, defaultY, false, reason,
                "", "", 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, FlagSymmetry.NONE, 1.0F, canUpload, FlagRedstoneRule.NONE,
                FlagConsoleInputs.DEFAULT, new UUID(0L, 0L), false);
    }

    /**
     * Refresh every open console, not only the actor. Both addressing modes are sent;
     * the client accepts whichever matches its open screen. Unauthorized viewers only
     * receive a denied/blank view, so this never discloses a remote core's data.
     */
    private static void notifyViewers(ServerLevel level, BlockPos location, ServerPlayer actor) {
        MinecraftServer server = level.getServer();
        if (server == null) { return; }
        BlockPos pos = location.immutable();
        UUID actorId = actor == null ? null : actor.getUUID();
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (!validPlayer(viewer) || viewer.getUUID().equals(actorId)) { continue; }
            for (ControlTarget target : List.of(ControlTarget.core(level.dimension(), pos), ControlTarget.panel(level.dimension(), pos))) {
                FlagSnapshot view = snapshot(viewer, target);
                ModNetwork.sendSync(viewer, new FlagStateSyncPacket(target, view, view.reason(), null));
            }
        }
    }

    /** Operator-gated entry points for debug tools; permission is rechecked on the server. */
    public static boolean isOperator(ServerPlayer player) { return validPlayer(player) && permitted(player); }

    public static boolean allowDebugRequest(ServerPlayer player, String what) {
        return isOperator(player) && rate(player, "debug " + what);
    }

    /** Broadcast an administrative batch change, including back to the operator. */
    public static void notifyAllViewers(ServerLevel level, BlockPos location) {
        notifyViewers(level, location, null);
    }

    public static FlagSnapshot snapshot(ServerPlayer player, BlockPos pos) {
        return snapshot(player, ControlTarget.core(player.serverLevel().dimension(), pos));
    }

    public static FlagSnapshot snapshot(ServerPlayer player, ControlTarget target) {
        Access access = authorize(player, target);
        ServerLevel level = access.level();
        SpecialFlagBlockEntity pole = access.pole();
        FlagRecord record = access.record();
        boolean active = pole != null && pole.isActivated();
        FlagEntity entity = level == null || target == null || !target.isBound() ? null : findBoundFlag(level, target.pos());
        boolean allowed = access.result() == RequestResult.OK && entity != null;
        RequestResult reason = access.result() != RequestResult.OK ? access.result() : entity == null ? RequestResult.NO_ENTITY : RequestResult.OK;
        FlagTransform t = record == null ? FlagTransform.IDENTITY : record.transform();
        BlockPos pos = target == null ? BlockPos.ZERO : target.pos();
        double defaultY = pos.getY() + 2.0D;
        return new FlagSnapshot(pos, active, entity != null, entity == null ? defaultY : entity.getY(),
                entity == null ? defaultY : entity.getTargetY(), entity != null && entity.isMoving(), defaultY,
                allowed, reason, record == null ? "" : record.name(), record == null ? "" : record.imageId(),
                t.offsetX(), t.offsetY(), t.offsetZ(), t.scale(), t.yaw(), t.pitch(), t.roll(), t.symmetry(), t.waveAmplitude(), permitted(player),
                pole == null || pole.getRedstoneRule() == null ? FlagRedstoneRule.NONE : pole.getRedstoneRule(),
                pole == null ? FlagConsoleInputs.DEFAULT : pole.getMotionInputs(), record == null ? new UUID(0L, 0L) : record.id(),
                record != null && record.isVisible());
    }

    public static RequestResult bindPanelByName(ServerPlayer player, int handOrdinal, String name) {
        if (!validPlayer(player) || (handOrdinal != 0 && handOrdinal != 1)) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "panel bind")) { return RequestResult.RATE_LIMITED; }
        InteractionHand hand = handOrdinal == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof FlagControlPanelItem)) { return RequestResult.INVALID_PARAMS; }
        String wanted = name == null ? "" : name.trim();
        if (wanted.isEmpty()) {
            FlagControlPanelItem.clearBinding(stack);
            return RequestResult.OK;
        }
        FlagDirectorySavedData.Entry entry = directory(player.server).findByName(wanted);
        if (entry == null) { return RequestResult.UNKNOWN_FLAG; }
        FlagControlPanelItem.setBinding(stack, entry.id(), entry.name());
        return RequestResult.OK;
    }

    public static ItemStack heldPanelForTarget(ServerPlayer player, ControlTarget target) {
        if (player == null || target == null || !target.remote() || !target.isBound()) { return null; }
        FlagDirectorySavedData.Entry entry = directory(player.server).findAt(ResourceKey.create(Registries.DIMENSION, target.dimension()), target.pos());
        if (entry == null) { return null; }
        for (ItemStack stack : player.getHandSlots()) {
            if (stack.getItem() instanceof FlagControlPanelItem && entry.id().equals(FlagControlPanelItem.boundId(stack))) { return stack; }
        }
        return null;
    }

    public static List<String> galleryIds() { return ServerImageLibrary.listIds(); }

    public static String imageOf(ServerPlayer player, String name) {
        FlagDirectorySavedData.Entry entry = directory(player.server).findByName(name);
        if (entry == null) { return null; }
        ServerLevel level = player.server.getLevel(entry.dimension());
        if (level == null || !level.hasChunkAt(entry.pole())) { return null; }
        return level.getBlockEntity(entry.pole()) instanceof SpecialFlagBlockEntity pole && pole.getRecord() != null ? pole.getRecord().imageId() : null;
    }

    public static String defaultName(ServerPlayer player, BlockPos pos) {
        FlagDirectorySavedData.Entry entry = directory(player.server).findAt(player.serverLevel().dimension(), pos);
        return entry == null ? "" : entry.name();
    }

    public static void sendGallery(ServerPlayer player) {
        ModNetwork.sendGallery(player, new GallerySyncPacket(ServerImageLibrary.listIds()));
    }

    public static void onPlayerLoggedOut(UUID id) { RATE_LIMITER.clear(id); }
    public static void onServerStopping() { RATE_LIMITER.clearAll(); com.yutong.flag.network.ImageTransferManager.clear(); }
    public static void debug(String message, Object... args) { if (FlagConfig.debugLogging()) { LOGGER.info(message, args); } else { LOGGER.debug(message, args); } }
}
