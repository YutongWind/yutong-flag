# 雨桐的旗帜 · 发布介绍

本页是可直接用于模组发布页、下载页或更新公告的介绍稿。游戏内名称、元数据与授权见文末。

## 基本信息

| 项目 | 内容 |
| --- | --- |
| 中文名 | 雨桐的旗帜 |
| 英文名 | Yutong's Flag |
| 模组 ID / 命名空间 | `yutong_flag` |
| 作者 | YuTong_wind |
| 邮箱 | lmk554487857@outlook |
| GitHub 地址 | [YutongWind/yutong-flag](https://github.com/YutongWind/yutong-flag) |
| 许可 | [个人使用许可 1.0](LICENSE)（仅限个人、非商业使用；修改与服务器部署须获授权） |
| 适用环境 | Minecraft Java Edition 1.20.1 · Forge 47.4.0 及以上 |
| 当前版本 | `1.0.1-alpha-r34` |

## 简介

一个新颖的旗帜功能扩展模组，快丢掉原版的旗帜吧~

## 详细介绍

雨桐的旗帜把只能静态装饰的旗帜，变成一面真正能升起、能展开、能用自己的图片表达风格的旗。

**1.0.0-beta-r30 的原版渲染分支从 r21 分出。** 它保留 r23 的核心独立系统与单面旗布修复，以及 r24 的底座联动红石输入；不包含 r22 引入并延续至 r29 的自定义远距旗面绘制、跨维度补画、渲染距离与 LOD，也不加入性能诊断探针。旗面只通过原版实体追踪交给实体渲染器，接受原版距离和视锥判断，不重写相机投影或雾，也不为远处旗面强制加载区块。

**1.0.0-beta-r31 修复 r30 旗面不显示的问题。** r30 为避免重复旗面，在渲染前检查客户端可见的绑定坐标，但当时坐标只保存在服务端字段和存档 NBT 中，客户端读到空绑定后跳过了旗布和阴影。r31 改用原版实体的 `OPTIONAL_BLOCK_POS` 同步数据下发核心坐标，保留唯一旗面去重；不删除现有的旗、不要求重新放置核心，也不需要重建世界。请同时更新客户端与服务端到 r31。

**1.0.0-beta-r32 补回移动旗面的连续匀速显示。** 多人游戏的位置包按固定精度量化，慢速时原版还会暂缓发送尚未达到阈值的微小位移；即使服务端每 tick 走的是相同距离，只跟随这些位置包的布面也会走一下、停一下，距离和时长不能整除时更明显。r32 使用实体已经同步的动画版本、起点、终点与总时长，在客户端以当前高度和单调时钟逐帧等速采样，直到到达、停止、复位或新目标到来；中途加入会扣除已走过的时长。服务端权威位置与落点、原版实体追踪、单旗唯一所有者、柔波、外观和红石均不变，没有额外逐帧发包。连续采样只作用于布面，原版阴影仍按原版实体位置绘制。请把客户端和服务端都更新到 r32；协议号仍为 `14`，但 r31 客户端没有新的采样显示，不会自动获得这次修复。

**1.0.0-release-r33 新增旗帜显示控制，并收紧核心操作边界。** 旗帜放下、从旧档恢复或读取到未保存显示状态的旧 r32 数据时默认隐藏：绑定实体仍保留，位置、移动、红石和图片处理继续运行，但客户端直接跳过布面绘制和阴影调度，不留下只有影子没有旗面的残影。主控制台显示“显示中”或“已隐藏”，普通玩家可点“显示旗帜 / 隐藏旗帜”；姿态、镜像、波幅、移动、重置、改名、红石和清图不会擅自改变显隐。只有手动显示，或显式应用非空图片并成功后，才自动显示旗帜。主界面打开时单人游戏不再暂停集成服务端。此版还统一了准星本地操作的 OP 校验，修正按名称操作查错目录的问题，并确保上传图片在校验、授权、姿态写入及最终落盘成功后才进入图库并显示；失败的姿态或上传不留下半成品。网络协议升为 `15`，客户端与服务端必须同时更新到 r33，不与 r32（`14`）或更早版本混用；19 项配置及其默认值不变，仍不包含自定义远距通道、渲染距离/LOD 或性能探针。

最终官方发布标识为 `1.0.0-release-r33`，成品文件名 `yutong-flag-1.0.0-release-r33.jar`。同内容的早期交付标识 `1.0.0-beta-r33`（hotfix）已由 release 标识定稿；历史 beta 包与标签只保留用于追溯，新安装请使用 release 包。这次改名不改变功能、协议 `15`、19 项配置或存档格式。

**1.0.1-alpha-r34 加入面向 OP 的开发调试扳手与纯指令批处理。** 创造页签提供独立的“调试扳手”（`flag_wrench`）：右键有效核心捕获可复用模板，右键其它位置打开调试面板，潜行并右键可把模板粘贴为一面全新旗帜。模板保存图片、完整变换、朝向、显隐、红石规则与已保存升降输入，但不含 UUID、名称、位置、实时运动或实体；新旗拥有独立身份，原旗不会被绑定或持续联动。`/flagbatch` 以当前玩家为中心，默认 64 格（可调 1～256），只处理同维度、已加载、半径内且最近最多 256 面的旗，不会加载区块或跨维度。它支持批量显示/隐藏、升降、停止、复位、统一换图或清图、调整波幅/镜像/朝向，以及套用模板的全部非身份属性、完整变换、姿态、动画或红石规则；也可按方向连线复制，单线 1～64 面，占用或未加载的位置跳过。面板与指令的所有修改都先给出可执行/跳过预览，再以约 2 分钟内有效的令牌确认；成功后仅能撤销该玩家最近一次操作，撤销记录和范围均在当前登录会话与服务端本次运行期间的内存中，不持久化、不跨玩家回滚。批量换非空图成功会自动显示隐藏旗，清图、纯运动和其它属性操作不擅自改变显隐，套用完整模板则按模板写入。非 OP 无法执行调试操作。网络协议升为 `16`，在既有 13 种包之外新增调试状态包并扩展请求包；客户端与服务端必须同时使用 r34，不能与 `15` 的 r33 或更早版本混用。19 项配置、原有核心/实体/存档格式与图库格式不变，r33 的默认隐藏、显示控制、连接修复和连续匀速显示全部保留；仍不包含远距渲染、LOD 或性能探针。

现在放下“旗帜核心”就会自动建立系统并生成旗面，不再需要下界之星或激活仪式。底座、普通杆身和顶饰都是纯装饰，可以随意摆放、缺省或拆除，不参与激活、维持、红石或清理；系统只认核心及其独立绑定的旗面。放下或加载核心时自动恢复已有记录并确保只保留一面旗布和一套阴影，重复的绑定视觉会被清理。拆掉核心会结束系统、停止并移除旗面、释放名称和路由并清理规则，装饰块的拆装不会影响系统。

每面旗都有自己的控制台。右键核心本身，就能设置透明 PNG 图片、位置、等比缩放、旋转、镜像和四档飘扬幅度，也可以让旗面沿旗杆匀速升降、停止或复位。旗布一侧固定在杆上，柔波从杆侧向自由端展开；透明区域采用 alpha 裁切实体绘制，并保留普通实体投影，具体阴影表现仍由客户端与光影实现决定。

你还可以一次选择多张本地 PNG，加入本次客户端会话的本地图库并在游戏内预览、轮换或移出条目；本地列表不复制文件或擅自上传。只有点击“上传并应用”才会把图片分块发给服务端，并同时提交当时草稿里的姿态、镜像与飘扬幅度。服务端共享图库有自己的列表，管理员也可以把图片放入服务端目录导入。若图片请求暂时未完成，客户端会保留重试机会；重新登录会清除上一会话待处理的请求。远程控制盘需直接对着核心 Shift＋右键绑定，或按有效名称绑定，再持盘使用即可打开同一套控制台。核心改名后绑定仍跟随，旧核心被拆后不会误控同坐标的新系统。

红石自动化也按核心管理。核心读取自身六邻的普通/直接信号；当且仅当底座紧贴核心正下方时，底座还贡献自身六邻及正下方朝上的信号。两处各取最大后合并为一份，只做一次边沿判定；杆身和顶饰即使通电也不会参与。上升沿与下降沿可分别设为无动作、向上、向下或停止，并设置移动距离与时长；持续供电不会反复触发。服务端配置仍为 19 项中文说明，本分支没有新增渲染距离、性能探针或其他配置项。

调试功能直接作用于已有的旗帜系统：核心里仍是同步、渲染、移动和保存的权威实体，模板和批处理不会创建平行数据源。`/flagbatch` 与扳手面板共享同一预览、权限、过期与撤销检查；纯指令即可完成全部批处理，不要求客户端打开某项界面。调试扳手仅是可选的图形入口，平时搭建和个性化旗帜不需要它。

## English listing

**Name:** Yutong's Flag<br>
**Mod ID / namespace:** `yutong_flag`<br>
**Author:** YuTong_wind<br>
**Tagline:** A fresh, animated take on Minecraft banners. Put down the vanilla banners!

**About:** Yutong's Flag turns decoration into a living centerpiece. Version 1.0.1-alpha-r34 adds operator development tools on top of r33's visibility controls and r32's continuous movement display. The Debug Wrench (`flag_wrench`) is a separate creative-tab item: right-click a valid core to capture its template, right-click elsewhere to open the wrench panel, or sneak and right-click to paste the template as one fresh flag. A template contains artwork, full transform, facing, visibility, redstone rule, and saved movement inputs, never a UUID, name, position, entity, or in-progress movement. Clones get independent identities and do not keep modifying or following the source. The pure `/flagbatch` command set performs the same work without a GUI: show, hide, move up or down, stop, reset, replace or clear artwork, change wave strength, mirroring or facing, apply a captured template or selected pose, animation, motion, or redstone aspects, and clone a line in a horizontal direction. The default operator range is 64 blocks and can be set to 1–256; it includes only flags in the current dimension that are already loaded and within range, up to the nearest 256, without force-loading chunks or crossing dimensions. Line clones contain 1–64 sites and skip occupied or unloaded destinations. Every edit first produces a preview with ready and skipped counts, then requires confirmation with a token valid for about two minutes; changed scope or target state invalidates the preview. Undo reverts only the latest successful mutation by that operator. Radius settings, templates, pending previews, and undo history are session-only memory state, not world data. Batch image application reveals a hidden flag when non-empty artwork succeeds; clearing artwork, motion, and unrelated property edits preserve visibility, while applying a full template writes its saved visibility. Non-operator players cannot use these debug actions. Network protocol 16 adds a debug state packet and extends request packets, keeping 19 configuration entries and existing core, entity, and gallery formats. Update both client and server to r34 because it cannot interoperate with r33 (protocol 15) or older releases. Placing a Flag Core creates its system immediately: no Nether Star, activation ritual, or surrounding tower is needed. New and legacy flags without a stored visibility value start hidden; the console reports Shown or Hidden, and ordinary players may explicitly show or hide them. Explicit successful application of non-empty artwork also reveals a flag. Hiding removes cloth and shadow submission but retains the bound entity and does not stop server ticks, movement, redstone, or artwork processing. The base, ordinary pole extensions, and finial are purely decorative; breaking the core cleanly ends its own system. Customize prompts with transparent PNG artwork, world-axis offsets, uniform scale, rotation, mirroring, and wind strength, and control up/down motion by distance and time. r32 samples the synchronized movement plan every frame against a monotonic clock so sparse or quantized multiplayer position packets no longer cause visible stutter; the server remains authoritative and its shadow stays on the vanilla entity position. The mod follows vanilla entity tracking, client distance checks, and frustum culling, and this branch excludes custom distant rendering, LOD, and performance probes. This is a proprietary personal-use license, not an open-source license.

## 游戏内与元数据

- Forge 模组显示名：`Yutong's Flag`（Forge 1.20.1 的 `mods.toml` 显示名字段不随客户端语言切换；中文客户端中，模组控制台标题、独立创造物品栏名称与相关界面显示“雨桐的旗帜”，英文客户端显示 `Yutong's Flag`）。
- 控制台标题：中文“雨桐的旗帜 · 控制台”，英文 `Yutong's Flag · Control Console`。
- 独立创造物品栏：中文“雨桐的旗帜”，英文 `Yutong's Flag`。
- `modId` 与全部资源命名空间保持 `yutong_flag`；当前发布文件名 `yutong-flag-1.0.1-alpha-r34.jar`，不是模组 ID。r34 网络协议为 `16`：在 r33 的 13 种包之外新增调试状态包并扩展调试请求包，旧状态快照、样式包、动作枚举和实体显隐同步沿用，因此须双端同时更新到 r34，不能与 r33（`15`）、r32（`14`）或更早版本混用。19 项配置键及默认值、图库格式、核心 NBT 与实体持久化沿用；取源模板、范围、待确认预览与撤销记录不写存档。仍不包含远距渲染配置、性能探针或自动上传遥测。
- 作者署名、邮箱与简介用于发布资料；Forge 元数据包含作者 `YuTong_wind`、英文简介，以及 `displayURL="https://github.com/YutongWind/yutong-flag"` 和 `issueTrackerURL="https://github.com/YutongWind/yutong-flag/issues"`。游戏内模组列表的项目页面与问题反馈入口分别打开仓库主页和 Issues 页面，不包含自动更新检查或后台上传。
- 授权以 [LICENSE](LICENSE) 全文为准，不使用 MIT 或其它开源许可。
