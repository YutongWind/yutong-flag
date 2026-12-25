# Yutong's Flag · 雨桐的旗帜

Minecraft **1.20.1 / Forge** 的极简自定义旗帜模组。当前版本：**0.1.0-r03**，mod id：`yutong_flag`。

完整需求见 [开发要求文档](开发要求文档.md)；实现说明、测试记录和验收核对见 [DEVELOPMENT.md](DEVELOPMENT.md)。

## 功能

- 新增四个可放置方块：旗杆基底 `flag_base`、旗杆顶端 `flag_top`、普通旗杆杆身 `flag_pole`、特殊旗杆杆身 `flag_pole_special`，都有物品、模型、纹理、掉落表和斧挖掘标签。
- 特殊旗杆由下界之星激活：生存消耗 1 个，创造不消耗；激活时同时写入方块实体 NBT、切换 `activated` 方块状态和已激活纹理，不打开 GUI。
- 激活后在旗杆位置 `(x + 0.5, y + 2, z + 0.5)` 生成一个绑定该旗杆的纯红旗帜实体。旗面是固定朝向、宽 1 格、高 1.5 格、向下悬挂的平面，无碰撞、无重力、不可推、不可伤害。
- `/flag move up|down <距离> <时间>`、`/flag stop`、`/flag reset` 使用准星选取目标，只操作服务端，失败时静默返回 0。
- 右键特殊旗杆打开初等控制界面：未激活、无权限或距离过远的玩家只能查看服务端快照；有权限且满足距离的玩家可移动、停止、重置和刷新。客户端不预测、不直接修改实体，每次动作都由服务端校验并回发状态。
- 服务端统一执行器负责权限、距离、目标、激活状态、绑定实体、参数和每玩家限流；支持 8 个可配置项和按需调试日志。
- 特殊旗杆被破坏时移除绑定实体；旗帜被 `/kill` 移除后不会自动重建。

不包含：图片上传、图式库、布料动画、红石、多旗管理、自定义容器 Menu、每 tick 状态推送。

## 安装

1. 安装 Minecraft 1.20.1 与 Forge 47.x（构建和验证使用 **47.4.0**）。
2. 把 [构建产物](build/libs/) 放入客户端和服务端的 `mods/` 目录。当前发行文件是 `yutong-flag-0.1.0-r03.jar`。
3. 启动游戏或专用服务器。需要 Java 17 运行环境。

