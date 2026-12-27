<a id="top-zh"></a>

# Yutong's Flag · 雨桐的旗帜

A Minecraft Forge mod for building, customizing, and automating flags.

一个用于搭建、定制和自动化控制旗帜的 Minecraft Forge 模组。

**中文** · [English](#english)

## 主要功能

- **核心即系统**：旗帜核心 `flag_pole_special` 只要放下就自动建立系统并生成旗面，无需搭齐结构、下界之星或激活步骤；底座、普通杆身和顶饰不决定系统存亡。直接紧贴核心正下方的底座还可作为额外红石输入，其余装饰不参与控制。
- **PNG 旗面**：支持透明背景，保留原图宽高比；可调整三轴偏移、缩放、绕杆旋转、左右/上下镜像和迎风飘扬幅度。
- **两套控制入口**：核心控制台与可绑定的远程控制盘共享权威状态，已提交的更改实时同步；未提交的输入保留为各自草稿。
- **平滑升降和红石自动化**：旗面按距离和时间匀速移动，可为上升沿、下降沿分别设定向上、向下或停止。
- **本地选图更顺手**：在 Windows / macOS 通过原生文件对话框一次选择多张 PNG；本地会话图库与服务端图库分开。
- **远处也能看见旗面，但有距离上限**：对尚未被普通实体跟踪的旗帜，客户端只在生效的远景绘制半径内补画旗布和微风动画，可越过默认雾距和远裁剪面；超出半径不生成旗布，也不会为它请求纹理。`maxRenderDistance` 默认 **72 格**（可配置 0～1024，0 关闭独立远景通道）。r27 起联机由服务端下发该值，登录和配置重载时生效；远处的飘扬动画会随距离降低网格密度。
- **升降时也只有一个旗面**：每座核心只有一个有效旗面，近距离实体与远距绘制不会同时显示；升级时会清理旧存档里重复绑定的旗面。

## 版本要求

| 项目 | 要求 |
| --- | --- |
| Minecraft | **1.20.1** |
| Forge | **47.4.0**（模组声明支持 `[47,)`） |
| Java | **17** |
| 安装位置 | 客户端与服务端都要安装同一版本 |

当前版本：`0.1.0-r29`，模组 ID `yutong_flag`。网络协议为 `12`，**客户端与服务端必须同时更新**，不要与旧协议版本混用。r28 增加默认关闭的客户端/服务端性能探针，用于定位联机卡顿；**r29 修复 r28 客户端开启探针后首次输出摘要时的日志格式崩溃**，不改变渲染、动画、距离或同步行为。升级前请备份世界和 `config/yutong_flag/`。

## 安装与构建

1. 把模组的 `yutong-flag-<版本>.jar` 放入客户端和服务端的 `mods/` 目录，并移除旧的 `yutong-flag` jar。
2. 启动专用服务器需同意 Minecraft EULA。仓库不提交二进制成品，可在本地构建；成品输出到 `build/libs/`。

```powershell
# Windows，需要 JDK 17
.\gradlew.bat build
```

```bash
# macOS / Linux，需要 JDK 17
./gradlew build
```

开发细节、测试范围和逐版记录见 [DEVELOPMENT.md](DEVELOPMENT.md)。本 README 描述 `0.1.0-r29` 源码；如本地构建历史版本，请以对应版本标签的文档为准。

## 快速上手

单独放下**旗帜核心 `flag_pole_special`**，系统就立即建立，不需要下界之星或激活。旗面默认宽 1 格、高 1.5 格，位于核心上方两格处并向下悬挂；核心的放置朝向决定旗面展开方向。底座 `flag_base`、普通杆身 `flag_pole` 和顶饰 `flag_top` 不参与创建、绑定或系统存亡判定。只有**底座方块紧贴在核心正下方**时，它才额外接收红石并联动该核心；杆身、顶饰及不在该位置的底座不参与红石。

右键核心打开控制台，不消耗手持物品。**只有拆除核心本身**才会清理这座系统的绑定、旗面、红石规则和图库引用；拆除或更换装饰方块不会删除或停用系统，但移走正在供能的联动底座会撤销它贡献的红石输入，核心若因此失去全部电能，可按下降沿规则动作。旧存档里仍保留在核心 NBT 中的系统会自动恢复为可用状态，原先只有特殊杆、没有合法记录的旧核心也会就地建立新系统；已被旧版破坏并清除的记录无法找回。方块和物品均可从“雨桐的旗帜”创造页签取得。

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

右键旗帜核心打开控制台；右键绑定后的远程控制盘打开同一套界面。GUI 中的普通控制不需要 OP，**只有上传新 PNG 到服务端和 `/flag` 指令需要 OP**。非 OP 可选择并预览本地图片，但上传按钮不可用；应用服务端已有图片、清图、姿态、运动和红石控制不受影响。

- **移动与姿态**：填写距离、时间与方向后提交；姿态、镜像和滑块值先保存在当前客户端草稿里，点相应应用按钮才提交，成功后同步到核心、控制盘和其他查看者。关闭再打开或刷新只读状态不会用服务端旧值覆盖未提交的草稿。
- **添加本地 PNG**：点击右侧“添加本地 PNG…”，在系统文件对话框多选图片。只选择不会上传；点“上传并应用”才以 16 KiB 分块上传并显示进度。服务端校验权限、图片、姿态范围等全部通过后，才一次性应用图片与点击上传时捕获的姿态。失败保留候选供重试，不替换当前生效的旗面。PNG 要求真实有效、源文件默认不超过 8 MiB、宽高及总像素符合配置限制。
- **两个图库不要混淆**：本地图库只在当前客户端会话保存所选文件的路径与内存预览，按所选顺序轮换，不复制文件、不上传，也不写入服务端目录；重启客户端或下线后清空。“服务端图库”只列出经校验、规范化后按内容 SHA-256 命名的图片，应用时连同当前草稿姿态一起提交。
- **清除图片**：丢弃本地暂存预览并退出本地预览，但保留本地图库中的路径，不删除电脑上的文件；如果当前旗面已有服务端图片，会同时清除服务端图片并保留外观变换。
- **远程控制盘**：在创造页签取得，每件可独立绑定一座系统。手持控制盘 Shift＋右键核心即可绑定，或在界面底部填写已有系统名称；装饰方块不能作为绑定目标。控制盘绑定的是系统 UUID，改名后仍然跟随；目标核心被拆毁后不会转而控制同坐标的新核心。
- **红石规则页**：每座核心的上升沿、下降沿可独立设为无动作、向上、向下或停止，移动动作可设置距离和时间。核心读取自身六面的普通/直接信号；正下方是底座时，底座也读取自身六面的普通/直接信号，并额外读取底座正下方方块朝上的信号，因此底座下方的红石线也能供电。两处取最高强度，合并为**同一路输入、同一套边沿检测**：一处已供电时另一处再供电不会重复触发上升沿，两处都断电才回到零。规则只在合并后的零与非零之间切换时触发；持续供电、非零间强度变化不重触发，放置、读档或区块重载后的首个采样只记基线。规则只保存在核心，底座无需绑定或配置；“重置”只移旗面高度，不替代红石停止规则。详细边界见 [DEVELOPMENT.md](DEVELOPMENT.md)。

## 配置与图库位置

配置与图片目录位于 `config/yutong_flag/`；玩法、权限和上传限制以服务端配置为准。当前 Forge 配置文件共 **21 项**中文说明（自动生成的 `#Range` 范围标签仍为英文；`maxRenderDistance` 默认 72，范围 0～1024，0 关闭独立远景通道；`enablePerformanceProbe` 默认 `false`）。**r27 起联机的远景绘制距离以服务端为准**：进入服务器时及服务端重载配置时，服务端把自己的值下发给在线客户端，覆盖其本地值。例如服务端设为 128，本地仍是 32 的客户端也会按 128 绘制。本地值只在单人游戏或未收到服务端设置时回退使用。已有 `config.toml` 保留各自保存的值；请修改**服务端**配置并重载或重启，不需要客户端手动填同一个数。旧文件可保留原注释；如需中文，先备份自定义值、删除旧文件重新生成，再恢复自定义值。完整配置表见 [DEVELOPMENT.md](DEVELOPMENT.md)。

```text
config/yutong_flag/
  config.toml            主配置；含 OP 等级、交互距离、移动限制、PNG 限制、图库容量及远景绘制半径（联机以服务端下发为准）
  gallery/
    <源名称>.png         管理员放入的本机导入源，导入后保留
    <sha256>.png         校验并规范化后的服务端图库缓存，供客户端选择和上传使用
```

- **管理员本机导入**：将合法命名的 PNG 放进 `gallery/`，由 OP 玩家在游戏内执行 `/flag gallery <源名称> [名称]`，专用服务器控制台不能直接执行这个本机导入。导入时保留原文件，另存最长边不超过 1024 像素的规范化哈希副本；两者字节可能不同，所以目录里出现两个文件是正常现象。服务端图库只显示规范哈希图片，客户端本地选图不会向这个目录复制文件。
- 服务端最多保留 256 张规范图片；清除旗面或移出本地图库不会删除服务端缓存或管理员源文件。可随时删除自己确认不再需要的源文件，但建议先备份整个目录。
- 客户端本地选图不会把任意本机路径、URL 或非 PNG 文件交给服务器应用；在单人或局域网中，各玩家仍以自己的客户端图库选择为准。

### 联机卡顿取证：r28 起性能探针（r29 修复格式崩溃）

`enablePerformanceProbe` 默认 `false`，客户端和服务端各自读取本地 `config/yutong_flag/config.toml`。先在**客户端和服务端两份配置**中都改为 `true`，重启游戏/服务器，复现联机升旗和多旗飘扬约 15～30 秒，再恢复 `false`。日志按 `yutong-flag-probe` 筛选（实际行内的记录器标签为 `[yutong-flag-probe/]`）：客户端位于游戏目录的 `logs/latest.log`（启用调试日志时以本次 `debug.log` 为准），专用服务端位于服务器的 `logs/latest.log`；只启用一端也可以得到该端的指标。

**不要使用 r28 客户端开启探针做取证**：其客户端第二行摘要缺少第四个 LOD 的格式占位符，`Long` 被当成 `%.3f` 浮点输出，首次约 5 秒摘要即以 `IllegalFormatConversionException` 终止渲染线程。r29 修正为 `lod1/2/4/8` 四个计数，并用完整日志格式回归测试覆盖客户端与服务端；未开启探针时不走该日志路径。协议仍为 12，r29 客户端可连接 r28 服务端，但采集双方数据建议两端升级到 r29。

- **客户端每约 5 秒**输出两行：生效远景半径、已加载视图、检测到的显卡/渲染模组，以及总帧率与帧时 `frameAvg/frameMax/slow`；`farPass` 是本模组远景旗布提交耗时，`near avgMesh/maxMesh` 是普通实体旗布提交耗时；`placed/drawn/missingTexture/skippedTracked/outsideRange/lod1/2/4/8` 区分有多少旗实际补画、缺纹理、被近距实体接管或因超距跳过；`net` 与 `imageWork` 分别记录视图/设置/图片包量、纹理上传次数和解码处理耗时。`gameTicks` 表示采样窗内客户端游戏时间推进，可与墙钟和网络更新对照。
- **服务端每约 5 秒**输出一行：在线人数、目录旗数和配置半径；`tickRate`、`tickGapAvg/Max` 与 `slowGap>=60/100/250ms` 记录 tick 间隔/落后情况（正常 tick 基准是 50 ms，过载看门狗也以此为基准，故阈值是 60/100/250 ms，而不是客户端帧阈值）；`tickWorkAvg/Max` 是从 START 到 END 监听点的 tick 耗时区间，`viewTx` 是公开旗面状态实际广播，`imageRequests/Chunks/Bytes` 是实际图片响应。首个采样窗可能包含服务器启动抖动。
- **怎么判读**：若总帧时间出现尖峰但 `farPass`、`near`、`imageWork` 都很小，应优先怀疑光影/显卡或其他客户端模组；若尖峰与 `imageWork/max`、`texturesUploaded` 或大量 `viewRx` 同步，才进一步查本模组建模、解码、同步或渲染兼容。若客户端帧率正常而服务端 `slowGap` 增长/`tickWorkMax` 很高，优先查服务端 MSPT；若服务端正常而仅客户端卡，按客户端各项定位。探针本身不修复渲染，也不记录玩家名、UUID 或坐标；关闭时不做采样和定时日志。详细日志字段与限制见 [DEVELOPMENT.md](DEVELOPMENT.md)。

## 兼容性与注意事项

- 仅面向 **Forge 1.20.1**；不要安装到 Fabric、NeoForge 或其他 Minecraft 版本。光影是否正确处理镂空旗面的阴影取决于光影包；本模组使用非透明的 alpha 裁切材质并保留实体阴影。
- **远距绘制不加载区块**：核心和装饰方块仍是普通方块，受方块视距与光影影响；远处能看到的是已加载区块中旗帜的旗布、姿态、运动与随风动画。未加载区块不会被强制加载，远处显示也不保证被所有光影或第三方渲染模组兼容。
- **限制的是独立远景通道**：`maxRenderDistance` 按相机到旗帜挂点（杆上旗面起点）的直线距离计算，边界包含在内，默认 72 格，范围 0～1024，0 关闭；超出后该通道不提交旗布、不估算其远投影范围、也不触发其纹理请求。被原版正常跟踪的附近旗帜仍走原实体渲染及阴影，其可见性由原版追踪距离、客户端设置和光影决定，不由此项额外截断。联机时服务端切换配置会在重载时广播新值，重连后也重新同步；离线时才使用本地值。r27 还对布面按距离分级采样：20 格内全细节，20～48 格约 1/4 顶点，48～96 格约 1/16，96 格及以上约 1/64；近处旗帜也使用同一距离分级，保留同一面料的贴图、UV、姿态、运动与阴影，仅简化波浪网格。若仍有卡顿，请同时检查客户端 FPS、光影、实体数量及服务端 MSPT，并可用 r29 探针记录分项耗时；没有真实客户端帧率基准，不承诺消除所有卡顿，也不把联机卡顿直接归因于某一方。
- 每面旗的持久化状态属于核心方块实体；绑定的控制盘、图片、姿态、运动状态与红石规则都会随存档保存。区块未加载时不会强制加载或误删系统的持久化记录。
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

- **The core is the system**: placing a Flag Core (`flag_pole_special`) immediately creates its system and flag. No complete tower, Nether Star, or activation step is needed. The base, shafts, and finial never decide whether the system exists; a base directly underneath the core can additionally feed redstone into it.
- **Custom PNG artwork** with transparency preserved and aspect ratio maintained. Adjust offsets, scale, rotation around the pole, horizontal/vertical UV mirroring, and wind-blown wave strength.
- **Two synchronized consoles**: the core console and a bindable remote control panel edit the same committed state. Unsubmitted edits remain local to each open console.
- **Smooth movement and redstone automation**: move uniformly by distance and time; configure separate rising-edge and falling-edge actions.
- **Safer image picking**: select multiple PNG files with native file dialogs on Windows and macOS. The local session gallery and the server gallery are separate.
- **Visible from far away, within a limit**: for flags not tracked as ordinary entities, the client draws the cloth and wind animation in world space within the effective range, even beyond the default fog range or far clip plane. Outside that range it creates no cloth and requests no textures for that flag. `maxRenderDistance` defaults to **72 blocks** (0–1024; `0` disables the extra distant pass). In r27 multiplayer, the server sends this value on login and config reload; distant cloth also uses progressively coarser wave meshes.
- **Only one flag while lifting**: each core has one effective cloth, never both near and far copies. Upgrading also removes stale duplicate visuals from older saves.

### Requirements and installation

| Component | Requirement |
| --- | --- |
| Minecraft | **1.20.1** |
| Forge | **47.4.0** (mod declares `[47,)`) |
| Java | **17** |
| Installation | Install the **same version on both client and server** |

Current version: `0.1.0-r29`, mod ID `yutong_flag`, network protocol `12`. Update client and server together; do not mix incompatible protocol versions. r28 adds opt-in client/server performance probes for multiplayer stutter investigation. **r29 fixes a formatting crash in the r28 client probe's first summary**; rendering, animation, distance, and synchronization are unchanged. Back up your world and `config/yutong_flag/` before upgrading.

Place the mod JAR in the `mods/` directory on both sides and remove older `yutong-flag` JARs. Dedicated servers must accept the Minecraft EULA. Binary artifacts are not committed to this repository. Build locally with JDK 17 using `./gradlew build` (macOS/Linux) or `.\gradlew.bat build` (Windows); the artifact is written to `build/libs/`. This README describes the `0.1.0-r29` source. See [DEVELOPMENT.md](DEVELOPMENT.md) for development records; when building a historical version, use documentation from that version's tag.

### Quick start

Place a **Flag Core (`flag_pole_special`)** by itself and its system starts immediately, with no Nether Star or activation. The default flag is 1 block wide and 1.5 blocks tall, hanging downward from two blocks above the core. The core's placement direction determines which way it unfolds. The base (`flag_base`), plain shaft (`flag_pole`), and finial (`flag_top`) do not create, bind, or keep a system alive. A **flag base directly beneath the core** is the optional second redstone input for that core; shafts, finial, and bases elsewhere do not contribute.

Right-click the core to open its console; this consumes no held item. **Only breaking the core itself** clears the system's binding, cloth, redstone rules, and gallery references. Removing or replacing decorations never deletes or disables the system. However, removing a powered linked base withdraws its contribution; if that leaves the core with no power, the combined input falls and the falling-edge rule may run. Systems still saved in core NBT from older worlds are restored automatically; an old core without a saved record gets a fresh system in place. Records already erased by an earlier version's structure check cannot be recovered. Parts are available in the “Yutong's Flag” creative tab.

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

Right-click the Flag Core to open its console, or right-click a bound remote panel for the same interface. Ordinary GUI controls do not require OP. **Only uploading new PNGs to the server and `/flag` commands require OP.** Non-OP players may choose and preview local images, but cannot upload; applying existing server images, clearing artwork, editing pose or motion, and configuring redstone remain available.

- **Pose and movement**: draft values stay on the client until the corresponding apply button commits them. Successful changes synchronize to the core, bound panel, and other viewers. Reopening or receiving a read-only refresh does not overwrite unsubmitted drafts with older server values.
- **Adding local PNGs**: click “Add local PNGs…” and select one or more files with the native dialog. Selecting a file sends nothing. Clicking “Upload and apply” sends it in 16 KiB chunks with progress. The server applies the image and the pose captured at click time together only after validating permission, image, and full pose limits. Failure keeps the candidate for retry without replacing the active flag. Images must be valid PNGs; defaults limit the source to 8 MiB and enforce dimension and pixel limits.
- **Two separate galleries**: the local gallery stores only paths and in-memory previews for the current client session, in selection order. It does not copy files, upload them, or write into the server directory, and clears after a client restart or disconnect. The server gallery exposes only validated, normalized images named by content SHA-256; applying one also submits the current pose draft.
- **Clearing artwork**: discards the local staged preview and leaves the local gallery list, original files, and server gallery files untouched. If a server image is active, it also clears that image while preserving pose transforms.
- **Remote panel**: obtain it from the creative tab; each item can bind independently to one system. Shift-right-click the core to bind it, or enter an existing system name at the bottom of its console. Decorative blocks are not binding targets. Binding stores the system UUID, so renaming keeps the link; if the old core is destroyed, the panel will not control a new core at the same coordinates.
- **Redstone Rules page**: each core has independent rising-edge and falling-edge actions: none, up, down, or stop. Movement actions have distance and time settings. The core reads ordinary/direct signals on its own six faces. A base directly beneath it also reads its own six faces and the upward signal from the block directly below the base, so redstone dust under the base can power it. The two readings combine by maximum into **one input with one edge detector**: adding power at one location while the other is already powered does not retrigger a rising edge, and the input returns to zero only when both are unpowered. Rules fire only on zero/nonzero crossings of that combined input; sustained power and nonzero strength changes do not retrigger, and the first sample after placement, loading, or chunk reload only records a baseline. Rules are stored on the core; the base needs no binding or settings. “Reset” only moves the flag to its default height and does not replace redstone stop rules. See [DEVELOPMENT.md](DEVELOPMENT.md) for the implementation and verification limits.

### Configuration, galleries, and compatibility

Files live under `config/yutong_flag/`; gameplay, permission, and upload settings are authoritative on the server. Current r29 generates **21** Forge configuration comments in Chinese; automatically generated `#Range` labels remain English. `enablePerformanceProbe` defaults to `false`. **In r27+ multiplayer, the server governs the distant draw range**: it sends its `maxRenderDistance` on login and whenever its config reloads, replacing the client's local value for that session. A client with local 32 therefore follows a server configured to 128. The local value is a fallback for singleplayer or when no server setting has arrived. Existing files keep their saved values; change the server's config and reload or restart it, with no need to match the number on every client. To regenerate comments, back up custom values, delete the old `config.toml`, let Forge regenerate it, then restore your values. `gallery/` holds optional administrator-provided `<source>.png` files and normalized `<sha256>.png` server cache files. An OP player imports a source in-game with `/flag gallery <source> [name]`; a dedicated server console cannot perform this local import. The source is retained while a normalized copy is separately stored, so seeing both files is expected. The local client gallery never copies into this directory. Default server cache capacity is 256 images; clearing flags or removing local entries never deletes server files.

**r28 performance probes (use r29 clients):** set `enablePerformanceProbe = true` in each side's own config (client and server), restart, reproduce the stutter for 15–30 seconds, then set it back to `false`. Both sides log approximately every five seconds under logger `yutong-flag-probe` (shown in log lines as `[yutong-flag-probe/]`) in their local `logs/latest.log` (or a debug log when debug logging is enabled); either side can be enabled alone. The client reports FPS, average/max frame time and slow-frame counts; `farPass` and `near avgMesh/maxMesh` time only the mod's cloth submission, while `placed/drawn/missingTexture/skippedTracked/outsideRange/lod…` break down the selected flags; `net`/`imageWork` cover packets, uploads and PNG processing. The server reports players, flag entries, effective radius, tick rate and spacing, `slowGap>=60/100/250ms`, START-to-END `tickWork`, view transmissions and image replies. A healthy server tick is 50 ms, so its outlier thresholds differ from client frame thresholds. Large total frame time with tiny cloth/image timings points away from this mod's mesh work; correlate spikes with `imageWork`, uploads or packet counts before blaming shaders, GC or networking. The first server window may include startup jitter. Probe logs contain no player names, UUIDs or coordinates and do not fix rendering by themselves; they are disabled by default. **Do not enable the r28 client probe:** its second summary omitted the fourth LOD conversion and crashed the render thread with `IllegalFormatConversionException: f != java.lang.Long`. r29 corrects the four LOD counters and regression-tests the complete client/server formats. Protocol 12 is unchanged.

The mod targets **Forge 1.20.1** only, not Fabric, NeoForge, or other Minecraft versions. Persistent system state belongs to the core block entity and survives chunk unloads without force-loading. Whether a shader pack handles the cutout mesh correctly in its shadow pass depends on the pack; the mod retains non-translucent alpha-cutout rendering and normal entity shadows. **Distant rendering never force-loads chunks**: cores, bases, shafts, and finials remain ordinary blocks affected by block view distance and shader settings. The server sends the distance limit, and a client cannot override it while connected. `maxRenderDistance` bounds only the extra distance-independent pass. It measures straight-line camera distance to the flag's attachment point, includes the boundary, defaults to 72 blocks, accepts 0–1024, and disables that pass at `0`. Beyond it, the pass submits no cloth, does not size its far projection for that flag, and requests no textures for it. The server's value overrides the local fallback in multiplayer; config reloads broadcast the new value, and reconnecting resynchronizes it. Wave meshes also use distance tiers: full detail within 20 blocks, about 1/4 of the vertices at 20–48 blocks, about 1/16 at 48–96, and about 1/64 from 96 onward. Nearby flags use the same tiers; the same cloth texture, UVs, pose, movement, and shadows are kept, with the wave mesh simplified. Nearby flags tracked by vanilla still use the normal entity renderer and shadows, governed by vanilla tracking distance, client settings, and shaders. If stutter persists, use the r29 probes to record separate timings and also check client FPS, shaders, entity counts, and server MSPT. No real-client frame-rate benchmark is claimed. Compatibility with every shader pack or third-party renderer is not guaranteed. See [DEVELOPMENT.md](DEVELOPMENT.md) for test coverage and per-release verification boundaries. This is **not** an open-source license: see below.

### Feedback

Report issues via **[GitHub Issues](https://github.com/YutongWind/yutong-flag/issues)**. The project page and issue-reporting button in the in-game Forge mod list also open this GitHub repository; they only open web pages and do not upload data in the background. Please include the mod version and JAR name, Minecraft/Forge/Java versions, single-player or dedicated-server setup, reproduction steps, expected versus actual behavior, screenshots if relevant, and client/server `latest.log` or crash reports. Never post access tokens, private information, or large unredacted worlds.

### License

[Yutong's Flag Proprietary Personal Use License 1.0](LICENSE) — the Chinese text and its English translation are included. This is a **limited, revocable proprietary license, not an open-source license**. It permits only installation and use of officially released, unmodified builds for personal study, entertainment, and testing in a personal single-player environment. Commercial use, modification, derivative works, and multiplayer, rented, hosted, or network provision to others require prior express authorization from the author. The work is provided “as is”; read the full bilingual text before use or distribution.
