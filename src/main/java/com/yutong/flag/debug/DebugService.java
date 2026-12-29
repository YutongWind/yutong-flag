package com.yutong.flag.debug;

import com.yutong.flag.block.SpecialFlagBlock;
import com.yutong.flag.block.SpecialFlagBlockEntity;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.entity.FlagEntity;
import com.yutong.flag.logic.FlagBatchOperation;
import com.yutong.flag.logic.FlagBatchRules;
import com.yutong.flag.logic.FlagDirectorySavedData;
import com.yutong.flag.logic.FlagFacing;
import com.yutong.flag.logic.FlagMotion;
import com.yutong.flag.logic.FlagMotionState;
import com.yutong.flag.logic.FlagRecord;
import com.yutong.flag.logic.FlagRedstoneRule;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.logic.FlagTemplate;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.logic.ServerImageLibrary;
import com.yutong.flag.logic.WrenchState;
import com.yutong.flag.network.WrenchStatePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Server-authoritative operator tools. Every mutation is permission- and rate-checked
 * here, never only in the item or screen. Batch and line edits require a short-lived
 * preview token; one recent undo is retained per operator for the current server run.
 */
public final class DebugService {
    public static final String PICKED = "debug.yutong_flag.picked";
    public static final String CLEARED = "debug.yutong_flag.cleared";
    public static final String PREVIEW_BATCH = "debug.yutong_flag.preview_batch";
    public static final String PREVIEW_CLONE = "debug.yutong_flag.preview_clone";
    public static final String BATCH_DONE = "debug.yutong_flag.batch_done";
    public static final String CLONED = "debug.yutong_flag.cloned";
    public static final String UNDONE = "debug.yutong_flag.undone";
    public static final String NOTHING_UNDO = "debug.yutong_flag.nothing_undo";
    public static final String NO_TEMPLATE = "debug.yutong_flag.no_template";
    public static final String NO_TARGETS = "debug.yutong_flag.no_targets";
    public static final String TOKEN_INVALID = "debug.yutong_flag.token_invalid";
    public static final String TOKEN_EXPIRED = "debug.yutong_flag.token_expired";
    public static final String STALE = "debug.yutong_flag.stale";
    public static final String RADIUS_SET = "debug.yutong_flag.radius_set";
    public static final String INVALID_ACTION = "debug.yutong_flag.invalid_action";
    public static final String CLONE_BLOCKED = "debug.yutong_flag.clone_blocked";
    public static final String CLIENT_ONLY = "debug.yutong_flag.client_only";

    private static final long PREVIEW_LIFETIME_TICKS = 2400L;
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private DebugService() { }

    public enum Site { READY, OCCUPIED, UNLOADED }
    public record CloneRequest(BlockPos origin, Direction step, int count) {
        public CloneRequest {
            origin = origin.immutable();
            if (step == null || !step.getAxis().isHorizontal() || !FlagBatchRules.validLineLength(count)) {
                throw new IllegalArgumentException("clone line");
            }
        }
    }
    public record CloneCandidate(BlockPos pos, Site status) {
        public CloneCandidate { pos = pos.immutable(); }
    }
    private record TargetKey(UUID id, ResourceKey<Level> dimension, BlockPos pos) {
        private TargetKey { pos = pos.immutable(); }
    }
    private record Target(ServerLevel level, BlockPos pos, UUID id, SpecialFlagBlockEntity pole, FlagRecord record, FlagEntity entity) { }
    private record CreatedClone(ResourceKey<Level> dimension, BlockPos pos, UUID id) { }

    private static final class Pending {
        final String token, kind;
        final long expiresAt;
        final FlagBatchOperation operation;
        final List<TargetKey> targets;
        final CloneRequest clone;
        final FlagTemplate cloneTemplate;
        final String cloneSource;
        final List<CloneCandidate> clonePlan;
        final ResourceKey<Level> dimension;
        final int applicable;
        final int skipped;
        Pending(String token, String kind, long expiresAt, FlagBatchOperation operation, List<TargetKey> targets,
                CloneRequest clone, FlagTemplate cloneTemplate, String cloneSource, List<CloneCandidate> clonePlan,
                ResourceKey<Level> dimension, int applicable, int skipped) {
            this.token = token; this.kind = kind; this.expiresAt = expiresAt; this.operation = operation;
            this.targets = targets == null ? List.of() : List.copyOf(targets); this.clone = clone;
            this.cloneTemplate = cloneTemplate; this.cloneSource = cloneSource == null ? "" : cloneSource;
            this.clonePlan = clonePlan == null ? List.of() : List.copyOf(clonePlan);
            this.dimension = dimension; this.applicable = applicable; this.skipped = skipped;
        }
    }

