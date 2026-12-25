package com.yutong.flag.logic;

import com.yutong.flag.block.SpecialFlagBlock;
import com.yutong.flag.block.SpecialFlagBlockEntity;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.entity.FlagEntityFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The single authoritative executor for activation, commands and GUI actions.
 * All game-state work runs on the server thread.
 */
public final class FlagService {
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong_flag");
    private static final RequestRateLimiter RATE_LIMITER = new RequestRateLimiter(System::nanoTime);
    private static final double GENERATED_HEIGHT_OFFSET = 2.0;

    private FlagService() {
    }

    /**
     * Executes a validated action. On failure nothing is changed and no chat
     * message is emitted; debug logging is opt-in via the common config.
     */
    public static RequestResult execute(ServerPlayer player, BlockPos pos, FlagAction action,
                                        double distance, double time) {
        if (player == null || !player.isAlive() || player.isRemoved()) {
            debug("rejected {}: invalid player", action);
            return RequestResult.INVALID_PLAYER;
        }
        if (action == null) {
            debug("rejected null action");
            return RequestResult.INVALID_PARAMS;
        }
        if (!RATE_LIMITER.tryAcquire(player.getUUID(), FlagConfig.maxRequestsPerSecond())) {
            debug("rate limit triggered for action {}", action);
            return RequestResult.RATE_LIMITED;
        }
        if (action == FlagAction.REQUEST_STATE) {
            // Read-only refresh is allowed for observers, but follows the same rate limit.
            if (!withinInteractionRange(player, pos)) {
                return RequestResult.TOO_FAR;
            }
            return RequestResult.OK;
        }
        if (!player.hasPermissions(FlagConfig.requiredPermissionLevel())) {
            debug("action {} rejected: insufficient permission", action);
            return RequestResult.NO_PERMISSION;
        }
        if (!withinInteractionRange(player, pos)) {
            debug("action {} at {} rejected: too far", action, pos);
            return RequestResult.TOO_FAR;
        }
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SpecialFlagBlock)) {
            debug("action {} at {} rejected: not a special flagpole", action, pos);
            return RequestResult.WRONG_BLOCK;
        }
        if (!(level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity pole)) {
            debug("action {} at {} rejected: missing block entity", action, pos);
            return RequestResult.NO_BLOCK_ENTITY;
        }
        if (!pole.isActivated()) {
            debug("action {} at {} rejected: not activated", action, pos);
            return RequestResult.NOT_ACTIVATED;
        }
        Optional<FlagEntity> found = findBoundFlag(level, pos);
        if (found.isEmpty()) {
            debug("action {} at {} rejected: no bound flag entity", action, pos);
            return RequestResult.NO_ENTITY;
        }
        FlagEntity flag = found.get();
        switch (action) {
            case MOVE_UP, MOVE_DOWN -> {
                Optional<FlagMotion.MovePlan> plan = FlagMotion.planMove(action == FlagAction.MOVE_UP,
                        flag.getY(), distance, time, FlagConfig.maxMoveDistance(), FlagConfig.minMoveTime(),
                        FlagConfig.maxMoveTime());
                if (plan.isEmpty()) {
                    debug("action {} rejected: invalid distance/time parameters", action);
                    return RequestResult.INVALID_PARAMS;
                }
                flag.startMove(plan.get());
                debug("action {} at {} accepted: targetY={} ticks={}", action, pos,
                        plan.get().targetY(), plan.get().totalTicks());
                return RequestResult.OK;
            }
            case STOP -> {
                flag.stopMove();
                debug("action STOP at {} accepted", pos);
                return RequestResult.OK;
            }
            case RESET -> {
                flag.resetMove();
                debug("action RESET at {} accepted", pos);
                return RequestResult.OK;
            }
            default -> {
                return RequestResult.INVALID_PARAMS;
            }
        }
    }

    /**
     * Builds a complete, player-relative snapshot. Missing/invalid targets are
     * represented as safe defaults and an explanatory failure reason.
     */
    public static FlagSnapshot snapshot(ServerPlayer player, BlockPos pos) {
        double fallbackY = pos.getY() + GENERATED_HEIGHT_OFFSET;
        if (player == null) {
            return new FlagSnapshot(pos, false, false, fallbackY, fallbackY, false, fallbackY,
                    false, RequestResult.INVALID_PLAYER);
        }
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        boolean isSpecial = state.getBlock() instanceof SpecialFlagBlock;
        SpecialFlagBlockEntity pole = isSpecial && level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity be
                ? be : null;
        boolean activated = pole != null && pole.isActivated();
        Optional<FlagEntity> found = isSpecial && activated ? findBoundFlag(level, pos) : Optional.empty();
        boolean hasEntity = found.isPresent();
        FlagEntity flag = found.orElse(null);

        double entityY = hasEntity ? flag.getY() : fallbackY;
        double targetY = hasEntity ? flag.getTargetY() : fallbackY;
        boolean moving = hasEntity && flag.isMoving();
        double defaultY = hasEntity ? flag.getDefaultY() : fallbackY;

        RequestResult reason;
        if (!isSpecial) {
            reason = RequestResult.WRONG_BLOCK;
        } else if (pole == null) {
            reason = RequestResult.NO_BLOCK_ENTITY;
        } else if (!activated) {
            reason = RequestResult.NOT_ACTIVATED;
        } else if (!hasEntity) {
            reason = RequestResult.NO_ENTITY;
        } else if (!player.isAlive() || player.isRemoved()) {
            reason = RequestResult.INVALID_PLAYER;
        } else if (!player.hasPermissions(FlagConfig.requiredPermissionLevel())) {
            reason = RequestResult.NO_PERMISSION;
        } else if (!withinInteractionRange(player, pos)) {
            reason = RequestResult.TOO_FAR;
        } else {
            reason = RequestResult.OK;
        }
        boolean allowed = reason == RequestResult.OK;
        return new FlagSnapshot(pos, activated, hasEntity, entityY, targetY, moving, defaultY, allowed, reason);
    }

    public static boolean withinInteractionRange(ServerPlayer player, BlockPos pos) {
        double max = FlagConfig.maxInteractDistance();
        double dx = player.getX() - (pos.getX() + 0.5);
        double dy = player.getEyeY() - (pos.getY() + 0.5);
        double dz = player.getZ() - (pos.getZ() + 0.5);
        return dx * dx + dy * dy + dz * dz <= max * max;
    }

    /** First matching entity wins; duplicates are reported without players' identities. */
    public static Optional<FlagEntity> findBoundFlag(ServerLevel level, BlockPos pos) {
        FlagEntity first = null;
        int count = 0;
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof FlagEntity flag && flag.isBoundTo(pos)) {
                if (first == null) {
                    first = flag;
                }
                count++;
            }
        }
        if (count > 1) {
            debug("multiple bound flag entities ({}) at {}; using the first", count, pos);
        }
        return Optional.ofNullable(first);
    }

    /**
     * Activates a pole and creates its one bound flag. Already active poles are
     * never given a second entity by this method.
     */
    public static FlagEntity activate(ServerLevel level, BlockPos pos, SpecialFlagBlockEntity pole) {
        if (!pole.isActivated()) {
            pole.setActivated(true);
        }
        Optional<FlagEntity> existing = findBoundFlag(level, pos);
        if (existing.isPresent()) {
            return existing.get();
        }
        FlagEntity flag = FlagEntityFactory.create(level, pos);
        level.addFreshEntity(flag);
        debug("created bound flag entity at {} for pole {}", flag.blockPosition(), pos);
        return flag;
    }

    /** Removes every entity bound to the pole, used only when the pole is broken. */
    public static int removeBoundFlags(ServerLevel level, BlockPos pos) {
        List<FlagEntity> doomed = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof FlagEntity flag && flag.isBoundTo(pos)) {
                doomed.add(flag);
            }
        }
        for (FlagEntity flag : doomed) {
            flag.discard();
        }
        debug("removed {} bound flag entities for destroyed pole {}", doomed.size(), pos);
        return doomed.size();
    }

    public static void onPlayerLoggedOut(UUID playerId) {
        RATE_LIMITER.clear(playerId);
    }

    public static void onServerStopping() {
        RATE_LIMITER.clearAll();
    }

    public static void debug(String message, Object... args) {
        if (FlagConfig.debugLogging()) {
            LOGGER.info("[flag] " + message, args);
        }
    }
}
