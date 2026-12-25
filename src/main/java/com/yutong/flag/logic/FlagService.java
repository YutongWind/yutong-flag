package com.yutong.flag.logic;

import com.yutong.flag.block.SpecialFlagBlock;
import com.yutong.flag.block.SpecialFlagBlockEntity;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.entity.FlagEntityFactory;
import com.yutong.flag.network.GallerySyncPacket;
import com.yutong.flag.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The single authoritative executor for activation, commands, GUI and image control. */
public final class FlagService {
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong_flag");
    private static final RequestRateLimiter RATE_LIMITER = new RequestRateLimiter(System::nanoTime);

    private FlagService() { }

    private static boolean validPlayer(ServerPlayer player) { return player != null && player.isAlive() && !player.isRemoved(); }

    private static boolean permitted(ServerPlayer player) { return player.hasPermissions(FlagConfig.requiredPermissionLevel()); }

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

    /** Validate and activate a newly built flagpole. Caller consumes the star only on OK. */
    public static RequestResult activate(ServerLevel level, BlockPos pos, SpecialFlagBlockEntity pole) {
        if (pole.isActivated()) { return RequestResult.OK; }
        if (!FlagStructure.isValid(level, pos)) { debug("activation at {} rejected: incomplete structure", pos); return RequestResult.STRUCTURE_INVALID; }
        FlagSavedData data = FlagSavedData.get(level.getServer());
        FlagRecord record = validRecordAt(level, pos);
        if (record != null) {
            // An inactive pole cannot legitimately own a live record. Release a stale identity before allocating anew.
            invalidateRecord(level, record, "stale record replaced during activation");
            record = null;
        }
        net.minecraft.core.Direction facing = level.getBlockState(pos).getValue(SpecialFlagBlock.FACING);
        if (record == null) { record = data.create(level.dimension(), pos); }
        if (record.facing() != facing) {
            record.setFacing(facing);
            data.setDirty();
        }
        pole.setActivated(true);
        FlagEntity entity = findBoundFlag(level, pos);
        if (entity == null) {
            entity = FlagEntityFactory.create(level, pos);
            entity.applyAppearance(record);
            level.addFreshEntity(entity);
        } else { entity.applyAppearance(record); }
        debug("activated {} as {}", pos, record.name());
        return RequestResult.OK;
    }

    /** Local (crosshair) actions. */
    public static RequestResult execute(ServerPlayer player, BlockPos pos, FlagAction action, double distance, double time) {
        if (!validPlayer(player) || pos == null || action == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "action " + action)) { return RequestResult.RATE_LIMITED; }
        if (action == FlagAction.REQUEST_STATE) { return withinInteractionRange(player, pos) ? RequestResult.OK : RequestResult.TOO_FAR; }
        if (!permitted(player)) { debug("action {} rejected: no permission", action); return RequestResult.NO_PERMISSION; }
        if (!withinInteractionRange(player, pos)) { return RequestResult.TOO_FAR; }
        ServerLevel level = player.serverLevel();
        if (!(level.getBlockState(pos).getBlock() instanceof SpecialFlagBlock)) { return RequestResult.WRONG_BLOCK; }
        if (!(level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity pole)) { return RequestResult.NO_BLOCK_ENTITY; }
        if (!pole.isActivated()) { return RequestResult.NOT_ACTIVATED; }
        FlagRecord record = validRecordAt(level, pos);
        if (record == null) { return RequestResult.NO_ENTITY; }
        return applyMotion(level, record, action, distance, time);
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

    /** Named control bypasses proximity only; OP permission and chunk loading still apply. */
    public static RequestResult executeNamed(ServerPlayer player, String name, FlagAction action, double distance, double time) {
        if (!validPlayer(player) || action == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "named action " + action)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Target target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        return applyMotion(target.level(), target.record(), action, distance, time);
    }

    private record Target(RequestResult result, ServerLevel level, FlagRecord record) { }

