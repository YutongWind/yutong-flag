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
| 当前版本 | `1.0.1-alpha-r37` |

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

**1.0.1-alpha-r35 简化复制并修复批量换图。** 调试扳手不再提供“向北/向东/向南/向西复制”或连线长度：复制统一为**右键核心取源，潜行 + 右键地面，在点击面旁粘贴一面独立新旗**，不继承名称或身份，面板也不再显示方向按钮或复制预览文字；`/flagbatch clone`、`cloneat` 一并移除。批量换图在 r34 只把输入直接当作图库 ID，用户按提示填 `kaz_01` 或 `kaz_01.png` 因而找不到图片；r35 同时接受已有图库 ID 和已放入服务端 `gallery/` 的 PNG 文件名（带或不带 `.png` 均可）。服务端先验证并规范化源图、写入哈希图库并通知图库更新，再用同一个规范 ID 生成批量换图的待确认预览；文件不存在、路径或无效图不会修改旗帜，成功导入也不会跳过确认自动改旗。面板输入框聚焦时按 Enter 可提交，输入框清空不等于清图。纯指令 `/flagbatch image <文件名或图库ID>` 使用相同逻辑，无需打开或重启客户端。网络协议升为 `17`（仍 15 种包），客户端与服务端须同时更新；不新增配置、持久化字段或存档迁移，19 项配置、r33 显隐与旧版旗布/红石行为保留。

**1.0.1-alpha-r36 将图库改为有界缩略图弹窗。** 核心控制台的“本地图库”和“服务端图库”按钮不再点击轮换条目，而是打开同一套两行五列（每页 10 张）的预览窗口。每张图等比缩放并居中于固定格子的 96×66 预览区，格子与面板大小不随原图尺寸变化；每格有独立边框、名称截断与选中高亮，支持上一页/下一页、关闭和 Esc 取消，缩略图只在本客户端会话缓存。点击一张服务器图库图片后，选中的规范 ID 显示在核心旗帜预览中，仍由原有“应用图库图片”按钮提交；点击一张本地 PNG 后预览该图，仍由原有“上传并应用”按钮上传并提交姿态、镜像与幅度。上传、服务端校验、应用和清图的逻辑均未改变，选缩略图不会自动提交。调试扳手的换图输入旁也有“图库”弹窗，点击只把所选规范 ID 填入输入框；“批量换图”仍需生成服务端待确认预览，再确认执行，纯指令输入文件名/ID 的规则不变。客户端按间隔请求缺图，避免一页缩略图同时请求超过默认限额；局部文件解码失败仅影响预览，不修改源文件。r36 不改变网络包布局，协议保持 `17`（15 种包），19 项配置、核心/实体 NBT 和图库格式不变；双端仍应同时使用 r36，不能与协议 `16` 的 r34 或更早版本混用。仍不包含远距渲染、LOD、性能探针或平行旗帜数据源。

**1.0.1-alpha-r37 让批处理预览的确认命令可点击填写。** 聊天反馈和调试扳手中生成待确认预览后，带下划线的 `/flagbatch confirm <令牌>` 可以点击，将这条确认命令自动填入聊天命令栏；鼠标悬停会提示“点击填入命令栏，按 Enter 确认”。这里使用原版命令建议动作 `SUGGEST_COMMAND`，不会发送指令或调用确认逻辑，不带 `RUN_COMMAND`。仍需玩家自行按 Enter；发送后由服务端重新检查 OP 权限、最新令牌、约两分钟有效期、目标集合、半径与目标状态，旧令牌或已变化的目标会被拒绝，错误或过期时需重新预览。原有确认按钮、手动输入命令及关闭界面不暂停单人集成服务端的规则均保留。本版同时包含用户更新后的调试扳手和创造页签图标材质，以及 r36 的图库缩略图弹窗；网络协议保持 `17`（15 种包），19 项配置、核心/实体 NBT、图库格式、批量换图与确认/撤销逻辑均未改变。双端请使用 r37。仍不包含远距渲染、LOD、性能探针或平行旗帜数据源。

现在放下“旗帜核心”就会自动建立系统并生成旗面，不再需要下界之星或激活仪式。底座、普通杆身和顶饰都是纯装饰，可以随意摆放、缺省或拆除，不参与激活、维持、红石或清理；系统只认核心及其独立绑定的旗面。放下或加载核心时自动恢复已有记录并确保只保留一面旗布和一套阴影，重复的绑定视觉会被清理。拆掉核心会结束系统、停止并移除旗面、释放名称和路由并清理规则，装饰块的拆装不会影响系统。

每面旗都有自己的控制台。右键核心本身，就能设置透明 PNG 图片、位置、等比缩放、旋转、镜像和四档飘扬幅度，也可以让旗面沿旗杆匀速升降、停止或复位。旗布一侧固定在杆上，柔波从杆侧向自由端展开；透明区域采用 alpha 裁切实体绘制，并保留普通实体投影，具体阴影表现仍由客户端与光影实现决定。

你还可以一次选择多张本地 PNG，加入本次客户端会话的本地图库，在核心控制台的图库按钮中打开两行五列的缩略图窗口点选预览，或将条目移出本地图库；本地列表不复制文件或擅自上传，缩略图仅在当前客户端会话缓存。只有点击“上传并应用”才会把图片分块发给服务端，并同时提交当时草稿里的姿态、镜像与飘扬幅度。服务端共享图库也使用相同的缩略图窗口直接点选，每张图都在固定格子内等比显示，不随原图尺寸撑大界面；管理员也可以把图片放入服务端目录导入。若图片请求暂时未完成，客户端会保留重试机会；重新登录会清除上一会话待处理的请求和本地缩略图。远程控制盘需直接对着核心 Shift＋右键绑定，或按有效名称绑定，再持盘使用即可打开同一套控制台。核心改名后绑定仍跟随，旧核心被拆后不会误控同坐标的新系统。