> 当前仅发布源码工程与构建产物；未在真实客户端中完成视觉/交互手工验收，范围见 [测试记录](DEVELOPMENT.md#测试记录)。

## 使用

| 操作 | 效果 |
| --- | --- |
| 手持下界之星右键未激活特殊旗杆 | 生存消耗 1 个；激活方块并生成绑定旗帜；不打开 GUI |
| 空手或非下界之星右键未激活特殊旗杆 | 只读 GUI，显示“未激活” |
| 右键已激活特殊旗杆 | 不消耗物品、不重复生成、不复活缺失实体；在交互距离内打开 GUI |
| 无权限玩家右键 | 可查看只读状态；操作按钮禁用，伪造请求也由服务端拒绝 |
| `/flag move up 5 10` | 从当前 Y 向上 5 格，历时 10 秒（200 tick） |
| `/flag move down 4.5 15` | 从当前 Y 向下 4.5 格，历时 15 秒 |
| `/flag move up 0 5` | 原地保持 5 秒后停止 |
| `/flag stop` | 立即停在当前 Y，清零速度和剩余 tick |
| `/flag reset` | 立即回到 `defaultY` 并停止 |

- 指令默认需要权限等级 2，玩家必须在交互距离内并用准星指向特殊旗杆（射线最大 20 格）。失败（含非数字参数）不向聊天栏发送模组提示。
- 移动按 tick 推进；最后 1 tick 精确吸附到目标，不越过目标，不改变 X/Z。新移动请求立即覆盖旧目标、速度和剩余 tick。目标高度不设额外世界边界限制，由移动距离和当前高度决定。
- GUI 默认距离输入 `5`、时间输入 `10`；输入框只接受数字和小数点，范围最终由服务端校验。界面不会保存未提交输入。
- 关闭 `enableControlGui` 时，未激活和已激活特殊旗杆右键均不打开 GUI；命令不受影响。

### 配置

Forge 生成 `config/yutong_flag-common.toml`（开发运行时位于 `run/config/`）。支持重载，所有规则以服务端配置为准。

| 键 | 默认值 | 允许范围 | 含义 |
| --- | --- | --- | --- |
| `enableControlGui` | `true` | 布尔 | 是否允许通过右键打开 GUI |
| `requiredPermissionLevel` | `2` | 0–4 | 操作所需 OP 权限等级 |
| `maxInteractDistance` | `8.0` | 0.5–128.0 | 玩家到特殊旗杆的最大交互距离 |
| `maxMoveDistance` | `64.0` | 0.0–1024.0 | 单次移动最大距离（格） |
| `maxMoveTime` | `600.0` | 0.05–3600.0 | 单次移动最大时间（秒） |
| `minMoveTime` | `0.1` | 0.01–600.0 | 单次移动最小时间（秒） |
| `maxRequestsPerSecond` | `5` | 1–100 | 每玩家 1 秒滑动窗口内接受的 GUI 请求数 |
| `debugLogging` | `false` | 布尔 | 输出失败原因、冲突、限流、破坏清理等诊断日志 |

调试日志只包含动作、方块坐标、数量与结果，不包含玩家名称或 UUID。多次绑定冲突时取遍历到的第一个实体并记录数量（开启调试日志时）。

## 开发

要求：**JDK 17**、Gradle Wrapper 8.8、ForgeGradle 6.0.54、官方 Mojmap 1.20.1。本机 PATH 默认 JDK 过新，[gradle.properties](gradle.properties) 已用 `org.gradle.java.home=C:/Program Files/Java/jdk-17` 固定构建 JDK；换机器时按本机 JDK 17 路径调整。首次在线构建需下载 Forge/依赖；依赖缓存后 Windows 可离线构建：

```powershell
.\gradlew.bat logicTest --offline --no-daemon --console=plain
.\gradlew.bat build --offline --no-daemon --console=plain
```

- `logicTest`：不启动 Minecraft，使用随工程提供的 JUnit Platform Console Standalone 1.10.2 运行纯逻辑测试。`check` 已依赖它。
- `build`：编译、处理资源、打包和重混淆。`build/libs` 中旧版本产物保留，不做清理删除；不要用 `clean` 当日常构建。
- `.\gradlew.bat runClient`：开发客户端，用于手工验收 GUI、激活和渲染。
- `.\gradlew.bat runServer --offline --no-daemon --console=plain -PsmokeTicks=200`：开发专用服务器，`smokeTicks>0` 时自动在指定服务端 tick 后停止，便于加载冒烟；`0` 为正常运行。
- `test` 任务被禁用是刻意为之：ForgeGradle 会替换测试运行时依赖，纯逻辑套件改由 `logicTest` 独立运行。

目录结构：

```text
src/main/java/com/yutong/flag/
  YutongFlag.java                 模组入口与注册
  registry/                       四个方块、物品、方块实体、实体类型
  block/                          PoleBlock、SpecialFlagBlock、SpecialFlagBlockEntity
  entity/                         FlagEntity、FlagEntityFactory
  logic/                          纯运动数学、限流、动作/结果/快照合约、FlagService
  command/                        FlagCommand
  network/                        ModNetwork 与三个网络包
  config/                         FlagConfig（COMMON）
  event/                          创造标签、命令/生命周期事件、可选开发冒烟
  client/                         仅客户端的 Screen、实体渲染器、客户端网络处理
src/main/resources/
  META-INF/mods.toml、pack.mcmeta、logo.png
  assets/yutong_flag/             方块状态、模型、纹理、中英文语言
  data/                           掉落表、斧挖掘标签
src/test/java/                     FlagMotion / RequestRateLimiter 测试
libs/test/                         随工程提供的 JUnit 控制台包
tools/generate_assets.py           生成占位纹理与 logo 的脚本（需要 Python + Pillow）
```

美术资源为程序生成的简洁占位风格：四块木色旗杆部件、特殊旗杆的深灰/金色缺口两种状态、纯红旗面。可直接替换同名 PNG 而不改代码。

## 版本

- `0.1.0-r03`：首个完整交付版本；修复 `processResources` 未声明版本输入导致 jar 内 `mods.toml` 复用 r01 元数据的问题，补充实现与测试文档。**请使用此版本或更新版本。**
- `0.1.0-r02`：修复“已激活但绑定实体缺失时误重建旗帜”的中间构建；其 `mods.toml` 仍为 r01，仅作历史产物保留，不用于安装。
- `0.1.0-r01`：首次可构建骨架版本（保留在 `build/libs`，不含 r02 修复）。

版本遵循 `a.b.c-rNN`，每次调修递增 `rNN` 并同步本文件、[DEVELOPMENT.md](DEVELOPMENT.md) 与 Gradle 版本。