    private static Target resolve(MinecraftServer server, String name) {
        FlagRecord record = FlagSavedData.get(server).findByName(name);
        if (record == null) { return new Target(RequestResult.UNKNOWN_FLAG, null, null); }
        ServerLevel level = server.getLevel(record.dimension());
        if (level == null || !level.hasChunkAt(record.pole())) { return new Target(RequestResult.NOT_LOADED, null, null); }
        if (!isBoundPoleStillValid(level, record)) {
            invalidateRecord(level, record, "invalid structure or unactivated special pole");
            return new Target(RequestResult.WRONG_BLOCK, null, null);
        }
        return new Target(RequestResult.OK, level, record);
    }

    public static RequestResult applyStyle(ServerPlayer player, BlockPos pos, String imageId, float ox, float oy, float oz,
                                           float scale, float yaw, float pitch, float roll) {
        return applyStyle(player, pos, imageId, ox, oy, oz, scale, yaw, pitch, roll, FlagSymmetry.NONE);
    }

    /** GUI/r09 submission: the mirror choice is part of the full appearance transform. */
    public static RequestResult applyStyle(ServerPlayer player, BlockPos pos, String imageId, float ox, float oy, float oz,
                                           float scale, float yaw, float pitch, float roll, FlagSymmetry symmetry) {
        return applyStyle(player, pos, imageId, ox, oy, oz, scale, yaw, pitch, roll,
                FlagTransform.DEFAULT_WAVE_AMPLITUDE, symmetry);
    }

