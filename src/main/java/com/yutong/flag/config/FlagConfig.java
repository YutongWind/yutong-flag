package com.yutong.flag.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

import java.nio.file.Path;

/** Reloadable server/common settings. The file and image library share config/yutong_flag/. */
public final class FlagConfig {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue ENABLE_CONTROL_GUI = B.comment("Allow opening the control GUI.").define("enableControlGui", true);
    public static final ForgeConfigSpec.IntValue REQUIRED_PERMISSION_LEVEL = B.comment("Vanilla operator level required for every mutation.").defineInRange("requiredPermissionLevel", 2, 0, 4);
    public static final ForgeConfigSpec.DoubleValue MAX_INTERACT_DISTANCE = B.comment("Local GUI/command interaction distance in blocks.").defineInRange("maxInteractDistance", 8.0, 0.5, 128.0);
    public static final ForgeConfigSpec.DoubleValue MAX_MOVE_DISTANCE = B.comment("Maximum distance of one move request.").defineInRange("maxMoveDistance", 64.0, 0.0, 1024.0);
    public static final ForgeConfigSpec.DoubleValue MAX_MOVE_TIME = B.comment("Maximum move duration in seconds.").defineInRange("maxMoveTime", 600.0, 0.05, 3600.0);
    public static final ForgeConfigSpec.DoubleValue MIN_MOVE_TIME = B.comment("Minimum move duration in seconds.").defineInRange("minMoveTime", 0.1, 0.01, 600.0);
    public static final ForgeConfigSpec.IntValue MAX_REQUESTS_PER_SECOND = B.comment("Maximum control requests per player per second.").defineInRange("maxRequestsPerSecond", 5, 1, 100);
    public static final ForgeConfigSpec.BooleanValue DEBUG_LOGGING = B.comment("Log rejected requests for diagnostics.").define("debugLogging", false);

    public static final ForgeConfigSpec.DoubleValue MAX_OFFSET = B.comment("Maximum absolute offset on each world axis, in blocks.").defineInRange("maxOffset", 16.0, 0.0, 4096.0);
    public static final ForgeConfigSpec.DoubleValue MIN_SCALE = B.comment("Smallest uniform flag image scale.").defineInRange("minScale", 0.05, 0.001, 1.0);
    public static final ForgeConfigSpec.DoubleValue MAX_SCALE = B.comment("Largest uniform flag image scale.").defineInRange("maxScale", 8.0, 1.0, 1024.0);
    public static final ForgeConfigSpec.DoubleValue MAX_ROTATION = B.comment("Largest absolute yaw/pitch/roll angle in degrees; larger inputs are wrapped into this range.").defineInRange("maxRotationDegrees", 360.0, 1.0, 360.0);
    public static final ForgeConfigSpec.IntValue MAX_UPLOAD_BYTES = B.comment("Largest accepted PNG upload or gallery source file in bytes.").defineInRange("maxImageUploadBytes", 8 * 1024 * 1024, 1024, 64 * 1024 * 1024);
    public static final ForgeConfigSpec.IntValue MAX_IMAGE_DIMENSION = B.comment("Largest accepted decoded PNG width or height.").defineInRange("maxImageDimension", 4096, 16, 8192);
    public static final ForgeConfigSpec.IntValue MAX_IMAGE_PIXELS = B.comment("Largest accepted decoded PNG pixel count.").defineInRange("maxImagePixels", 16 * 1024 * 1024, 256, 64 * 1024 * 1024);
    public static final ForgeConfigSpec.IntValue STORED_IMAGE_DIMENSION = B.comment("Longest edge of canonical PNGs stored on disk and sent to clients; aspect ratio is preserved.").defineInRange("storedImageMaxDimension", 1024, 16, 2048);
    public static final ForgeConfigSpec.IntValue MAX_GALLERY_IMAGES = B.comment("Maximum number of canonical PNGs kept in the server library.").defineInRange("maxGalleryImages", 256, 1, 4096);
    public static final ForgeConfigSpec.DoubleValue MIN_WAVE_AMPLITUDE = B.comment("Smallest accepted flutter amplitude multiplier. Zero freezes the cloth completely flat.").defineInRange("minWaveAmplitude", 0.0, 0.0, 4.0);
    public static final ForgeConfigSpec.DoubleValue MAX_WAVE_AMPLITUDE = B.comment("Largest accepted flutter amplitude multiplier. 1.0 is the original soft wave.").defineInRange("maxWaveAmplitude", 2.0, 0.0, 4.0);
    public static final ForgeConfigSpec SPEC = B.build();

    private FlagConfig() { }

    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC, "yutong_flag/config.toml");
    }
    public static Path libraryDir() { return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("yutong_flag").resolve("gallery"); }
    public static boolean enableControlGui() { return ENABLE_CONTROL_GUI.get(); }
    public static int requiredPermissionLevel() { return REQUIRED_PERMISSION_LEVEL.get(); }
    public static double maxInteractDistance() { return MAX_INTERACT_DISTANCE.get(); }
    public static double maxMoveDistance() { return MAX_MOVE_DISTANCE.get(); }
    public static double maxMoveTime() { return MAX_MOVE_TIME.get(); }
    public static double minMoveTime() { return MIN_MOVE_TIME.get(); }
    public static int maxRequestsPerSecond() { return MAX_REQUESTS_PER_SECOND.get(); }
    public static boolean debugLogging() { return DEBUG_LOGGING.get(); }
    public static double maxOffset() { return MAX_OFFSET.get(); }
    public static double minScale() { return MIN_SCALE.get(); }
    public static double maxScale() { return MAX_SCALE.get(); }
    public static double maxRotation() { return MAX_ROTATION.get(); }
    public static int maxUploadBytes() { return MAX_UPLOAD_BYTES.get(); }
    public static int maxImageDimension() { return MAX_IMAGE_DIMENSION.get(); }
    public static int maxImagePixels() { return MAX_IMAGE_PIXELS.get(); }
    public static int storedImageDimension() { return STORED_IMAGE_DIMENSION.get(); }
    public static int maxGalleryImages() { return MAX_GALLERY_IMAGES.get(); }
    public static double minWaveAmplitude() { return MIN_WAVE_AMPLITUDE.get(); }
    public static double maxWaveAmplitude() { return MAX_WAVE_AMPLITUDE.get(); }
}