    private sealed interface Undo permits PropertyUndo, MotionUndo, CloneUndo, MultiUndo { }
    private record PropertyUndo(TargetKey key, FlagTemplate before) implements Undo { }
    private record MotionUndo(TargetKey key, FlagMotionState before, com.yutong.flag.logic.FlagConsoleInputs inputsBefore) implements Undo { }
    private record CloneUndo(List<CreatedClone> created) implements Undo { }

    private static final class Session {
        int radius = FlagBatchRules.DEFAULT_RADIUS;
        FlagTemplate template;
        String sourceName = "";
        int lineLength = 5;
        Pending pending;
        Undo undo;
        String noticeKey = "";
        String noticeArg = "";
        int noticeCount;
        int noticeSkipped;
        int lastCount;
    }

    private static Session session(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player.getUUID(), ignored -> new Session());
    }

    private static void notice(Session s, String key, String arg, int count, int skipped) {
        s.noticeKey = key; s.noticeArg = arg == null ? "" : arg; s.noticeCount = count; s.noticeSkipped = skipped;
    }

    private static void fail(Session s, RequestResult result) {
        notice(s, "message.yutong_flag.result." + result.name().toLowerCase(Locale.ROOT), "", 0, 0);
    }

    private static boolean gate(ServerPlayer player, Session s, String what) {
        if (!FlagService.isOperator(player)) { fail(s, RequestResult.NO_PERMISSION); return false; }
        if (!FlagService.allowDebugRequest(player, what)) { fail(s, RequestResult.RATE_LIMITED); return false; }
        return true;
    }

    public static WrenchState view(ServerPlayer player) {
        Session s = session(player);
        Pending p = s.pending;
        boolean live = p != null && player.serverLevel().getGameTime() <= p.expiresAt;
        int line = p != null && "clone".equals(p.kind) ? p.clone.count() : s.lineLength;
        int pendingCount = live ? p.applicable : 0;
        int pendingSkipped = live ? p.skipped : 0;
        return new WrenchState(s.radius, s.template, s.sourceName, live ? p.token : "", live ? p.kind : "",
                pendingCount, pendingSkipped,
                line, s.undo == null ? 0 : 1, s.noticeKey, s.noticeArg, s.noticeCount, s.noticeSkipped, s.lastCount);
    }

    public static Component feedback(ServerPlayer player) {
        WrenchState s = view(player);
        return Component.translatable(s.noticeKey(), s.noticeArg(), s.noticeCount(), s.noticeSkipped(), s.pendingToken(), s.lastCount());
    }

    public static void sendState(ServerPlayer player) { sendState(player, false); }
    public static void sendState(ServerPlayer player, boolean open) {
        com.yutong.flag.network.ModNetwork.sendWrenchState(player, new WrenchStatePacket(view(player), open));
    }

    public static void tell(ServerPlayer player) { player.sendSystemMessage(feedback(player)); }

    /** Actual session summary for {@code /flagbatch status}, independent of the last action notice. */
    public static void tellStatus(ServerPlayer player) {
        WrenchState s = view(player);
        player.sendSystemMessage(s.template() == null ? Component.translatable(NO_TEMPLATE)
                : Component.translatable("debug.yutong_flag.source", s.sourceName()));
        String pending = s.pendingToken().isEmpty() ? Component.translatable("debug.yutong_flag.no_pending").getString()
                : Component.translatable("debug.yutong_flag.pending", s.pendingToken(), s.pendingCount(), s.pendingSkipped()).getString();
        player.sendSystemMessage(Component.translatable("debug.yutong_flag.scope", s.radius(), s.lineLength(), pending));
        player.sendSystemMessage(Component.translatable("debug.yutong_flag.undo_available", s.undoCount()));
    }

    public static boolean openWrench(ServerPlayer player) {
        Session s = session(player);
        if (!gate(player, s, "open")) { tell(player); sendState(player); return false; }
        sendState(player, true);
        return true;
    }

    public static void onLogout(UUID player) { SESSIONS.remove(player); }
    public static void clear() { SESSIONS.clear(); }

    /** Right-clicking a real loaded core with the wrench captures a detached template snapshot. */
    public static boolean pickSource(ServerPlayer player, BlockPos pos) {
        Session s = session(player);
        if (!gate(player, s, "pick")) { sendState(player); return false; }
        ServerLevel level = player.serverLevel();
        if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity pole)) {
            fail(s, RequestResult.NO_BLOCK_ENTITY); sendState(player); return false;
        }
        if (!FlagService.isCoreStillValid(level, pos, pole)) {
            fail(s, RequestResult.INVALID_PARAMS); sendState(player); return false;
        }
        FlagRecord record = pole.getRecord();
        s.template = FlagTemplate.of(record, pole.getRedstoneRule(), pole.getMotionInputs());
        s.sourceName = record.name();
        s.pending = null;
        notice(s, PICKED, record.name(), 0, 0);
        sendState(player);
        return true;
    }

    /** Capture a named, loaded core without requiring the item or line of sight. */
    public static boolean pickSourceByName(ServerPlayer player, String name) {
        Session s = session(player);
        if (!gate(player, s, "pick name")) { sendState(player); return false; }
        FlagDirectorySavedData.Entry entry = FlagDirectorySavedData.get(player.server).findByName(name == null ? "" : name);
        if (entry == null) { fail(s, RequestResult.UNKNOWN_FLAG); sendState(player); return false; }
        Target target = resolve(player.server, new TargetKey(entry.id(), entry.dimension(), entry.pole()));
        if (target == null) { fail(s, RequestResult.NOT_LOADED); sendState(player); return false; }
        s.template = FlagTemplate.of(target.record, target.pole.getRedstoneRule(), target.pole.getMotionInputs());
        s.sourceName = target.record.name();
        s.pending = null;
        notice(s, PICKED, s.sourceName, 0, 0);
        sendState(player);
        return true;
    }

    /** Direct single clone for the wrench. */
    public static boolean pasteDirect(ServerPlayer player, BlockPos target) {
        Session s = session(player);
        if (!gate(player, s, "paste")) { sendState(player); return false; }
        if (s.template == null) { notice(s, NO_TEMPLATE, "", 0, 0); sendState(player); return false; }
        ServerLevel level = player.serverLevel();
        Site site = cloneSite(level, target);
        if (site != Site.READY) {
            if (site == Site.UNLOADED) { fail(s, RequestResult.NOT_LOADED); }
            else { notice(s, CLONE_BLOCKED, "", 0, 0); }
            sendState(player); return false;
        }
        CreatedClone created = createClone(level, target, s.template);
        if (created == null) { notice(s, CLONE_BLOCKED, "", 0, 0); sendState(player); return false; }
        s.pending = null;
        s.undo = new CloneUndo(List.of(created));
        s.lastCount = 1;
        notice(s, CLONED, s.sourceName, 1, 0);
        sendState(player);
        return true;
    }

    public static boolean setRadius(ServerPlayer player, int radius) {
        Session s = session(player);
        if (!gate(player, s, "radius")) { sendState(player); return false; }
        if (!FlagBatchRules.validRadius(radius)) { fail(s, RequestResult.INVALID_PARAMS); sendState(player); return false; }
        if (s.radius != radius) { s.radius = radius; s.pending = null; }
        notice(s, RADIUS_SET, Integer.toString(radius), radius, 0);
        sendState(player);
        return true;
    }

    public static boolean previewBatch(ServerPlayer player, int radius, FlagBatchOperation operation) {
        Session s = session(player);
        if (!gate(player, s, "preview")) { sendState(player); return false; }
        if (!FlagBatchRules.validRadius(radius) || operation == null) { fail(s, RequestResult.INVALID_PARAMS); sendState(player); return false; }
        RequestResult valid = validateOperation(operation);
        if (valid != RequestResult.OK) { fail(s, valid); sendState(player); return false; }
        // A preview/confirm pair must use the same scope even when a command supplies
        // an explicit radius different from the previously saved session radius.
        s.radius = radius;
        List<Target> targets = collectTargets(player, radius);
        List<TargetKey> keys = new ArrayList<>();
        int skipped = 0;
        int applicable = 0;
        for (Target t : targets) {
            keys.add(key(t));
            if (canApply(t, operation)) { applicable++; } else { skipped++; }
        }
        if (applicable == 0) {
            s.pending = null;
            notice(s, NO_TARGETS, "", 0, skipped);
            sendState(player);
            return false;
        }
        String token = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        long expires = player.serverLevel().getGameTime() + PREVIEW_LIFETIME_TICKS;
        s.pending = new Pending(token, "batch", expires, operation, keys, null, null, "", List.of(),
                player.serverLevel().dimension(), applicable, skipped);
        notice(s, PREVIEW_BATCH, "", applicable, skipped);
        sendState(player);
        return true;
    }

    /** Apply the captured source's full template or one of its reusable aspects. */
    public static boolean previewCaptured(ServerPlayer player, int aspect) {
        Session s = session(player);
        if (s.template == null) { notice(s, NO_TEMPLATE, "", 0, 0); sendState(player); return false; }
        FlagBatchOperation operation = switch (aspect) {
            case 1 -> FlagBatchOperation.transform(s.template.transform());
            case 2 -> FlagBatchOperation.animation(s.template.transform(), s.template.motionInputs());
            case 3 -> FlagBatchOperation.motionInputs(s.template.motionInputs());
            case 4 -> FlagBatchOperation.redstone(s.template.redstoneRule());
            default -> FlagBatchOperation.template(s.template);
        };
        return previewBatch(player, s.radius, operation);
    }

    public static void invalidAction(ServerPlayer player) {
        Session s = session(player);
        notice(s, INVALID_ACTION, "", 0, 0);
        sendState(player);
    }

    public static List<CloneCandidate> clonePlan(ServerLevel level, CloneRequest request) {
        List<CloneCandidate> result = new ArrayList<>();
        for (BlockPos pos : linePositions(request.origin(), request.step(), request.count())) {
            result.add(new CloneCandidate(pos, cloneSite(level, pos)));
        }
        return List.copyOf(result);
    }

    public static boolean previewClone(ServerPlayer player, CloneRequest request) {
        Session s = session(player);
        if (!gate(player, s, "clone preview")) { sendState(player); return false; }
        if (s.template == null) { notice(s, NO_TEMPLATE, "", 0, 0); sendState(player); return false; }
        if (request == null) { fail(s, RequestResult.INVALID_PARAMS); sendState(player); return false; }
        ServerLevel level = player.serverLevel();
        List<CloneCandidate> plan = clonePlan(level, request);
        int ready = 0;
        for (CloneCandidate candidate : plan) { if (candidate.status() == Site.READY) { ready++; } }
        if (ready == 0) {
            s.pending = null;
            notice(s, NO_TARGETS, "", 0, plan.size());
            sendState(player);
            return false;
        }
        String token = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        long expires = level.getGameTime() + PREVIEW_LIFETIME_TICKS;
        s.lineLength = request.count();
        s.pending = new Pending(token, "clone", expires, null, null, request, s.template, s.sourceName, plan,
                level.dimension(), ready, plan.size() - ready);
        notice(s, PREVIEW_CLONE, "", ready, plan.size() - ready);
        sendState(player);
        return true;
    }

    /** GUI helper: a preview line starts at the block under the crosshair. */
    public static boolean previewCloneAhead(ServerPlayer player, Direction direction, int count) {
        BlockHitResult hit = rayTarget(player);
        if (hit == null) { Session s = session(player); fail(s, RequestResult.INVALID_PARAMS); sendState(player); return false; }
        try {
            return previewClone(player, new CloneRequest(hit.getBlockPos(), direction, count));
        } catch (IllegalArgumentException exception) {
            Session s = session(player); fail(s, RequestResult.INVALID_PARAMS); sendState(player); return false;
        }
    }

    /** Confirm whichever preview is still valid and unchanged. Never trusts a client-sent count or template. */
    public static boolean confirm(ServerPlayer player, String token) {
        Session s = session(player);
        if (!gate(player, s, "confirm")) { sendState(player); return false; }
        Pending p = s.pending;
        if (p == null || token == null || token.isEmpty() || !p.token.equals(token)) {
            notice(s, TOKEN_INVALID, "", 0, 0); sendState(player); return false;
        }
        ServerLevel level = player.serverLevel();
        if (level.getGameTime() > p.expiresAt) {
            s.pending = null; notice(s, TOKEN_EXPIRED, "", 0, 0); sendState(player); return false;
        }
        if (!level.dimension().equals(p.dimension)) {
            s.pending = null; notice(s, STALE, "", 0, 0); sendState(player); return false;
        }
        if ("clone".equals(p.kind)) { return confirmClone(player, s, p); }
        if ("batch".equals(p.kind)) { return confirmBatch(player, s, p); }
        notice(s, TOKEN_INVALID, "", 0, 0); sendState(player); return false;
    }

    private static boolean confirmClone(ServerPlayer player, Session s, Pending p) {
        ServerLevel level = player.serverLevel();
        List<CloneCandidate> fresh = clonePlan(level, p.clone);
        if (!fresh.equals(p.clonePlan)) {
            s.pending = null; notice(s, STALE, "", 0, 0); sendState(player); return false;
        }
        int ready = 0;
        for (CloneCandidate candidate : fresh) { if (candidate.status() == Site.READY) { ready++; } }
        if (ready == 0) {
            s.pending = null; notice(s, NO_TARGETS, "", 0, fresh.size()); sendState(player); return false;
        }
        List<CreatedClone> created = new ArrayList<>();
        for (CloneCandidate candidate : fresh) {
            if (candidate.status() != Site.READY) { continue; }
            CreatedClone one = createClone(level, candidate.pos(), p.cloneTemplate);
            if (one != null) { created.add(one); }
        }
        s.pending = null;
        if (created.isEmpty()) { notice(s, NO_TARGETS, "", 0, fresh.size()); sendState(player); return false; }
        s.undo = new CloneUndo(List.copyOf(created));
        s.lastCount = created.size();
        notice(s, CLONED, p.cloneSource, created.size(), fresh.size() - created.size());
        sendState(player);
        return true;
    }

    private static boolean confirmBatch(ServerPlayer player, Session s, Pending p) {
        List<Target> fresh = collectTargets(player, s.radius);
        List<TargetKey> currentKeys = new ArrayList<>();
        for (Target t : fresh) { currentKeys.add(key(t)); }
        if (!currentKeys.equals(p.targets)) {
            s.pending = null; notice(s, STALE, "", 0, 0); sendState(player); return false;
        }
        List<Undo> undo = new ArrayList<>();
        int changed = 0;
        int skipped = 0;
        for (Target target : fresh) {
            if (!canApply(target, p.operation)) { skipped++; continue; }
            if (p.operation.isMotionAction()) {
                FlagMotionState beforeMotion = target.entity.captureMotionState();
                com.yutong.flag.logic.FlagConsoleInputs beforeInputs = target.pole.getMotionInputs();
                if (!applyMotion(target, p.operation)) { skipped++; continue; }
                undo.add(new MotionUndo(key(target), beforeMotion, beforeInputs));
                changed++;
            } else {
                FlagTemplate before = templateOf(target);
                FlagTemplate after = p.operation.applyTo(before);
                writeProperties(target, after);
                undo.add(new PropertyUndo(key(target), before));
                changed++;
            }
            FlagService.notifyAllViewers(target.level, target.pos);
        }
        s.pending = null;
        if (changed == 0) { notice(s, NO_TARGETS, "", 0, skipped); sendState(player); return false; }
        s.undo = UndoList.of(undo);
        s.lastCount = changed;
        notice(s, BATCH_DONE, p.operation.kind().name(), changed, skipped);
        sendState(player);
        return true;
    }

    /** Undo only the most recent successful mutation of this operator. */
    public static boolean undo(ServerPlayer player) {
        Session s = session(player);
        if (!gate(player, s, "undo")) { sendState(player); return false; }
        Undo u = s.undo;
        if (u == null) { notice(s, NOTHING_UNDO, "", 0, 0); sendState(player); return false; }
        s.undo = null;
        s.pending = null;
        int restored = 0;
        MinecraftServer server = player.server;
        List<Undo> items = u instanceof MultiUndo multi ? multi.items : List.of(u);
        for (Undo item : items) {
            if (item instanceof PropertyUndo prop) {
                Target t = resolve(server, prop.key);
                if (t != null) {
                    writeProperties(t, prop.before);
                    FlagService.notifyAllViewers(t.level, t.pos);
                    restored++;
                }
            } else if (item instanceof MotionUndo motion) {
                Target t = resolve(server, motion.key);
                if (t != null && t.entity != null) {
                    t.entity.restoreMotionState(motion.before);
                    t.pole.setMotionInputs(motion.inputsBefore.distance(), motion.inputsBefore.duration(), motion.inputsBefore.up());
                    FlagService.notifyAllViewers(t.level, t.pos);
                    restored++;
                }
            } else if (item instanceof CloneUndo clones) {
                for (CreatedClone c : clones.created) {
                    ServerLevel level = server.getLevel(c.dimension);
                    if (level == null || !level.hasChunkAt(c.pos)) { continue; }
                    if (!(level.getBlockEntity(c.pos) instanceof SpecialFlagBlockEntity pole)) { continue; }
                    FlagRecord record = pole.getRecord();
                    if (record == null || !record.id().equals(c.id)) { continue; }
                    if (level.removeBlock(c.pos, false)) { restored++; }
                }
            }
        }
        s.lastCount = restored;
        notice(s, restored > 0 ? UNDONE : NOTHING_UNDO, "", restored, 0);
        sendState(player);
        return restored > 0;
    }

    /** Small action vocabulary used by the wrench screen; no arbitrary command text is evaluated. */
    public static void handleClientAction(ServerPlayer player, String action) {
        Session s = session(player);
        String[] parts = action == null ? new String[0] : action.split(":", 2);
        String verb = parts.length == 0 ? "" : parts[0];
        String value = parts.length > 1 ? parts[1] : "";
        switch (verb) {
            case "radius" -> {
                int radius;
                try { radius = Integer.parseInt(value); } catch (NumberFormatException ex) { radius = -1; }
                setRadius(player, radius);
            }
            case "show" -> previewBatch(player, s.radius, FlagBatchOperation.show());
            case "hide" -> previewBatch(player, s.radius, FlagBatchOperation.hide());
            case "stop" -> previewBatch(player, s.radius, FlagBatchOperation.stop());
            case "reset" -> previewBatch(player, s.radius, FlagBatchOperation.reset());
            case "wave" -> previewBatch(player, s.radius, FlagBatchOperation.wave(parseFloat(value)));
            case "image" -> previewBatch(player, s.radius, FlagBatchOperation.image("clear".equalsIgnoreCase(value) ? "" : value));
            case "template" -> {
                if (s.template == null) { notice(s, NO_TEMPLATE, "", 0, 0); sendState(player); }
                else { previewBatch(player, s.radius, FlagBatchOperation.template(s.template)); }
            }
            case "transform" -> {
                if (s.template == null) { notice(s, NO_TEMPLATE, "", 0, 0); sendState(player); }
                else { previewBatch(player, s.radius, FlagBatchOperation.transform(s.template.transform())); }
            }
            case "animation" -> {
                if (s.template == null) { notice(s, NO_TEMPLATE, "", 0, 0); sendState(player); }
                else { previewBatch(player, s.radius, FlagBatchOperation.animation(s.template.transform(), s.template.motionInputs())); }
            }
            case "redstone" -> {
                if (s.template == null) { notice(s, NO_TEMPLATE, "", 0, 0); sendState(player); }
                else { previewBatch(player, s.radius, FlagBatchOperation.redstone(s.template.redstoneRule())); }
            }
            case "motion" -> {
                if (s.template == null) { notice(s, NO_TEMPLATE, "", 0, 0); sendState(player); }
                else { previewBatch(player, s.radius, FlagBatchOperation.motionInputs(s.template.motionInputs())); }
            }
            case "confirm" -> confirm(player, value);
            case "undo" -> undo(player);
            case "open" -> openWrench(player);
            case "clone" -> {
                Direction direction = Direction.byName(value);
                if (direction == null || !direction.getAxis().isHorizontal()) {
                    notice(s, INVALID_ACTION, "", 0, 0); sendState(player);
                } else { previewCloneAhead(player, direction, s.lineLength); }
            }
            case "state" -> sendState(player);
            case "clear" -> {
                if (!gate(player, s, "clear")) { sendState(player); return; }
                s.template = null; s.sourceName = ""; s.pending = null;
                notice(s, CLEARED, "", 0, 0); sendState(player);
            }
            default -> { notice(s, INVALID_ACTION, "", 0, 0); sendState(player); }
        }
    }

    /** Server-side ray target used when the player right-clicks air with the wrench. */
    public static @org.jetbrains.annotations.Nullable BlockHitResult rayTarget(ServerPlayer player) {
        HitResult hit = player.pick(8.0D, 0.0F, false);
        return hit.getType() == HitResult.Type.BLOCK ? (BlockHitResult) hit : null;
    }

    private static float parseFloat(String value) {
        try { return Float.parseFloat(value); } catch (NumberFormatException ex) { return Float.NaN; }
    }

    private static RequestResult validateOperation(FlagBatchOperation op) {
        switch (op.kind()) {
            case IMAGE:
                return op.imageId().isEmpty() || ServerImageLibrary.exists(op.imageId()) ? RequestResult.OK : RequestResult.IMAGE_INVALID;
            case TEMPLATE:
                if (op.template() == null) { return RequestResult.INVALID_PARAMS; }
                if (!op.template().imageId().isEmpty() && !ServerImageLibrary.exists(op.template().imageId())) { return RequestResult.IMAGE_INVALID; }
                if (FlagTransform.validate(op.template().transform().offsetX(), op.template().transform().offsetY(),
                        op.template().transform().offsetZ(), op.template().transform().scale(), op.template().transform().yaw(),
                        op.template().transform().pitch(), op.template().transform().roll(), op.template().transform().waveAmplitude()) != RequestResult.OK) {
                    return RequestResult.INVALID_PARAMS;
                }
                if (FlagRedstoneRule.validate(op.template().redstoneRule().rising()) != RequestResult.OK
                        || FlagRedstoneRule.validate(op.template().redstoneRule().falling()) != RequestResult.OK) { return RequestResult.INVALID_PARAMS; }
                if (!validMotion(op.template().motionInputs(), op.template().motionInputs().up())) { return RequestResult.INVALID_PARAMS; }
                return RequestResult.OK;
            case TRANSFORM:
                if (op.transform() == null) { return RequestResult.INVALID_PARAMS; }
                FlagTransform f = op.transform();
                return FlagTransform.validate(f.offsetX(), f.offsetY(), f.offsetZ(), f.scale(), f.yaw(), f.pitch(), f.roll(), f.waveAmplitude());
            case ANIMATION:
                if (op.template() == null) { return RequestResult.INVALID_PARAMS; }
                return FlagTransform.validateWaveAmplitude(op.template().transform().waveAmplitude()) == RequestResult.OK
                        && validMotion(op.template().motionInputs(), op.template().motionInputs().up()) ? RequestResult.OK : RequestResult.INVALID_PARAMS;
            case MOTION_INPUTS:
                return validMotion(op.inputs(), op.inputs().up()) ? RequestResult.OK : RequestResult.INVALID_PARAMS;
            case MOVE_UP:
            case MOVE_DOWN:
                return validMotion(op.inputs(), op.kind() == com.yutong.flag.logic.FlagBatchKind.MOVE_UP)
                        ? RequestResult.OK : RequestResult.INVALID_PARAMS;
            case WAVE:
                return FlagTransform.validateWaveAmplitude(op.waveAmplitude());
            case REDSTONE:
                return FlagRedstoneRule.validate(op.redstoneRule().rising()) == RequestResult.OK
                        && FlagRedstoneRule.validate(op.redstoneRule().falling()) == RequestResult.OK ? RequestResult.OK : RequestResult.INVALID_PARAMS;
            default:
                return RequestResult.OK;
        }
    }

    private static boolean validMotion(com.yutong.flag.logic.FlagConsoleInputs inputs, boolean up) {
        return FlagBatchRules.validMotionInputs(inputs, up, FlagConfig.maxMoveDistance(),
                FlagConfig.minMoveTime(), FlagConfig.maxMoveTime());
    }

    private static List<Target> collectTargets(ServerPlayer player, int radius) {
        ServerLevel level = player.serverLevel();
        List<FlagDirectorySavedData.Entry> entries = FlagDirectorySavedData.get(player.server).entries();
        int max = FlagBatchRules.radiusSquared(radius);
        List<FlagDirectorySavedData.Entry> candidates = new ArrayList<>();
        for (FlagDirectorySavedData.Entry entry : entries) {
            if (!entry.dimension().equals(level.dimension()) || !level.hasChunkAt(entry.pole())) { continue; }
            if (squaredDistance(player.getX(), player.getY(), player.getZ(), entry.pole()) > max) { continue; }
            candidates.add(entry);
        }
        candidates.sort(Comparator.<FlagDirectorySavedData.Entry>comparingDouble(e ->
                        squaredDistance(player.getX(), player.getY(), player.getZ(), e.pole()))
                .thenComparing(e -> e.pole().asLong()));
        List<Target> result = new ArrayList<>();
        for (FlagDirectorySavedData.Entry entry : candidates) {
            if (result.size() >= FlagBatchRules.MAX_UNDO_ITEMS) { break; }
            TargetKey key = new TargetKey(entry.id(), entry.dimension(), entry.pole());
            Target target = resolve(player.server, key);
            if (target != null) { result.add(target); }
        }
        return result;
    }

    private static TargetKey key(Target t) { return new TargetKey(t.id, t.level.dimension(), t.pos); }

    private static @org.jetbrains.annotations.Nullable Target resolve(MinecraftServer server, TargetKey key) {
        ServerLevel level = server.getLevel(key.dimension);
        if (level == null || !level.hasChunkAt(key.pos)) { return null; }
        if (!(level.getBlockEntity(key.pos) instanceof SpecialFlagBlockEntity pole)) { return null; }
        if (!FlagService.isCoreStillValid(level, key.pos, pole)) { return null; }
        FlagRecord record = pole.getRecord();
        if (record == null || !record.id().equals(key.id)) { return null; }
        return new Target(level, key.pos, key.id, pole, record, FlagService.findBoundFlag(level, key.pos));
    }

    private static FlagTemplate templateOf(Target t) {
        return FlagTemplate.of(t.record, t.pole.getRedstoneRule(), t.pole.getMotionInputs());
    }

    private static boolean canApply(Target t, FlagBatchOperation op) {
        if (!op.isMotionAction()) { return true; }
        if (t.entity == null) { return false; }
        if (op.kind() == com.yutong.flag.logic.FlagBatchKind.STOP || op.kind() == com.yutong.flag.logic.FlagBatchKind.RESET) { return true; }
        com.yutong.flag.logic.FlagConsoleInputs inputs = op.inputs();
        return plan(t, op, inputs).isPresent();
    }

    private static Optional<FlagMotion.MovePlan> plan(Target t, FlagBatchOperation op, com.yutong.flag.logic.FlagConsoleInputs inputs) {
        return FlagMotion.planMove(op.kind() == com.yutong.flag.logic.FlagBatchKind.MOVE_UP, t.entity.getY(),
                inputs.distance(), inputs.duration(), FlagConfig.maxMoveDistance(), FlagConfig.minMoveTime(), FlagConfig.maxMoveTime());
    }

    private static boolean applyMotion(Target t, FlagBatchOperation op) {
        if (t.entity == null) { return false; }
        if (op.kind() == com.yutong.flag.logic.FlagBatchKind.STOP) { t.entity.stopMove(); return true; }
        if (op.kind() == com.yutong.flag.logic.FlagBatchKind.RESET) { t.entity.resetMove(); return true; }
        com.yutong.flag.logic.FlagConsoleInputs inputs = op.inputs();
        Optional<FlagMotion.MovePlan> move = plan(t, op, inputs);
        if (move.isEmpty()) { return false; }
        t.entity.startMove(move.get());
        t.pole.setMotionInputs(inputs.distance(), inputs.duration(), inputs.up());
        return true;
    }

    private static void writeProperties(Target t, FlagTemplate template) {
        template.applyTo(t.record);
        BlockState oldState = t.pole.getBlockState();
        Direction wanted = direction(template.facing());
        if (oldState.getValue(SpecialFlagBlock.FACING) != wanted) {
            t.level.setBlock(t.pos, oldState.setValue(SpecialFlagBlock.FACING, wanted), Block.UPDATE_ALL);
        }
        t.pole.setRecord(t.record);
        t.pole.setRedstoneRule(template.redstoneRule());
        com.yutong.flag.logic.FlagConsoleInputs inputs = template.motionInputs();
        t.pole.setMotionInputs(inputs.distance(), inputs.duration(), inputs.up());
        FlagEntity entity = FlagService.findBoundFlag(t.level, t.pos);
        if (entity != null) { entity.applyAppearance(t.record); }
    }

    /** Classifies a clone target without loading chunks or mutating blocks/entities. */
    public static Site cloneSite(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) { return Site.UNLOADED; }
        if (FlagService.findBoundFlag(level, pos) != null) { return Site.OCCUPIED; }
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        boolean water = fluid.isSource() && fluid.is(FluidTags.WATER);
        if (!state.isAir() && !state.canBeReplaced() && !water) { return Site.OCCUPIED; }
        if (!fluid.isEmpty() && !water) { return Site.OCCUPIED; }
        if (level.getBlockEntity(pos) != null) { return Site.OCCUPIED; }
        return Site.READY;
    }

    /** A clone uses a fresh identity/name and the captured template, never a copied directory or motion plan. */
    private static @org.jetbrains.annotations.Nullable CreatedClone createClone(ServerLevel level, BlockPos pos, FlagTemplate template) {
        if (template == null || cloneSite(level, pos) != Site.READY) { return null; }
        BlockState old = level.getBlockState(pos);
        FluidState fluid = old.getFluidState();
        boolean water = fluid.isSource() && fluid.is(FluidTags.WATER);
        BlockState placed = com.yutong.flag.registry.ModBlocks.FLAG_POLE_SPECIAL.get().defaultBlockState()
                .setValue(SpecialFlagBlock.ACTIVATED, true)
                .setValue(SpecialFlagBlock.FACING, direction(template.facing()))
                .setValue(SpecialFlagBlock.WATERLOGGED, water);
        if (!level.setBlock(pos, placed, Block.UPDATE_ALL)) { return null; }
        if (!(level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity pole)) { level.removeBlock(pos, false); return null; }
        if (FlagService.ensureCore(level, pos, pole) != RequestResult.OK) { level.removeBlock(pos, false); return null; }
        FlagRecord record = pole.getRecord();
        if (record == null) { level.removeBlock(pos, false); return null; }
        Target target = new Target(level, pos, record.id(), pole, record, FlagService.findBoundFlag(level, pos));
        writeProperties(target, template);
        FlagService.notifyAllViewers(level, pos);
        return new CreatedClone(level.dimension(), pos, record.id());
    }

    private static Direction direction(FlagFacing facing) { return Direction.valueOf(facing.name()); }

    private static double squaredDistance(double x, double y, double z, BlockPos pos) {
        double dx = x - (pos.getX() + 0.5D);
        double dy = y - (pos.getY() + 0.5D);
        double dz = z - (pos.getZ() + 0.5D);
        return dx * dx + dy * dy + dz * dz;
    }

    /** A clone line grows horizontally from its origin and never wraps or overflows. */
    private static List<BlockPos> linePositions(BlockPos origin, Direction step, int count) {
        if (origin == null || step == null || !step.getAxis().isHorizontal() || !FlagBatchRules.validLineLength(count)) {
            throw new IllegalArgumentException("invalid clone line");
        }
        List<BlockPos> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) { result.add(origin.relative(step, i)); }
        return List.copyOf(result);
    }

    private static final class UndoList {
        private UndoList() { }
        static Undo of(List<Undo> items) {
            if (items.size() == 1) { return items.get(0); }
            return new MultiUndo(List.copyOf(items));
        }
    }
    private record MultiUndo(List<Undo> items) implements Undo { }
}