红石自动化也按核心管理。核心读取自身六邻的普通/直接信号；当且仅当底座紧贴核心正下方时，底座还贡献自身六邻及正下方朝上的信号。两处各取最大后合并为一份，只做一次边沿判定；杆身和顶饰即使通电也不会参与。上升沿与下降沿可分别设为无动作、向上、向下或停止，并设置移动距离与时长；持续供电不会反复触发。服务端配置仍为 19 项中文说明，本分支没有新增渲染距离、性能探针或其他配置项。

调试功能直接作用于已有的旗帜系统：核心里仍是同步、渲染、移动和保存的权威实体，模板和批处理不会创建平行数据源。`/flagbatch` 与扳手面板共享同一预览、权限、过期与撤销检查；纯指令即可完成全部批处理，不要求客户端打开某项界面。调试扳手仅是可选的图形入口，平时搭建和个性化旗帜不需要它。复制只有直接取源、单次粘贴这一条路径；换图输入可用文件名或图库 ID，也可在 r36 的扳手图库弹窗点选规范 ID 填入输入框，二者都只生成预览、在确认前完成解析/入库。

## English listing

**Name:** Yutong's Flag<br>
**Mod ID / namespace:** `yutong_flag`<br>
**Author:** YuTong_wind<br>
**Tagline:** A fresh, animated take on Minecraft banners. Put down the vanilla banners!

**About:** Yutong's Flag turns decoration into a living centerpiece. Version 1.0.1-alpha-r37 makes batch-preview confirmation commands click-to-fill: the underlined `/flagbatch confirm <token>` in chat feedback or the debug wrench can be clicked to put the command into the chat bar, but the player must still press Enter to send it. It uses the vanilla command-suggest action only, never automatic command execution; OP permission, token freshness, expiry, target scope and state are still validated on the server. The Confirm button and manual typing remain available. This release also includes updated wrench and creative-tab artwork. Version 1.0.1-alpha-r36's bounded two-row, five-column gallery thumbnail picker remains: each page shows up to ten images inside fixed cells with an inset 96 x 66 preview area, uniformly scaled and centred with a border, truncated label, and selection highlight. Picking a server gallery thumbnail in the core console selects that canonical ID for the flag preview only; Apply Gallery Image remains the submit action. Picking a local PNG previews it, while Upload & Apply keeps the original chunked upload and validation path. In the OP-only Debug Wrench, a gallery pick fills the image field only; Replace Art or Enter still requests the server-side pending preview before confirmation. Filenames or gallery IDs remain supported in the field and in `/flagbatch image`. Thumbnail caches are client-session-only, local previews are bounded and never upload automatically, and missing server images are requested at a spaced rate. Capture and single-paste remain: right-click a valid core to capture a template, then sneak + right-click a surface to paste one independent flag beside that face; there are no directional line-copy controls or commands. Templates exclude name, UUID, position, entity, and live movement. `/flagbatch` still previews, confirms, and undoes bulk show, hide, move, stop, reset, pose, animation, redstone, template application, artwork replacement, and clearing within the nearest 256 loaded valid flags in the current dimension, default radius 64 blocks (1-256), without loading chunks. Previews expire after about two minutes or when targets, input, or permissions change; only the operator's most recent successful batch or direct paste can be undone, and radius, template, preview, and undo records live in session memory. Network protocol 17 and its 15 packet types are unchanged in r37, so update both sides together and do not mix with protocol 16 (r34) or older releases. The 19 configuration entries, persistence, gallery format, default-hidden visibility behavior, continuous movement, and linked core/base redstone remain. This branch excludes distant rendering, LOD, probes, telemetry, and parallel flag data sources. This is a proprietary personal-use license, not an open-source license.

## 游戏内与元数据

- Forge 模组显示名：`Yutong's Flag`（Forge 1.20.1 的 `mods.toml` 显示名字段不随客户端语言切换；中文客户端中，模组控制台标题、独立创造物品栏名称与相关界面显示“雨桐的旗帜”，英文客户端显示 `Yutong's Flag`）。
- 控制台标题：中文“雨桐的旗帜 · 控制台”，英文 `Yutong's Flag · Control Console`。
- 独立创造物品栏：中文“雨桐的旗帜”，英文 `Yutong's Flag`。
- `modId` 与全部资源命名空间保持 `yutong_flag`；当前发布文件名 `yutong-flag-1.0.1-alpha-r37.jar`，不是模组 ID。r37 沿用协议 `17`，仍注册 15 种包，没有新增、删除或修改网络包：可点击填写的预览确认只是聊天组件建议与客户端面板显示，填入后仍由玩家按 Enter 发原命令。请双端同时更新到 r37；不能与 r34（`16`）、r33（`15`）、r32（`14`）或更早版本混用。19 项配置键及默认值、图库格式、核心 NBT 与实体持久化沿用；取源模板、范围、待确认预览与撤销记录不写存档。仍不包含远距渲染配置、性能探针或自动上传遥测。
- 作者署名、邮箱与简介用于发布资料；Forge 元数据包含作者 `YuTong_wind`、英文简介，以及 `displayURL="https://github.com/YutongWind/yutong-flag"` 和 `issueTrackerURL="https://github.com/YutongWind/yutong-flag/issues"`。游戏内模组列表的项目页面与问题反馈入口分别打开仓库主页和 Issues 页面，不包含自动更新检查或后台上传。
- 授权以 [LICENSE](LICENSE) 全文为准，不使用 MIT 或其它开源许可。
