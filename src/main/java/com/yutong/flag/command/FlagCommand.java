package com.yutong.flag.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.logic.FlagAction;
import com.yutong.flag.logic.FlagDirectorySavedData;
import com.yutong.flag.logic.FlagSavedData;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.logic.FlagSymmetry;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.logic.ServerImageLibrary;
import com.yutong.flag.network.ImageTransferManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Silent Brigadier front end. Every argument is textual so malformed input never produces a chat parse error. */
public final class FlagCommand {
    private static final SuggestionProvider<CommandSourceStack> DIRECTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(new String[]{"up", "down"}, builder);
    private static final SuggestionProvider<CommandSourceStack> NAMES =
            (context, builder) -> SharedSuggestionProvider.suggest(context.getSource().getServer() == null ? java.util.List.<String>of()
                    : FlagDirectorySavedData.get(context.getSource().getServer()).names(), builder);
    private static final SuggestionProvider<CommandSourceStack> SYMMETRIES =
            (context, builder) -> SharedSuggestionProvider.suggest(new String[]{"none", "horizontal", "vertical", "both"}, builder);

    private FlagCommand() { }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("flag")
                .then(Commands.literal("move")
                        .then(Commands.literal("up").then(Commands.argument("distance", StringArgumentType.word())
                                .then(Commands.argument("duration", StringArgumentType.word()).executes(c -> move(c, FlagAction.MOVE_UP, null)))))
                        .then(Commands.literal("down").then(Commands.argument("distance", StringArgumentType.word())
                                .then(Commands.argument("duration", StringArgumentType.word()).executes(c -> move(c, FlagAction.MOVE_DOWN, null)))))
                        .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES)
                                .then(Commands.literal("up").then(Commands.argument("distance", StringArgumentType.word())
                                        .then(Commands.argument("duration", StringArgumentType.word()).executes(c -> move(c, FlagAction.MOVE_UP, name(c))))))
                                .then(Commands.literal("down").then(Commands.argument("distance", StringArgumentType.word())
                                        .then(Commands.argument("duration", StringArgumentType.word()).executes(c -> move(c, FlagAction.MOVE_DOWN, name(c))))))))
                .then(Commands.literal("stop")
                        .executes(c -> simple(c, FlagAction.STOP, null))
                        .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES).executes(c -> simple(c, FlagAction.STOP, name(c)))))
                .then(Commands.literal("reset")
                        .executes(c -> simple(c, FlagAction.RESET, null))
                        .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES).executes(c -> simple(c, FlagAction.RESET, name(c)))))
                .then(Commands.literal("rename")
                        .then(Commands.argument("newName", StringArgumentType.word()).executes(FlagCommand::renameLocal))
                        .then(Commands.argument("oldName", StringArgumentType.word()).suggests(NAMES)
                                .then(Commands.argument("newName", StringArgumentType.word()).executes(FlagCommand::renameNamed))))
                .then(Commands.literal("style")
                        .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES)
                                .then(Commands.argument("offsetX", StringArgumentType.word()).then(Commands.argument("offsetY", StringArgumentType.word())
                                        .then(Commands.argument("offsetZ", StringArgumentType.word()).then(Commands.argument("scale", StringArgumentType.word())
                                                .then(Commands.argument("yaw", StringArgumentType.word()).then(Commands.argument("pitch", StringArgumentType.word())
                                                        .then(Commands.argument("roll", StringArgumentType.word()).executes(FlagCommand::styleNamed))))))))))
                .then(Commands.literal("image")
                        .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES)
                                .then(Commands.argument("image", StringArgumentType.word()).executes(FlagCommand::imageNamed))))
                .then(Commands.literal("symmetry")
                        .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES)
                                .then(Commands.argument("mode", StringArgumentType.word()).suggests(SYMMETRIES)
                                        .executes(FlagCommand::symmetryNamed))))
                .then(Commands.literal("wave")
                        .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES)
                                .then(Commands.argument("amplitude", StringArgumentType.word())
                                        .executes(FlagCommand::waveNamed))))
                .then(Commands.literal("gallery")
                        .then(Commands.argument("filename", StringArgumentType.word())
                                .executes(c -> gallery(c, null))
                                .then(Commands.argument("flagName", StringArgumentType.word()).suggests(NAMES)
                                        .executes(c -> gallery(c, StringArgumentType.getString(c, "flagName")))))));
    }

    private static String name(CommandContext<CommandSourceStack> context) { return StringArgumentType.getString(context, "name"); }
    private static double number(CommandContext<CommandSourceStack> context, String key) { return parseFinite(StringArgumentType.getString(context, key)); }

    private static int move(CommandContext<CommandSourceStack> context, FlagAction action, String target) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) { return 0; }
        if (target == null && !player.hasPermissions(FlagConfig.requiredPermissionLevel())) { return 0; }
        double distance = number(context, "distance");
        double duration = number(context, "duration");
        if (!Double.isFinite(distance) || !Double.isFinite(duration)) { return 0; }
        RequestResult result = target == null ? runLocal(player, action, distance, duration)
                : FlagService.executeNamed(player, target, action, distance, duration);
        return result == RequestResult.OK ? 1 : 0;
    }

    private static int simple(CommandContext<CommandSourceStack> context, FlagAction action, String target) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) { return 0; }
        if (target == null && !player.hasPermissions(FlagConfig.requiredPermissionLevel())) { return 0; }
        RequestResult result = target == null ? runLocal(player, action, 0.0, 0.0)
                : FlagService.executeNamed(player, target, action, 0.0, 0.0);
        return result == RequestResult.OK ? 1 : 0;
    }

    private static RequestResult runLocal(ServerPlayer player, FlagAction action, double distance, double duration) {
        BlockPos pos = crosshair(player);
        if (pos == null) { return RequestResult.WRONG_BLOCK; }
        return FlagService.execute(player, pos, action, distance, duration);
    }

    private static BlockPos crosshair(ServerPlayer player) {
        HitResult hit = player.pick(20.0D, 1.0F, false);
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) { return blockHit.getBlockPos(); }
        return null;
    }

    private static int renameLocal(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) { return 0; }
        BlockPos pos = crosshair(player);
        if (pos == null) { return 0; }
        return FlagService.renameLocal(player, pos, StringArgumentType.getString(context, "newName")) == RequestResult.OK ? 1 : 0;
    }

    private static int renameNamed(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) { return 0; }
        return FlagService.renameNamed(player, StringArgumentType.getString(context, "oldName"),
                StringArgumentType.getString(context, "newName")) == RequestResult.OK ? 1 : 0;
    }

    private static int styleNamed(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) { return 0; }
        String target = name(context);
        float ox = (float) number(context, "offsetX"); float oy = (float) number(context, "offsetY"); float oz = (float) number(context, "offsetZ");
        float scale = (float) number(context, "scale"); float yaw = (float) number(context, "yaw"); float pitch = (float) number(context, "pitch"); float roll = (float) number(context, "roll");
        String image = FlagService.imageOf(player, target);
        if (image == null) { return 0; }
        return FlagService.applyStyleNamed(player, target, image, ox, oy, oz, scale, yaw, pitch, roll) == RequestResult.OK ? 1 : 0;
    }

    private static int imageNamed(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null || !player.hasPermissions(FlagConfig.requiredPermissionLevel())) { return 0; }
        String value = StringArgumentType.getString(context, "image");
        String target = name(context);
        if (value.equalsIgnoreCase("clear")) {
            return FlagService.applyImageNamed(player, target, "") == RequestResult.OK ? 1 : 0;
        }
        // A 64-digit id is an already-normalised content address. Anything else is
        // treated as a basename of a PNG in the private gallery import directory.
        if (!ServerImageLibrary.ID.matcher(value).matches()) {
            RequestResult[] reason = {RequestResult.INVALID_PARAMS};
            value = ServerImageLibrary.importLocal(value, reason);
            if (value == null) { return 0; }
            ImageTransferManager.broadcastGallery(player.server);
        }
        return FlagService.applyImageNamed(player, target, value) == RequestResult.OK ? 1 : 0;
    }

    private static int symmetryNamed(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) { return 0; }
        FlagSymmetry symmetry = FlagSymmetry.parse(StringArgumentType.getString(context, "mode"));
        if (symmetry == null) { return 0; }
        return FlagService.setSymmetryNamed(player, name(context), symmetry) == RequestResult.OK ? 1 : 0;
    }

    private static int waveNamed(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) { return 0; }
        double amplitude = number(context, "amplitude");
        if (!Double.isFinite(amplitude)) { return 0; }
        return FlagService.setWaveAmplitudeNamed(player, name(context), (float) amplitude) == RequestResult.OK ? 1 : 0;
    }

    private static int gallery(CommandContext<CommandSourceStack> context, String flagName) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null || !player.hasPermissions(FlagConfig.requiredPermissionLevel())) { return 0; }
        RequestResult[] reason = {RequestResult.INVALID_PARAMS};
        String id = ServerImageLibrary.importLocal(StringArgumentType.getString(context, "filename"), reason);
        if (id == null) { return 0; }
        ImageTransferManager.broadcastGallery(player.server);
        if (flagName != null) {
            return FlagService.applyImageNamed(player, flagName, id) == RequestResult.OK ? 1 : 0;
        }
        BlockPos pos = crosshair(player);
        if (pos == null) { return 0; }
        return FlagService.applyImage(player, pos, id) == RequestResult.OK ? 1 : 0;
    }

    private static double parseFinite(String text) {
        try {
            double value = Double.parseDouble(text);
            return Double.isFinite(value) ? value : Double.NaN;
        } catch (NumberFormatException ex) { return Double.NaN; }
    }
}