    /** r10 full appearance submission, including the configured flutter strength. */
    public static RequestResult applyStyle(ServerPlayer player, BlockPos pos, String imageId, float ox, float oy, float oz,
                                           float scale, float yaw, float pitch, float roll, float waveAmplitude,
                                           FlagSymmetry symmetry) {
        if (!validPlayer(player) || pos == null || imageId == null) { return RequestResult.INVALID_PARAMS; }
        if (!rate(player, "style " + pos)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        if (!withinInteractionRange(player, pos)) { return RequestResult.TOO_FAR; }
        ServerLevel level = player.serverLevel();
        FlagSavedData data = FlagSavedData.get(player.server);
        FlagRecord record = validRecordAt(level, pos);
        if (record == null) { return RequestResult.NOT_ACTIVATED; }
        RequestResult result = FlagTransform.validate(ox, oy, oz, scale, yaw, pitch, roll, waveAmplitude);
        if (result != RequestResult.OK) { return result; }
        if (!imageId.isEmpty() && !ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        float limit = (float) FlagConfig.maxRotation();
        float nyaw = FlagTransform.normalizeAngle(yaw, limit);
        float npitch = FlagTransform.normalizeAngle(pitch, limit);
        float nroll = FlagTransform.normalizeAngle(roll, limit);
        record.setImageId(imageId);
        record.setTransform(new FlagTransform(ox, oy, oz, scale, nyaw, npitch, nroll, waveAmplitude, symmetry));
        data.setDirty();
        syncEntity(level, record);
        return RequestResult.OK;
    }

    /** Remote free-transform update. The target chunk must be loaded and the sender must be OP. */
    public static RequestResult applyStyleNamed(ServerPlayer player, String name, String imageId, float ox, float oy, float oz,
                                                float scale, float yaw, float pitch, float roll) {
        return applyStyleNamed(player, name, imageId, ox, oy, oz, scale, yaw, pitch, roll, null);
    }

    /**
     * Remote style update. A null symmetry preserves the saved mirror state so
     * the older seven-number command shape never silently cancels a mirror.
     */
    public static RequestResult applyStyleNamed(ServerPlayer player, String name, String imageId, float ox, float oy, float oz,
                                                float scale, float yaw, float pitch, float roll, FlagSymmetry symmetry) {
        return applyStyleNamed(player, name, imageId, ox, oy, oz, scale, yaw, pitch, roll, null, symmetry);
    }

    /** r10 GUI submission. A null amplitude or symmetry preserves that saved field (commands stay partial-update safe). */
    public static RequestResult applyStyleNamed(ServerPlayer player, String name, String imageId, float ox, float oy, float oz,
                                                float scale, float yaw, float pitch, float roll, Float waveAmplitude, FlagSymmetry symmetry) {
        if (!validPlayer(player) || imageId == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "named style " + name)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Target target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        FlagRecord record = target.record();
        float chosenAmplitude = waveAmplitude == null ? record.transform().waveAmplitude() : waveAmplitude;
        RequestResult validation = FlagTransform.validate(ox, oy, oz, scale, yaw, pitch, roll, chosenAmplitude);
        if (validation != RequestResult.OK) { return validation; }
        if (!imageId.isEmpty() && !ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        float limit = (float) FlagConfig.maxRotation();
        FlagSymmetry chosen = symmetry == null ? record.transform().symmetry() : symmetry;
        record.setImageId(imageId);
        record.setTransform(new FlagTransform(ox, oy, oz, scale, FlagTransform.normalizeAngle(yaw, limit),
                FlagTransform.normalizeAngle(pitch, limit), FlagTransform.normalizeAngle(roll, limit), chosenAmplitude, chosen));
        FlagSavedData.get(player.server).setDirty();
        syncEntity(target.level(), record);
        return RequestResult.OK;
    }

    /** Change only the left/right and top/bottom mirror flags, keeping every other transform field. */
    public static RequestResult setSymmetryNamed(ServerPlayer player, String name, FlagSymmetry symmetry) {
        if (!validPlayer(player) || symmetry == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "symmetry " + name)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Target target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        target.record().setTransform(target.record().transform().withSymmetry(symmetry));
        FlagSavedData.get(player.server).setDirty();
        syncEntity(target.level(), target.record());
        return RequestResult.OK;
    }

    /** Adjust only flutter amplitude; the picture, pose, mirrors and motion remain untouched. */
    public static RequestResult setWaveAmplitudeNamed(ServerPlayer player, String name, float waveAmplitude) {
        if (!validPlayer(player)) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "wave " + name)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        RequestResult validation = FlagTransform.validateWaveAmplitude(waveAmplitude);
        if (validation != RequestResult.OK) { return validation; }
        Target target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        target.record().setTransform(target.record().transform().withWaveAmplitude(waveAmplitude));
        FlagSavedData.get(player.server).setDirty();
        syncEntity(target.level(), target.record());
        return RequestResult.OK;
    }

    public static RequestResult applyImageNamed(ServerPlayer player, String name, String imageId) {
        if (!validPlayer(player) || imageId == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "named image " + name)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Target target = resolve(player.server, name);
        if (target.result() != RequestResult.OK) { return target.result(); }
        if (!imageId.isEmpty() && !ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        target.record().setImageId(imageId);
        FlagSavedData.get(player.server).setDirty();
        syncEntity(target.level(), target.record());
        return RequestResult.OK;
    }

    /** Completion hook for the authenticated PNG upload; permission and locality are checked again. */
    public static RequestResult assignUploadedImage(ServerPlayer player, BlockPos pos, String imageId) {
        if (!validPlayer(player) || pos == null || !ServerImageLibrary.ID.matcher(imageId).matches()) { return RequestResult.IMAGE_INVALID; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        if (!withinInteractionRange(player, pos)) { return RequestResult.TOO_FAR; }
        ServerLevel level = player.serverLevel();
        FlagSavedData data = FlagSavedData.get(player.server);
        FlagRecord record = validRecordAt(level, pos);
        if (record == null) { return RequestResult.NOT_ACTIVATED; }
        if (!ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        record.setImageId(imageId);
        data.setDirty();
        syncEntity(level, record);
        return RequestResult.OK;
    }

    public static RequestResult applyImage(ServerPlayer player, BlockPos pos, String imageId) {
        if (!validPlayer(player) || pos == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "image " + pos)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        if (!withinInteractionRange(player, pos)) { return RequestResult.TOO_FAR; }
        FlagRecord record = validRecordAt(player.serverLevel(), pos);
        if (record == null) { return RequestResult.NOT_ACTIVATED; }
        if (!imageId.isEmpty() && !ServerImageLibrary.exists(imageId)) { return RequestResult.IMAGE_INVALID; }
        record.setImageId(imageId);
        FlagSavedData.get(player.server).setDirty();
        syncEntity(player.serverLevel(), record);
        return RequestResult.OK;
    }

    private static void syncEntity(ServerLevel level, FlagRecord record) {
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof FlagEntity flag && flag.isBoundTo(record.pole())) { flag.applyAppearance(record); }
        }
    }

    public static RequestResult renameLocal(ServerPlayer player, BlockPos pos, String newName) {
        if (!validPlayer(player) || pos == null) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "rename " + pos)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        if (!withinInteractionRange(player, pos)) { return RequestResult.TOO_FAR; }
        FlagSavedData data = FlagSavedData.get(player.server);
        FlagRecord record = validRecordAt(player.serverLevel(), pos);
        return record == null ? RequestResult.UNKNOWN_FLAG : data.rename(record, newName);
    }

    public static RequestResult renameNamed(ServerPlayer player, String oldName, String newName) {
        if (!validPlayer(player)) { return RequestResult.INVALID_PLAYER; }
        if (!rate(player, "rename " + oldName)) { return RequestResult.RATE_LIMITED; }
        if (!permitted(player)) { return RequestResult.NO_PERMISSION; }
        Target target = resolve(player.server, oldName);
        if (target.result() != RequestResult.OK) { return target.result(); }
        return FlagSavedData.get(player.server).rename(target.record(), newName);
    }

    public static FlagEntity findBoundFlag(ServerLevel level, BlockPos pos) {
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof FlagEntity flag && flag.isBoundTo(pos)) { return flag; }
        }
        return null;
    }

