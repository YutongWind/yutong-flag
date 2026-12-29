package com.yutong.flag.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.debug.DebugService;
import com.yutong.flag.logic.FlagBatchOperation;
import com.yutong.flag.logic.FlagBatchRules;
import com.yutong.flag.logic.FlagFacing;
import com.yutong.flag.logic.FlagSymmetry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/** Operator-only command surface; every edit is previewed and confirmed through DebugService. */
public final class FlagBatchCommand {
    private FlagBatchCommand() { }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("flagbatch")
                .requires(source -> source.hasPermission(FlagConfig.requiredPermissionLevel()))
                .then(Commands.literal("radius")
                        .then(Commands.argument("radius", IntegerArgumentType.integer(FlagBatchRules.MIN_RADIUS, FlagBatchRules.MAX_RADIUS))
                                .executes(c -> answer(c, DebugService.setRadius(player(c), IntegerArgumentType.getInteger(c, "radius"))))))
                .then(Commands.literal("source")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(c -> answer(c, DebugService.pickSourceByName(player(c), StringArgumentType.getString(c, "name"))))))
                .then(Commands.literal("status").executes(c -> status(c)))
                .then(Commands.literal("show").executes(c -> preview(c, FlagBatchOperation.show())))
                .then(Commands.literal("hide").executes(c -> preview(c, FlagBatchOperation.hide())))
                .then(Commands.literal("stop").executes(c -> preview(c, FlagBatchOperation.stop())))
                .then(Commands.literal("reset").executes(c -> preview(c, FlagBatchOperation.reset())))
                .then(Commands.literal("template").executes(c -> previewSource(c, 0)))
                .then(Commands.literal("transform").executes(c -> previewSource(c, 1)))
                .then(Commands.literal("animation").executes(c -> previewSource(c, 2)))
                .then(Commands.literal("motion").executes(c -> previewSource(c, 3)))
                .then(Commands.literal("redstone").executes(c -> previewSource(c, 4)))
                .then(Commands.literal("clearimage")
                        .executes(c -> preview(c, FlagBatchOperation.image(""))))
                .then(Commands.literal("image")
                        .then(Commands.argument("imageId", StringArgumentType.word())
                                .executes(c -> preview(c, FlagBatchOperation.image(StringArgumentType.getString(c, "imageId"))))))
                .then(Commands.literal("wave")
                        .then(Commands.argument("amplitude", DoubleArgumentType.doubleArg())
                                .executes(c -> preview(c, FlagBatchOperation.wave((float) DoubleArgumentType.getDouble(c, "amplitude"))))))
                .then(Commands.literal("symmetry")
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .executes(c -> symmetry(c))))
                .then(Commands.literal("facing")
                        .then(Commands.argument("direction", StringArgumentType.word())
                                .executes(c -> facing(c))))
                .then(Commands.literal("move")
                        .then(Commands.literal("up")
                                .then(Commands.argument("distance", DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("duration", DoubleArgumentType.doubleArg())
                                                .executes(c -> move(c, true)))))
                        .then(Commands.literal("down")
                                .then(Commands.argument("distance", DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("duration", DoubleArgumentType.doubleArg())
                                                .executes(c -> move(c, false))))))
                .then(Commands.literal("clone")
                        .then(Commands.argument("direction", StringArgumentType.word())
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, FlagBatchRules.MAX_LINE_LENGTH))
                                        .executes(FlagBatchCommand::cloneAhead))))
                .then(Commands.literal("cloneat")
                        .then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("y", IntegerArgumentType.integer())
                                        .then(Commands.argument("z", IntegerArgumentType.integer())
                                                .then(Commands.argument("direction", StringArgumentType.word())
                                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, FlagBatchRules.MAX_LINE_LENGTH))
                                                                .executes(FlagBatchCommand::cloneAt)))))))
                .then(Commands.literal("confirm")
                        .then(Commands.argument("token", StringArgumentType.word())
                                .executes(c -> answer(c, DebugService.confirm(player(c), StringArgumentType.getString(c, "token"))))))
                .then(Commands.literal("undo").executes(c -> answer(c, DebugService.undo(player(c)))))
                .then(Commands.literal("clear").executes(c -> {
                    ServerPlayer player = player(c);
                    if (player == null) { return 0; }
                    DebugService.handleClientAction(player, "clear");
                    DebugService.tell(player);
                    return 1;
                })));
    }

    private static ServerPlayer player(CommandContext<CommandSourceStack> context) {
        return context.getSource().getPlayer();
    }

    private static int answer(CommandContext<CommandSourceStack> context, boolean ok) {
        ServerPlayer player = player(context);
        if (player != null) { DebugService.tell(player); }
        return ok ? 1 : 0;
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = player(context);
        if (player == null) { return 0; }
        DebugService.tellStatus(player);
        return 1;
    }

    private static int preview(CommandContext<CommandSourceStack> context, FlagBatchOperation operation) {
        ServerPlayer player = player(context);
        if (player == null) { return 0; }
        return answer(context, DebugService.previewBatch(player, DebugService.view(player).radius(), operation));
    }

    private static int previewSource(CommandContext<CommandSourceStack> context, int kind) {
        ServerPlayer player = player(context);
        if (player == null) { return 0; }
        return answer(context, DebugService.previewCaptured(player, kind));
    }

    private static int symmetry(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = player(context);
        if (player == null) { return 0; }
        FlagSymmetry value = FlagSymmetry.parse(StringArgumentType.getString(context, "kind"));
        if (value == null) { DebugService.invalidAction(player); DebugService.tell(player); return 0; }
        return answer(context, DebugService.previewBatch(player, DebugService.view(player).radius(), FlagBatchOperation.symmetry(value)));
    }

    private static int facing(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = player(context);
        if (player == null) { return 0; }
        FlagFacing value = FlagFacing.parse(StringArgumentType.getString(context, "direction"));
        if (value == null) { DebugService.invalidAction(player); DebugService.tell(player); return 0; }
        return answer(context, DebugService.previewBatch(player, DebugService.view(player).radius(), FlagBatchOperation.facing(value)));
    }

    private static int move(CommandContext<CommandSourceStack> context, boolean up) {
        ServerPlayer player = player(context);
        if (player == null) { return 0; }
        double distance = DoubleArgumentType.getDouble(context, "distance");
        double duration = DoubleArgumentType.getDouble(context, "duration");
        return answer(context, DebugService.previewBatch(player, DebugService.view(player).radius(),
                FlagBatchOperation.move(up, new com.yutong.flag.logic.FlagConsoleInputs(distance, duration, up))));
    }

    private static int cloneAhead(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = player(context);
        if (player == null) { return 0; }
        Direction direction = Direction.byName(StringArgumentType.getString(context, "direction").toLowerCase(Locale.ROOT));
        if (direction == null || !direction.getAxis().isHorizontal()) { DebugService.invalidAction(player); DebugService.tell(player); return 0; }
        return answer(context, DebugService.previewCloneAhead(player, direction,
                IntegerArgumentType.getInteger(context, "count")));
    }

    private static int cloneAt(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = player(context);
        if (player == null) { return 0; }
        Direction direction = Direction.byName(StringArgumentType.getString(context, "direction").toLowerCase(Locale.ROOT));
        if (direction == null || !direction.getAxis().isHorizontal()) { DebugService.invalidAction(player); DebugService.tell(player); return 0; }
        BlockPos origin = new BlockPos(IntegerArgumentType.getInteger(context, "x"),
                IntegerArgumentType.getInteger(context, "y"), IntegerArgumentType.getInteger(context, "z"));
        int count = IntegerArgumentType.getInteger(context, "count");
        return answer(context, DebugService.previewClone(player, new DebugService.CloneRequest(origin, direction, count)));
    }
}
