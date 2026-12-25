package com.yutong.flag.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.yutong.flag.block.SpecialFlagBlock;
import com.yutong.flag.logic.FlagAction;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.logic.RequestResult;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Locale;

/**
 * Silent command front end for the very same executor and rules as the GUI.
 * Argument text is parsed defensively so malformed numbers never turn into a
 * Brigadier chat error; every rejected request simply returns 0.
 */
public final class FlagCommand {
    private static final SuggestionProvider<CommandSourceStack> DIRECTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(new String[]{"up", "down"}, builder);

    private FlagCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("flag")
                .then(Commands.literal("move")
                        .then(Commands.argument("direction", StringArgumentType.word())
                                .suggests(DIRECTIONS)
                                .then(Commands.argument("distance", StringArgumentType.word())
                                        .then(Commands.argument("duration", StringArgumentType.word())
                                                .executes(FlagCommand::executeMove)))))
                .then(Commands.literal("stop").executes(context -> executeSimple(context, FlagAction.STOP)))
                .then(Commands.literal("reset").executes(context -> executeSimple(context, FlagAction.RESET))));
    }

    private static int executeMove(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            FlagService.debug("command move rejected: non-player source");
            return 0;
        }
        String direction = StringArgumentType.getString(context, "direction").toLowerCase(Locale.ROOT);
        FlagAction action;
        if (direction.equals("up")) {
            action = FlagAction.MOVE_UP;
        } else if (direction.equals("down")) {
            action = FlagAction.MOVE_DOWN;
        } else {
            FlagService.debug("command move rejected: invalid direction");
            return 0;
        }
        double distance = parseFinite(StringArgumentType.getString(context, "distance"));
        double duration = parseFinite(StringArgumentType.getString(context, "duration"));
        if (Double.isNaN(distance) || Double.isNaN(duration)) {
            FlagService.debug("command move rejected: invalid numeric argument");
            return 0;
        }
        return run(player, action, distance, duration);
    }

    private static int executeSimple(CommandContext<CommandSourceStack> context, FlagAction action) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return 0;
        }
        return run(player, action, 0.0, 0.0);
    }

    private static int run(ServerPlayer player, FlagAction action, double distance, double duration) {
        HitResult hit = player.pick(20.0D, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            FlagService.debug("command {} rejected: no targeted block", action);
            return 0;
        }
        BlockPos pos = blockHit.getBlockPos();
        if (!(player.serverLevel().getBlockState(pos).getBlock() instanceof SpecialFlagBlock)) {
            FlagService.debug("command {} rejected: targeted block is not a special flagpole", action);
            return 0;
        }
        RequestResult result = FlagService.execute(player, pos, action, distance, duration);
        if (result != RequestResult.OK) {
            FlagService.debug("command {} rejected with {}", action, result);
            return 0;
        }
        return 1;
    }

    private static double parseFinite(String text) {
        try {
            double value = Double.parseDouble(text);
            return Double.isFinite(value) ? value : Double.NaN;
        } catch (NumberFormatException ex) {
            return Double.NaN;
        }
    }
}