    public static void removeBoundFlags(ServerLevel level, BlockPos pos) {
        FlagRecord removed = FlagSavedData.get(level.getServer()).removeAt(level.dimension(), pos);
        if (removed != null) { debug("released {} at {}", removed.name(), pos); }
        List<FlagEntity> bound = new java.util.ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof FlagEntity flag && flag.isBoundTo(pos)) { bound.add(flag); }
        }
        for (FlagEntity flag : bound) { flag.discard(); }
    }

    /** Called before any structural piece disappears; all four kinds belong to the system above/below them. */
    public static void onComponentBroken(ServerLevel level, BlockPos broken) {
        FlagSavedData data = FlagSavedData.get(level.getServer());
        List<FlagRecord> brokenRecords = new java.util.ArrayList<>();
        for (FlagRecord record : data.records()) {
            if (!record.dimension().equals(level.dimension()) || record.pole().getX() != broken.getX()
                    || record.pole().getZ() != broken.getZ()) { continue; }
            int bottom = record.pole().getY() - 1;
            int cursor = record.pole().getY() + 1;
            while (level.getBlockState(new BlockPos(broken.getX(), cursor, broken.getZ())).is(com.yutong.flag.registry.ModBlocks.FLAG_POLE.get())) { cursor++; }
            int top = cursor; // inclusive; the first non-pole cell must be the top cap (or could already be air)
            if (broken.getY() >= bottom && broken.getY() <= top) {
                brokenRecords.add(record);
            }
        }
        if (!brokenRecords.isEmpty()) {
            data.removeAll(brokenRecords);
            for (FlagRecord record : brokenRecords) {
                removeBoundFlags(level, record.pole());
                debug("released {} after component at {}", record.name(), broken);
            }
        }
    }

    public static FlagSnapshot snapshot(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        boolean active = level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity pole && pole.isActivated();
        FlagRecord record = validRecordAt(level, pos);
        FlagEntity entity = findBoundFlag(level, pos);
        boolean allowed = permitted(player) && withinInteractionRange(player, pos) && active && entity != null;
        RequestResult reason = allowed ? RequestResult.OK : !permitted(player) ? RequestResult.NO_PERMISSION
                : !withinInteractionRange(player, pos) ? RequestResult.TOO_FAR : !active ? RequestResult.NOT_ACTIVATED
                : entity == null ? RequestResult.NO_ENTITY : RequestResult.OK;
        FlagTransform t = record == null ? FlagTransform.IDENTITY : record.transform();
        double defaultY = pos.getY() + 2.0;
        return new FlagSnapshot(pos, active, entity != null, entity == null ? defaultY : entity.getY(),
                entity == null ? defaultY : entity.getTargetY(), entity != null && entity.isMoving(), defaultY,
                allowed, reason, record == null ? "" : record.name(), record == null ? "" : record.imageId(),
                t.offsetX(), t.offsetY(), t.offsetZ(), t.scale(), t.yaw(), t.pitch(), t.roll(), t.symmetry(), t.waveAmplitude());
    }

    /** A loaded record must still own a complete, activated special pole. Unloaded chunks are deliberately left alone. */
    private static boolean isBoundPoleStillValid(ServerLevel level, FlagRecord record) {
        if (!level.hasChunkAt(record.pole())) { return true; }
        return FlagStructure.isValid(level, record.pole())
                && level.getBlockEntity(record.pole()) instanceof SpecialFlagBlockEntity pole && pole.isActivated();
    }

    private static FlagRecord validRecordAt(ServerLevel level, BlockPos pos) {
        FlagRecord record = FlagSavedData.get(level.getServer()).findAt(level.dimension(), pos);
        if (record != null && !isBoundPoleStillValid(level, record)) {
            invalidateRecord(level, record, "broken or stale pole system");
            return null;
        }
        return record;
    }

    private static void invalidateRecord(ServerLevel level, FlagRecord record, String why) {
        FlagSavedData.get(level.getServer()).removeAll(List.of(record));
        removeBoundFlags(level, record.pole());
        debug("released {} at {}: {}", record.name(), record.pole(), why);
    }

    /** Startup sweep only touches chunks that are already loaded; unloaded systems keep their saved name and state. */
    public static void reconcileLoaded(MinecraftServer server) {
        FlagSavedData data = FlagSavedData.get(server);
        for (FlagRecord record : data.records()) {
            ServerLevel level = server.getLevel(record.dimension());
            if (level != null && level.hasChunkAt(record.pole()) && !isBoundPoleStillValid(level, record)) {
                invalidateRecord(level, record, "loaded structure failed startup verification");
            }
        }
    }

    public static List<String> galleryIds() { return ServerImageLibrary.listIds(); }

    public static String imageOf(ServerPlayer player, String name) {
        FlagRecord record = FlagSavedData.get(player.server).findByName(name);
        return record == null ? null : record.imageId();
    }

    public static String defaultName(ServerPlayer player, BlockPos pos) {
        FlagRecord record = FlagSavedData.get(player.server).findAt(player.serverLevel().dimension(), pos);
        return record == null ? "" : record.name();
    }

    public static void sendGallery(ServerPlayer player) {
        ModNetwork.sendGallery(player, new GallerySyncPacket(ServerImageLibrary.listIds()));
    }

    public static void onPlayerLoggedOut(UUID id) { RATE_LIMITER.clear(id); }
    public static void onServerStopping() { RATE_LIMITER.clearAll(); com.yutong.flag.network.ImageTransferManager.clear(); }
    public static void debug(String message, Object... args) { if (FlagConfig.debugLogging()) { LOGGER.info(message, args); } else { LOGGER.debug(message, args); } }
}
