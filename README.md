<a id="top-zh"></a>

# Yutong's Flag · 雨桐的旗帜

A Minecraft Forge mod for building, customizing, and automating flags.

一个用于搭建、定制和自动化控制旗帜的 Minecraft Forge 模组。

**中文** · [English](#english)

## 主要功能

- **放下核心就是一面旗**：只需放下“旗帜核心”（`flag_pole_special`）就会生成旗面，不需要下界之星、激活仪式或配套装饰。底座、普通杆身和顶饰是纯装饰，可自由摆放或拆除。
- **PNG 旗面**：支持透明背景，保留原图宽高比；可调整三轴偏移、缩放、绕杆旋转、左右/上下镜像和迎风飘扬幅度。
- **两套控制入口**：核心控制台与可绑定的远程控制盘共享权威状态，已提交的更改实时同步；未提交的输入保留为各自草稿。
- **平滑升降和红石自动化**：旗面按距离和时间匀速移动，可为上升沿、下降沿分别设定向上、向下或停止。
- **本地选图更顺手**：在 Windows / macOS 通过原生文件对话框一次选择多张 PNG；本地会话图库与服务端图库分开。

## 版本要求

| 项目 | 要求 |
| --- | --- |
| Minecraft | **1.20.1** |
| Forge | **47.4.0**（模组声明支持 `[47,)`） |
| Java | **17** |
| 安装位置 | 客户端与服务端都要安装同一版本 |

当前版本：`1.0.0-beta-r32`，模组 ID `yutong_flag`，网络协议 `14`。这是在从 r21 分出的原版渲染分支上补回匀速显示采样的版本：r31 恢复了绑定坐标同步与旗面显示，r32 修复多人游戏中移动距离或时间不能整除时，旗面只随稀疏、量化的位置包走动而产生的停顿。客户端现在根据服务端已同步的移动计划逐帧等速采样，服务端权威位置、核心独立生命周期、单旗去重与底座红石输入不变；不包含自定义远距旗面绘制、距离/LOD 或性能探针。**客户端与服务端请同时使用 r32**；协议号虽仍为 `14`，r31 客户端不会执行新的连续采样。不要与 r30、r21 或 r22–r29 混用。升级前请备份世界和 `config/yutong_flag/`；无需重建已有旗帜。

## 安装与构建

1. 把模组的 `yutong-flag-<版本>.jar` 放入客户端和服务端的 `mods/` 目录，并移除其他版本的 `yutong-flag` jar。
2. 启动专用服务器需同意 Minecraft EULA。仓库不提交二进制成品，可在本地构建；成品输出到 `build/libs/`。

```powershell
# Windows，需要 JDK 17
.\gradlew.bat build
```

```bash
# macOS / Linux，需要 JDK 17
./gradlew build
```

开发细节、测试范围和逐版记录见 [DEVELOPMENT.md](DEVELOPMENT.md)。本 README 描述 `1.0.0-beta-r32` 源码；如本地构建历史版本，请以对应版本标签的文档为准。

## 快速上手

直接把**旗帜核心**放在地上即可。旗面默认宽 1 格、高 1.5 格，从核心挂点向下悬挂；核心的放置朝向决定旗面展开方向。方块和物品均可从“雨桐的旗帜”创造页签取得。

- **装饰不是系统零件**：旗杆基底（`flag_base`）、普通旗杆杆身（`flag_pole`）和旗杆顶饰（`flag_top`）可以拼成一座塔，也可以任意省略、摆放或拆除；它们不负责激活、维持、红石或清理系统。只有“旗帜核心”及其独立绑定的旗面属于系统。
- **放下即生效**：核心放置、加载或由旧记录恢复时，会自动建立/恢复自己的系统标识和唯一旗面；重复的绑定视觉会被清理，一座核心只绘制一面布和一套阴影。
- **拆除核心**：会结束该核心的系统，停止并移除其绑定旗面，释放名称和路由并清理该核心的规则。之后在同一坐标重新放置的是新系统，不会继承被拆核心的外观或绑定；旧控制盘也不会转而控制新系统。装饰块的拆装不会触发这些操作。

## 指令

所有 `/flag` 指令都需要 OP（默认权限等级 `2`，由 `requiredPermissionLevel` 配置）。目标可用准星指向对应旗杆，或用唯一的名称指定；名称不区分英文大小写，允许中文、英文、数字、`_`、`-`，最长 32 个字符。远程名称操作不要求同维度或附近，但目标区块必须已加载，不强制加载区块。移动和多数控制失败时静默返回，不向聊天栏发送模组提示。

| 指令 | 用途 |
| --- | --- |
| `/flag move up <距离> <时间>` / `down` | 让准星指向的旗面向上 / 下匀速移动 |
| `/flag move <名称> up <距离> <时间>` / `down` | 按名称远程移动 |
| `/flag stop [名称]` | 停在当前位置 |
| `/flag reset [名称]` | 回到默认高度并停止，保留图片和外观 |
| `/flag rename <新名称>` | 重命名准星指向的系统 |
| `/flag rename <旧名称> <新名称>` | 按名称重命名 |
| `/flag style <名称> <dx> <dy> <dz> <scale> <yaw> <pitch> <roll>` | 设置世界轴偏移（格）、等比缩放和旋转（度） |
| `/flag wave <名称> <0..2>` | 只调整迎风飘扬幅度，保留图片、姿态和运动状态 |
| `/flag symmetry <名称> <none\|horizontal\|vertical\|both>` | 设置贴图左右 / 上下镜像 |
| `/flag image <名称> <图片ID\|源名称\|clear>` | 应用图库图片、从本机源导入并应用，或清除图片 |
| `/flag gallery <源名称> [名称]` | 将图库目录里的 PNG 导入并应用到指定旗帜或准星目标 |

- **移动**按服务端 tick 匀速推进，默认单次上限 64 格、时间 0.1～600 秒；新移动覆盖旧目标。
- **姿态**旋转、缩放和镜像都以杆上挂点为枢轴；偏移沿世界 X/Y/Z 轴。默认偏移上限 16 格、缩放 0.05～8 倍。
- **飘扬幅度**默认范围 0～2：`0` 静止、`0.5` 微风、`1` 标准、`2` 强风；命令可填写范围内的任意数值。

## 图形界面与控制盘

右键**旗帜核心本身**打开核心控制台；手持远程控制盘右键（按使用键）打开该盘绑定的控制台。只有直接点中核心时才能绑定或执行核心操作，底座、普通杆身和顶饰不充当控制入口。GUI 中的普通控制不需要 OP，**只有上传新 PNG 到服务端和 `/flag` 指令需要 OP**。非 OP 可选择并预览本地图片，但上传按钮不可用；应用服务端已有图片、清图、姿态、运动和红石控制不受影响。

- **移动与姿态**：填写距离、时间与方向后提交；姿态、镜像和滑块值先保存在当前客户端草稿里，点相应应用按钮才提交，成功后同步到核心、控制盘和其他查看者。关闭再打开或刷新只读状态不会用服务端旧值覆盖未提交的草稿。
- **添加本地 PNG**：点击右侧“添加本地 PNG…”，在系统文件对话框多选图片。只选择不会上传；点“上传并应用”才以 16 KiB 分块上传并显示进度。服务端校验权限、图片、姿态范围等全部通过后，才一次性应用图片与点击上传时捕获的姿态。失败保留候选供重试，不替换当前生效的旗面。PNG 要求真实有效、源文件默认不超过 8 MiB、宽高及总像素符合配置限制。若图片请求暂时未完成，客户端会保留重试机会，并在重新登录时清理上一会话的待处理请求。
- **两个图库不要混淆**：本地图库只在当前客户端会话保存所选文件的路径与内存预览，按所选顺序轮换，不复制文件、不上传，也不写入服务端目录；重启客户端或下线后清空。“服务端图库”只列出经校验、规范化后按内容 SHA-256 命名的图片，应用时连同当前草稿姿态一起提交。
- **清除图片**：丢弃本地暂存预览并退出本地预览，但保留本地图库中的路径，不删除电脑上的文件；如果当前旗面已有服务端图片，会同时清除服务端图片并保留外观变换。
- **远程控制盘**：在创造页签取得，每件可独立绑定一座系统。手持控制盘 Shift＋右键**旗帜核心本身**即可绑定，或在界面底部填写已有系统名称。控制盘绑定的是系统 UUID，改名后仍然跟随；核心被拆后不会转而控制同坐标的新系统。
- **红石规则页**：每座核心的上升沿、下降沿可独立设为无动作、向上、向下或停止，移动动作可设置距离和时间。核心读取自身六邻的普通/直接信号；只有紧贴核心正下方的是旗杆基底时，底座才额外贡献输入：底座自身六邻以及底座正下方方块朝上的普通/直接信号。两处各取最大值，再合并为一份信号，只经过一次零/非零边沿判定，不会因重复读取触发两次。持续供电不会重复触发，读档或区块重载只记录基线。普通杆身和顶饰即使通电也不参与；底座不在核心正下方时只是装饰。规则保存到核心 NBT，不依赖主界面的“应用”按钮。改变输入（包括拆下有信号的底座）可能改变电平并产生相应边沿。

## 配置与图库位置

配置与图片目录位于 `config/yutong_flag/`；服务端配置为准。从 r17 起，Forge 生成的 19 项配置说明为中文（自动生成的 `#Range` 范围标签仍为英文）。本分支没有渲染距离、远景开关、LOD 或性能探针配置项。已有 `config.toml` 可保留旧英文注释；如需中文，先备份自定义值、删除旧文件重新生成，再恢复自定义值。完整配置表见 [DEVELOPMENT.md](DEVELOPMENT.md)。

```text
config/yutong_flag/
  config.toml            主配置；常用项包括 OP 等级、交互距离、移动限制、PNG 限制、图库容量
  gallery/
    <源名称>.png         管理员放入的本机导入源，导入后保留
    <sha256>.png         校验并规范化后的服务端图库缓存，供客户端选择和上传使用
```

- **管理员本机导入**：将合法命名的 PNG 放进 `gallery/`，由 OP 玩家在游戏内执行 `/flag gallery <源名称> [名称]`，专用服务器控制台不能直接执行这个本机导入。导入时保留原文件，另存最长边不超过 1024 像素的规范化哈希副本；两者字节可能不同，所以目录里出现两个文件是正常现象。服务端图库只显示规范哈希图片，客户端本地选图不会向这个目录复制文件。
- 服务端最多保留 256 张规范图片；清除旗面或移出本地图库不会删除服务端缓存或管理员源文件。可随时删除自己确认不再需要的源文件，但建议先备份整个目录。
- 客户端本地选图不会把任意本机路径、URL 或非 PNG 文件交给服务器应用；在单人或局域网中，各玩家仍以自己的客户端图库选择为准。

## 渲染、兼容性与注意事项

- 仅面向 **Forge 1.20.1**；不要安装到 Fabric、NeoForge 或其他 Minecraft 版本。
- **随原版实体管线绘制**：旗面是普通追踪的 `FlagEntity`，其形状、透明裁切、柔波与阴影由实体渲染器在游戏调用它时绘制。r31 通过实体的 `OPTIONAL_BLOCK_POS` 同步数据发送绑定坐标，客户端用它识别该核心的唯一旗面；该显示绑定不再依赖仅在服务端保存的字段或 NBT。服务端实体追踪范围和客户端实体距离/视锥判断沿用 Minecraft/Forge 的原版逻辑，不重写投影或雾、不额外补画未追踪的旗面，也不会为远处旗帜强制加载区块。旗面仍保留随外观变化的保守视锥包围盒，避免大图或偏移旗面在视野边缘被错误剔除。
- **移动的布面逐帧等速**：r32 在客户端观察到新的移动版本时，以当前高度为起点，依据服务端同步的起点、终点、总时长与单调时钟逐帧采样，直至到达、停止、复位或新计划到来。中途加入时会扣除已走的时间，只走剩余部分。运行中冻结或跳变的位置包不再驱动布面速度；服务端仍逐 tick 等距推进真实位置并最终负责落点，没有新增逐帧数据包。这个连续采样只作用于旗布显示，原版阴影仍按原版实体坐标绘制；外观变换、柔波与唯一所有者规则不变。
- **光影与其他模组**：本模组使用非透明 alpha 裁切类型并提供实体阴影；光影或其他渲染模组是否、如何绘制旗面与阴影取决于它们自己的兼容处理。本分支没有针对 Distant Horizons、Embeddium、Oculus 等模组的专用远距通道；其可见范围仍由原版实体追踪、客户端设置及这些模组的行为共同决定。
- 每面旗的持久化状态属于核心方块实体；绑定的控制盘、图片、姿态、运动状态与红石规则都会随存档保存。区块未加载时不会强制加载或误删系统的持久化记录；核心加载时按现有记录恢复，缺失记录的旧核心会按新核心规则建立系统。拆掉核心是明确的结束操作，不能依赖装饰块保留旗面。升级或测试前请备份世界。
- 当前构建与自动测试结果、各版本功能与实机验证边界以 [DEVELOPMENT.md](DEVELOPMENT.md) 为准。遇到问题前先备份世界与配置；模组按“现状”提供，不对数据丢失或与其他模组/光影的兼容性作保证。

## 反馈渠道

请通过 **GitHub Issues** 反馈：[YutongWind/yutong-flag Issues](https://github.com/YutongWind/yutong-flag/issues)。

游戏内 Forge 模组列表中的项目页面和问题反馈入口也会指向同一个 GitHub 仓库；它们只打开网页，不会在后台上传数据。

提交问题时请尽量附上：模组版本与文件名、Minecraft／Forge／Java 版本、是否单人还是专用服务器、复现步骤和预期结果、相关截图，以及客户端与服务端的 `latest.log` 或崩溃报告。请勿公开访问令牌、隐私信息或未经处理的大型存档。

## 许可

本项目采用[《雨桐的旗帜个人使用许可 1.0》](LICENSE)。这是**有限、可撤销的专有许可，不是开源许可证**：仅允许在个人单人环境中使用作者正式发布的未修改版本。商业使用、修改或制作衍生作品、多人／租用／托管服务器部署及其他超出许可的用途，均须事先取得作者明确授权。软件按“现状”提供；请在使用或分发前阅读完整的中英文许可文本。

<a id="english"></a>

## English

[中文](#top-zh) · **English**

Yutong's Flag is a Minecraft Forge mod for building, customizing, and automating flags with PNG artwork, synchronized control consoles, and redstone rules.

### Features

- **One core is one flag**: placing a Flag Core (`flag_pole_special`) creates its cloth immediately. No Nether Star, activation ritual, or supporting decorations are required. The base, ordinary pole extensions, and finial are purely decorative and may be placed or removed freely.
- **Custom PNG artwork** with transparency preserved and aspect ratio maintained. Adjust offsets, scale, rotation around the pole, horizontal/vertical UV mirroring, and wind-blown wave strength.
- **Two synchronized consoles**: the core console and a bindable remote control panel edit the same committed state. Unsubmitted edits remain local to each open console.
- **Smooth movement and redstone automation**: move uniformly by distance and time; configure separate rising-edge and falling-edge actions.
- **Safer image picking**: select multiple PNG files with native file dialogs on Windows and macOS. The local session gallery and the server gallery are separate.

### Requirements and installation

| Component | Requirement |
| --- | --- |
| Minecraft | **1.20.1** |
| Forge | **47.4.0** (mod declares `[47,)`) |
| Java | **17** |
| Installation | Install the **same version on both client and server** |

Current version: `1.0.0-beta-r32`, mod ID `yutong_flag`, network protocol `14`. This is the vanilla-rendering branch forked from r21 with continuous movement display restored. r31 made the bound core position visible to the client again; r32 fixes stuttering when multiplayer movement distance or duration is not evenly divisible by the sparse, quantized position-packet cadence. The client now samples the synchronized server move plan every rendered frame, while the authoritative server position, independent core lifecycle, single-cloth deduplication, and linked base redstone input stay unchanged. This branch does **not** include custom distant cloth rendering, distance limits/LOD, or performance probes. Use r32 on both client and server; although protocol `14` is unchanged, an r31 client does not run the new sampler. Do not mix it with r30, r21, or r22–r29. Back up your world and `config/yutong_flag/` before upgrading; existing flags do not need to be rebuilt.

Place the mod JAR in the `mods/` directory on both sides and remove other `yutong-flag` versions. Dedicated servers must accept the Minecraft EULA. Binary artifacts are not committed to this repository. Build locally with JDK 17 using `./gradlew build` (macOS/Linux) or `.\gradlew.bat build` (Windows); the artifact is written to `build/libs/`. This README describes the `1.0.0-beta-r32` source. See [DEVELOPMENT.md](DEVELOPMENT.md) for development records; when building a historical version, use documentation from that version's tag.

### Quick start

Place a **Flag Core** in the world. The default cloth is 1 block wide and 1.5 blocks tall, hanging downward from the core's attachment point; the core's placement direction determines which way it unfolds. Parts are available in the “Yutong's Flag” creative tab.

- **Decorations are not system parts**: the flagpole base (`flag_base`), ordinary pole extensions (`flag_pole`), and finial (`flag_top`) may form a tower or be omitted, placed, or removed independently. They never activate, sustain, power, or clean up a system. Only the Flag Core and its independently bound cloth belong to the system.
- **Placing the core enables it**: placement, loading, or recovery from an existing record automatically establishes or restores its system identity and unique cloth. Duplicate bound visuals are cleaned up; one core draws only one cloth and one shadow.
- **Breaking the core**: ends that core's system, stops and removes its bound cloth, releases its name and directory route, and clears that core's rules. A new core placed at the same position is a new system and does not inherit the old appearance or bindings; an old control panel will not switch to it. Breaking or placing decorations does not perform these actions.

### Commands

All `/flag` commands require OP (default permission level `2`, configurable via `requiredPermissionLevel`). Targets are selected by crosshair or by a unique name. Names are case-insensitive for English letters, allow Unicode letters, digits, `_` and `-`, and are at most 32 characters long. Named controls work remotely across dimensions without proximity checks, but the target chunk must be loaded; chunks are never force-loaded. Most failures return silently without a chat message.

| Command | Purpose |
| --- | --- |
| `/flag move up <distance> <time>` / `down` | Move the viewed flag up/down uniformly |
| `/flag move <name> up <distance> <time>` / `down` | Move a remotely named flag |
| `/flag stop [name]` | Stop at the current position |
| `/flag reset [name]` | Return to default height and stop, preserving artwork and appearance |
| `/flag rename <newName>` | Rename the viewed system |
| `/flag rename <oldName> <newName>` | Rename by name |
| `/flag style <name> <dx> <dy> <dz> <scale> <yaw> <pitch> <roll>` | Set world-axis offsets (blocks), uniform scale, and rotation (degrees) |
| `/flag wave <name> <0..2>` | Change only wind-blown wave strength, preserving artwork, pose, and motion |
| `/flag symmetry <name> <none\|horizontal\|vertical\|both>` | Set horizontal/vertical UV mirroring |
| `/flag image <name> <imageId\|sourceName\|clear>` | Apply a gallery image, import and apply a local source, or clear artwork |
| `/flag gallery <sourceName> [name]` | Import a PNG from the gallery directory and apply it to a named or viewed flag |

Movement advances uniformly on server ticks; defaults are at most 64 blocks and 0.1–600 seconds. A new move replaces the old target. Rotation, scale, and mirroring pivot at the pole's attachment point; offsets use world axes. Default offsets are limited to 16 blocks and scale to 0.05–8. Wind strength defaults to 0–2: `0` still, `0.5` light breeze, `1` standard, `2` strong; commands accept any finite value in the configured range.

### GUI and remote control panel

Right-click the **Flag Core itself** to open its console, or use a remote control panel to open the console bound to that item. Only a direct hit on a core can bind or perform core actions; the base, ordinary pole extensions, and finial are not control points. Ordinary GUI controls do not require OP. **Only uploading new PNGs to the server and `/flag` commands require OP.** Non-OP players may choose and preview local images, but cannot upload; applying existing server images, clearing artwork, editing pose or motion, and configuring redstone remain available.

- **Pose and movement**: draft values stay on the client until the corresponding apply button commits them. Successful changes synchronize to the core, bound panel, and other viewers. Reopening or receiving a read-only refresh does not overwrite unsubmitted drafts with older server values.
- **Adding local PNGs**: click “Add local PNGs…” and select one or more files with the native dialog. Selecting a file sends nothing. Clicking “Upload and apply” sends it in 16 KiB chunks with progress. The server applies the image and the pose captured at click time together only after validating permission, image, and full pose limits. Failure keeps the candidate for retry without replacing the active flag. Images must be valid PNGs; defaults limit the source to 8 MiB and enforce dimension and pixel limits. If an image request temporarily cannot complete, the client keeps a retry opportunity; logging in again clears pending requests from the previous session.
- **Two separate galleries**: the local gallery stores only paths and in-memory previews for the current client session, in selection order. It does not copy files, upload them, or write into the server directory, and clears after a client restart or disconnect. The server gallery exposes only validated, normalized images named by content SHA-256; applying one also submits the current pose draft.
- **Clearing artwork**: discards the local staged preview and leaves the local gallery list, original files, and server gallery files untouched. If a server image is active, it also clears that image while preserving pose transforms.
- **Remote panel**: obtain it from the creative tab; each item can bind independently to one system. Shift-right-click the **Flag Core itself**, or enter an existing system name at the bottom of its console. Binding stores the system UUID, so renaming keeps the link; if the old core is broken, the panel will not control a new system at the same coordinates.
- **Redstone Rules page**: each core has independent rising-edge and falling-edge actions: none, up, down, or stop. Movement actions have distance and time settings. The core reads ordinary/direct signals on its own six neighboring faces. Only when the block directly below the core is the flagpole base does that base contribute additional input: its own six neighbors and the upward-facing ordinary/direct signal from the block directly below the base. Each source is reduced to its maximum; both are then merged into one signal and pass through one zero/nonzero edge detector, so overlapping inputs cannot retrigger an edge. Sustained power does not retrigger, and loading/reloading records only a baseline. Ordinary pole extensions and the finial never participate, even when powered; a base not directly underneath the core is only a decoration. Rules persist in core NBT immediately. Changing an input, including breaking a powered base, can change the level and cause the corresponding edge.

### Rendering, configuration, galleries, and compatibility

**Follow vanilla entity rendering.** The cloth is a normally tracked `FlagEntity`; its shape, alpha-cutout material, soft wave, and shadow are drawn by the entity renderer when the game calls it. r31 sends the bound position with the entity's `OPTIONAL_BLOCK_POS` synchronized data, which the client uses to select that core's single cloth; visibility no longer depends on server-only fields or NBT. Server entity tracking, client entity distance checks, and frustum culling follow Minecraft/Forge; the mod does not rewrite projection or fog, draw untracked flags, or force-load distant chunks. A conservative culling box still follows the flag's appearance so large or offset cloths are not incorrectly rejected at the edge of the view. Shader packs and other rendering mods decide how they handle the cutout mesh and its shadow. This branch has no dedicated distant channel for Distant Horizons, Embeddium, Oculus, or similar mods; visibility remains governed by vanilla tracking, client settings, and those mods' own behavior.

**Frame-smooth movement.** r32 anchors each newly observed move revision to the cloth's current height and samples the synchronized start, target, and duration against a monotonic clock until arrival, stop, reset, or a new plan. A late observer keeps only the estimated remaining fractional duration. Frozen or jumping position packets do not drive the cloth's velocity while that revision runs; the server still advances the real position every tick at an equal share and owns the final landing point, with no new per-frame packets. This continuous sampling applies to cloth display only. Vanilla shadow dispatch still follows the vanilla entity position, and appearance transforms, wind, and the single-owner guard are unchanged.

Files live under `config/yutong_flag/`; the server configuration is authoritative. In r17 the 19 generated Forge configuration comments are Chinese; automatically generated `#Range` labels remain English. This branch adds no render-distance, distant-render switch, LOD, or performance-probe options. To regenerate comments, back up custom values, delete the old `config.toml`, let Forge regenerate it, then restore your values. `gallery/` holds optional administrator-provided `<source>.png` files and normalized `<sha256>.png` server cache files. An OP player imports a source in-game with `/flag gallery <source> [name]`; a dedicated server console cannot perform this local import. The source is retained while a normalized copy is separately stored, so seeing both files is expected. The local client gallery never copies into this directory. Default server cache capacity is 256 images; clearing flags or removing local entries never deletes server files.

The mod targets **Forge 1.20.1** only, not Fabric, NeoForge, or other Minecraft versions. Persistent system state belongs to the core block entity and survives chunk unloads without force-loading. On load, a core with an existing record restores it; an old core without a record is established as a new system. Breaking a core deliberately ends it, so decorations cannot be relied on to preserve the flag. Back up worlds before upgrades or tests. Whether a shader pack handles the cutout mesh correctly in its shadow pass depends on the pack; the mod retains non-translucent alpha-cutout rendering and normal entity shadows. See [DEVELOPMENT.md](DEVELOPMENT.md) for test coverage and per-release verification boundaries. This is **not** an open-source license: see below.

### Feedback

Report issues via **[GitHub Issues](https://github.com/YutongWind/yutong-flag/issues)**. The project page and issue-reporting button in the in-game Forge mod list also open this GitHub repository; they only open web pages and do not upload data in the background. Please include the mod version and JAR name, Minecraft/Forge/Java versions, single-player or dedicated-server setup, reproduction steps, expected versus actual behavior, screenshots if relevant, and client/server `latest.log` or crash reports. Never post access tokens, private information, or large unredacted worlds.

### License

[Yutong's Flag Proprietary Personal Use License 1.0](LICENSE) — the Chinese text and its English translation are included. This is a **limited, revocable proprietary license, not an open-source license**. It permits only installation and use of officially released, unmodified builds for personal study, entertainment, and testing in a personal single-player environment. Commercial use, modification, derivative works, and multiplayer, rented, hosted, or network provision to others require prior express authorization from the author. The work is provided “as is”; read the full bilingual text before use or distribution.
