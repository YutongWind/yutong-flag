package com.yutong.flag.config;

import com.yutong.flag.logic.FlagRenderDistance;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

import java.nio.file.Path;

/** Reloadable server/common settings, including the render budget synchronised to each client. */
public final class FlagConfig {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue ENABLE_CONTROL_GUI = B.comment("是否允许打开控制界面。").define("enableControlGui", true);
    public static final ForgeConfigSpec.IntValue REQUIRED_PERMISSION_LEVEL = B.comment("上传新图片到服务端和执行 /flag 指令所需的基础权限等级（原版 OP 等级）。").defineInRange("requiredPermissionLevel", 2, 0, 4);
    public static final ForgeConfigSpec.DoubleValue MAX_INTERACT_DISTANCE = B.comment("操作本地核心时的最大交互距离（格）。").defineInRange("maxInteractDistance", 8.0, 0.5, 128.0);
    public static final ForgeConfigSpec.IntValue MAX_RENDER_DISTANCE = B.comment("独立远景通道的旗帜最大绘制距离（格，从相机到旗杆上的旗面起点）。默认 72，范围 0～1024；超出不生成旗布也不请求贴图，设为 0 关闭独立远景通道。联机时以服务端配置为准，玩家登录及服务端重载配置时下发给所有客户端；客户端本地文件仅作离线回退。近距正常实体渲染由原版控制，不受此项限制。").defineInRange("maxRenderDistance", 72, 0, FlagRenderDistance.MAX_RENDER_DISTANCE);
    public static final ForgeConfigSpec.DoubleValue MAX_MOVE_DISTANCE = B.comment("单次移动请求允许的最大距离（格）。").defineInRange("maxMoveDistance", 64.0, 0.0, 1024.0);
    public static final ForgeConfigSpec.DoubleValue MAX_MOVE_TIME = B.comment("单次移动允许的最大持续时间（秒）。").defineInRange("maxMoveTime", 600.0, 0.05, 3600.0);
    public static final ForgeConfigSpec.DoubleValue MIN_MOVE_TIME = B.comment("单次移动允许的最短持续时间（秒）。").defineInRange("minMoveTime", 0.1, 0.01, 600.0);
    public static final ForgeConfigSpec.IntValue MAX_REQUESTS_PER_SECOND = B.comment("每名玩家每秒允许发送的最大控制请求数。").defineInRange("maxRequestsPerSecond", 5, 1, 100);
    public static final ForgeConfigSpec.BooleanValue DEBUG_LOGGING = B.comment("记录被拒绝的请求，便于排查问题。").define("debugLogging", false);
    public static final ForgeConfigSpec.BooleanValue PERFORMANCE_PROBE = B.comment("性能诊断探针，默认关闭。客户端和服务端分别读取各自配置文件中的此项；开启后每约 5 秒向日志输出以 yutong-flag-probe 为记录器标识的汇总（帧间隔/服务端 tick、旗布提交耗时、远景与近景数量、LOD、收发包与图片处理）。只用于复现卡顿时取证，不改变渲染或同步逻辑。")
            .define("enablePerformanceProbe", false);

    public static final ForgeConfigSpec.DoubleValue MAX_OFFSET = B.comment("每个世界坐标轴允许的最大绝对偏移量（格）。").defineInRange("maxOffset", 16.0, 0.0, 4096.0);
    public static final ForgeConfigSpec.DoubleValue MIN_SCALE = B.comment("旗面允许的最小等比缩放倍数。").defineInRange("minScale", 0.05, 0.001, 1.0);
    public static final ForgeConfigSpec.DoubleValue MAX_SCALE = B.comment("旗面允许的最大等比缩放倍数。").defineInRange("maxScale", 8.0, 1.0, 1024.0);
    public static final ForgeConfigSpec.DoubleValue MAX_ROTATION = B.comment("偏航、俯仰、翻滚角允许的最大绝对角度（度）；更大的输入会折算到该范围内。").defineInRange("maxRotationDegrees", 360.0, 1.0, 360.0);
    public static final ForgeConfigSpec.IntValue MAX_UPLOAD_BYTES = B.comment("允许接收的 PNG 上传文件或图库源文件的最大字节数。").defineInRange("maxImageUploadBytes", 8 * 1024 * 1024, 1024, 64 * 1024 * 1024);
    public static final ForgeConfigSpec.IntValue MAX_IMAGE_DIMENSION = B.comment("允许解码的 PNG 最大宽度或高度（像素）。").defineInRange("maxImageDimension", 4096, 16, 8192);
    public static final ForgeConfigSpec.IntValue MAX_IMAGE_PIXELS = B.comment("允许解码的 PNG 最大总像素数。").defineInRange("maxImagePixels", 16 * 1024 * 1024, 256, 64 * 1024 * 1024);
    public static final ForgeConfigSpec.IntValue STORED_IMAGE_DIMENSION = B.comment("服务端保存及发送给客户端的规范 PNG 的最长边（像素）；会保持原图宽高比。").defineInRange("storedImageMaxDimension", 1024, 16, 2048);
    public static final ForgeConfigSpec.IntValue MAX_GALLERY_IMAGES = B.comment("服务端图库最多保留的规范 PNG 数量。").defineInRange("maxGalleryImages", 256, 1, 4096);
    public static final ForgeConfigSpec.DoubleValue MIN_WAVE_AMPLITUDE = B.comment("允许提交的最小飘扬幅度倍数；设为 0 时旗面完全静止、保持平整。").defineInRange("minWaveAmplitude", 0.0, 0.0, 4.0);
    public static final ForgeConfigSpec.DoubleValue MAX_WAVE_AMPLITUDE = B.comment("允许提交的最大飘扬幅度倍数；1.0 为原有的柔和波浪。").defineInRange("maxWaveAmplitude", 2.0, 0.0, 4.0);
    public static final ForgeConfigSpec SPEC = B.build();

    private FlagConfig() { }

    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC, "yutong_flag/config.toml");
    }
    public static Path libraryDir() { return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("yutong_flag").resolve("gallery"); }
    public static boolean enableControlGui() { return ENABLE_CONTROL_GUI.get(); }
    public static int requiredPermissionLevel() { return REQUIRED_PERMISSION_LEVEL.get(); }
    public static double maxInteractDistance() { return MAX_INTERACT_DISTANCE.get(); }
    public static int maxRenderDistance() { return MAX_RENDER_DISTANCE.get(); }
    public static double maxMoveDistance() { return MAX_MOVE_DISTANCE.get(); }
    public static double maxMoveTime() { return MAX_MOVE_TIME.get(); }
    public static double minMoveTime() { return MIN_MOVE_TIME.get(); }
    public static int maxRequestsPerSecond() { return MAX_REQUESTS_PER_SECOND.get(); }
    public static boolean debugLogging() { return DEBUG_LOGGING.get(); }
    public static boolean performanceProbeEnabled() { return PERFORMANCE_PROBE.get(); }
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
