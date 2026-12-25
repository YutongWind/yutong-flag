package com.yutong.flag.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Server-authoritative, reloadable common configuration. */
public final class FlagConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue ENABLE_CONTROL_GUI = BUILDER
            .comment("Whether right-clicking an activated special flagpole may open the control GUI.")
            .define("enableControlGui", true);
    public static final ForgeConfigSpec.IntValue REQUIRED_PERMISSION_LEVEL = BUILDER
            .comment("Required operator permission level (vanilla levels 0..4).")
            .defineInRange("requiredPermissionLevel", 2, 0, 4);
    public static final ForgeConfigSpec.DoubleValue MAX_INTERACT_DISTANCE = BUILDER
            .comment("Maximum distance in blocks between player and flagpole for GUI actions and commands.")
            .defineInRange("maxInteractDistance", 8.0, 0.5, 128.0);
    public static final ForgeConfigSpec.DoubleValue MAX_MOVE_DISTANCE = BUILDER
            .comment("Maximum distance accepted by a single move request.")
            .defineInRange("maxMoveDistance", 64.0, 0.0, 1024.0);
    public static final ForgeConfigSpec.DoubleValue MAX_MOVE_TIME = BUILDER
            .comment("Maximum duration in seconds accepted by a single move request.")
            .defineInRange("maxMoveTime", 600.0, 0.05, 3600.0);
    public static final ForgeConfigSpec.DoubleValue MIN_MOVE_TIME = BUILDER
            .comment("Minimum duration in seconds accepted by a single move request.")
            .defineInRange("minMoveTime", 0.1, 0.01, 600.0);
    public static final ForgeConfigSpec.IntValue MAX_REQUESTS_PER_SECOND = BUILDER
            .comment("Maximum control requests accepted per player in any one-second window.")
            .defineInRange("maxRequestsPerSecond", 5, 1, 100);
    public static final ForgeConfigSpec.BooleanValue DEBUG_LOGGING = BUILDER
            .comment("Write flag control failures and diagnostics to the log.")
            .define("debugLogging", false);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private FlagConfig() {
    }

    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC);
    }

    public static boolean enableControlGui() {
        return ENABLE_CONTROL_GUI.get();
    }

    public static int requiredPermissionLevel() {
        return REQUIRED_PERMISSION_LEVEL.get();
    }

    public static double maxInteractDistance() {
        return MAX_INTERACT_DISTANCE.get();
    }

    public static double maxMoveDistance() {
        return MAX_MOVE_DISTANCE.get();
    }

    public static double maxMoveTime() {
        return MAX_MOVE_TIME.get();
    }

    public static double minMoveTime() {
        return MIN_MOVE_TIME.get();
    }

    public static int maxRequestsPerSecond() {
        return MAX_REQUESTS_PER_SECOND.get();
    }

    public static boolean debugLogging() {
        return DEBUG_LOGGING.get();
    }
}
