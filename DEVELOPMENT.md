# Yutong's Flag · 开发与验证记录

当前发行版本：**0.1.0-r29**。r29 是 r28 探针的崩溃热修复：真实联机时 r28 客户端在首次约 5 秒探针摘要的第二行抛出 `IllegalFormatConversionException: f != java.lang.Long`，原因是 `lod1/2/4/8` 格式串只放了三个 `%d`，四个档位计数与后续字段错位，`Long` 被交给 `%.3f`。r29 补上第四个 `%d`，把完整客户端/服务端摘要格式提取至纯 `logic/ProbeLogFormat`，新增三项真实格式化回归测试；**106 项测试通过、离线完整构建成功，未改渲染/动画/距离/同步，协议仍为 12**。修正后的 r29 已替换到用户的测试客户端，等待对方重启后继续实机联调；新客户端画面和卡顿根因仍未经实机验证，不能把修复探针崩溃说成修复了卡顿。以下保留 r28 的立项与验证记录：r28 对应用户反馈单人多旗不卡、联机时飘扬动画逐帧卡，且此前也发现服务端设 128 格而本地仍按 32 渲染，要求先仔细审多人路径，必要时加客户端/服务端探针。静态审阅确认：服务端不逐帧生成网格或发送飘扬姿态，视图只在变化/登录时同步，纹理按内容寻址下载，实际画面由各客户端接收同一世界状态后本地渲染。不能仅凭单多人差异认定是服务端 tick 瓶颈。r28 新增**默认关闭**的 `enablePerformanceProbe`（COMMON 第 21 项）：客户端记录帧时/慢帧、远/近旗布提交耗时、LOD 与选旗计数、纹理和网络事件；专用服务端记录 tick 间隔/耗时区间及广播/图片响应。探针只计数和写日志，不改变绘制、距离、同步或玩法；网络协议沿用 **12**，NBT/命令/GUI/权限不变。已通过 **103 项**自动测试、离线完整构建，并临时启用探针运行 140 tick 专用服务端冒烟；**未加载真实 OpenGL 客户端、未获得配备 Oculus/远距渲染模组的联机帧率或用户服务器采样，不能宣称卡顿已定位/修复**。运行与取证步骤见 [README.md](README.md)，发布介绍见 [DISTRIBUTION.md](DISTRIBUTION.md)，使用权利以 [LICENSE](LICENSE) 为准；以下较早记录是历史实现，当前行为以 r28 及各节明确标注的取代关系为准。

## r04 需求对照

| 用户确认的规则（2026-12-25） | 实现 |
| --- | --- |
| 提供的是一整根模型，必须拆成四份独立 16px 模型 | 由原始 Blockbench `.bbmodel` 导出 `flag_base`（15 元素）、`flag_pole_special`（8 元素，含绞盘、斜摇把、握柄）、`flag_pole`（1 元素）、`flag_top`（10 元素）；各用自己的方块状态、物品模型与贴图图集 |
| 结构最少为底座→特殊杆→加高杆（≥1）→顶饰 | `FlagStructure.isValid` 从特殊杆向下查底座，向上连续读取加高杆直到第一个非杆方块；交给纯逻辑 `StructureShape.isValid` 要求 `BASE,SPECIAL,POLE... ,TOP`，至少一个 POLE，任何空气/流体/异种方块映射为 OTHER 并拒绝 |
| 摇把无动画，激活外观无变化 | 模型动画保持原样、未加入动画；四段只有一个静态模型，没有激活模型/贴图切换 |
| 激活即自动绑定 | `SpecialFlagBlock.use` 在完整结构与下界之星条件下激活，`FlagService.activate` 创建/查找记录、命名、生成绑定实体；激活后不能重复消耗下界之星，且不自动复活缺失实体 |
| 保留准星指令，新增按名称远程控制；仅 OP；未加载区块失败 | 保留本地 move/stop/reset/rename 与新增 `move <name>`、`stop/reset/rename old new`、`style`、`image`、`gallery`；`FlagService.resolve` 用保存的维度/坐标、`level.hasChunkAt` 和激活记录验证，不调用 chunk load |
| 客户端选图预览→上传→全服同图；管理员图库本机导入两者都做 | `FlagControlScreen` 系统 FileDialog 选 PNG、本地预览、16KiB 分块上传；`ImageTransferManager` 服务端汇总/超时/清理后规范化入库；`ServerImageLibrary.importLocal` 只读图库目录内文件名，hash 规范文件广播图库并按 ID 同步 |
| 保持原图比例、整图、不裁切不拉伸、缩放只改大小 | `ServerImageLibrary.fit` 按最长边等比计算新尺寸；`FlagEntityRenderer` 使用 `1.5 * 宽高比` 的宽度；GUI 以 `min(boxW/w, boxH/h)` 缩放预览；没有 crop/UV 截取或拉伸矩阵 |
| 仅 PNG，而且需要透明 alpha | magic+ImageIO 格式校验，只接受 PNG；`TYPE_INT_ARGB` 解码、保留 alpha 重编码、测试 0x00/0x80/0xFF 透明级 |
| 自由变换，服务端配置可调上限 | 三轴世界偏移、统一等比例缩放、yaw/pitch/roll 三维旋转；偏移、缩放、转速/角度范围均由 `FlagConfig` 配置，服务端校验并规范化 |
| 配置放独立目录，内含主配置和旗帜图片本机库 | COMMON 配置注册路径 `yutong_flag/config.toml`；`FlagConfig.libraryDir()` 为 `<config>/yutong_flag/gallery`；服务器启动 `ServerImageLibrary.ensureGallery()` 创建目录 |

> 关于“自由变换”和“保持比例”：r04 允许自由改变位置、大小和三维朝向，但不开放非等比拉伸，以避免与用户同时确认的“不拉伸、等比缩放”冲突。

## 代码地图

- `registry/ModBlocks`：四段继续使用原注册名、模型和体素形状。r23 起 `FlagStructure`、`StructureShape` 已删除，核心是否成立不再查塔形；模型包围盒近似出的选中/碰撞形状仅决定方块命中，不决定系统绑定或存亡。
- `resources/assets/yutong_flag/models/block/*.json`：直接处理过的四份 Blockbench 导出。保留 faces 的 UV/旋转/原点，父模型为 `minecraft:block/block`，粒子贴图引用各部件图集。`textures/block/` 图集和 `textures/entity/flag_entity.png` 为静态资源。
- `entity/FlagEntity`：旗面、运动、同步外观；`getBoundingBoxForCulling` 使用覆盖最坏比例与当前 scale/offset 的保守世界 AABB，`shouldRenderAtSqrDistance` 始终为真，避免大图/偏移被视锥或距离错误剔除。服务端不依赖客户端图片像素尺寸。
- `client/FlagEntityRenderer`：r09 把以桅杆顶部挂点为原点的局部坐标系先按核心朝向、再按用户 Y/X/Z 旋转和对称变换外层 pose；偏移按世界轴应用，缩放、旋转绕杆轴挂点。纹理从客户端缓存取得。r09～r15 用普通透明混合；r16 改为 `RenderType.entityCutoutNoCull(texture)`，PNG alpha 仍透明镂空但按非透明裁切实体渲染，并将父类 `shadowRadius` 从默认 `0` 改为 `0.6F`，使原版和读取裁切实体的阴影贴图不再因半径零/透明类型跳过旗面。32×24 网格由客户端 `tickCount + partialTicks` 驱动 `logic/FlagSoftWave`：杆侧 AB 整条固定、波由 AB 流向 CD，布料起伏随姿态整体转动；镜像只交换 UV，不翻转绕序。r10 每帧从实体同步外观读取 `waveAmplitude` 作为位移强度；`0` 退化为静止平布，默认 `1` 与 r09 数学一致。幅度是无需逐帧发包的持久化外观，不改实体权威位置或服务端运动；对称同样作为持久化外观字段同步并随样式包提交。
- `registry/ModCreativeTabs`、`ClientSessionEvents`、`logic/FlagGuiDraft`、`logic/FlagNameTable`：r10 新增独立创造页签（`DeferredRegister` 注册）、退出会话草稿清理、无 Minecraft 依赖的 GUI 暂存状态/按 ID 轮换算法、独立可单测的名称占用表。`client/FlagControlScreen` 从草稿恢复原始输入及当前飘动档位，不把每次服务端回显写回输入；图库按钮显示选中 ID 在权威列表里的当前位置。r11 的 `client/FlagAmplitudeSlider` 继承 `AbstractWidget`，自绘四个档位的轨道/刻度/滑块并处理指针点击、拖动、释放，通过 `IntConsumer` 调用草稿；`logic/FlagWaveDetents` 固定四档、指针吸附、旧值显示映射与文案键。文档更正：r11 初版记录中的 `AbstractSliderButton`、滚轮/键盘行为并非实际实现，用户实机反馈的是鼠标拖动可用。滑块只改草稿，应用经样式包与服务端校验，不新增网络包。r12 `ModItems` 加入 `flag_control_panel`（`FlagControlPanelItem`，单件堆叠），页签陈列四段部件加控制盘；草稿增加两沿红石规则和面板名称输入，按目标保留；`FlagControlScreen` 同一屏幕切换主界面/红石页，核心与远程共用所有操作入口。
- `client/ClientImageCache`：本地候选用 `DynamicTexture` 预览；服务器规范图片按 ID 下载、注册/替换动态纹理、引用计数与释放；未加载时用动态占位/小图。网络收包切回渲染线程。
- `network/ModNetwork`、`ImageTransferManager`：定义独立协议版本；服务端处理 OpenGui、FlagAction、Style、Gallery、ImageRequest、UploadChunk；同步 `FlagSnapshot`/`Result`。图片上传只在完整接收并验证后写入，按每玩家速率/字节和全局内存预算限额。
- `block/SpecialFlagBlockEntity`、`logic/FlagDirectorySavedData`、`FlagRecord`、`FlagService`：每个核心 BE 的 `FlagSystem` 保存自己完整的 `FlagRecord`（UUID、名称、维度/位置、朝向、运动、图片、姿态、对称、幅度），`RedstoneRule` 保存该核心的两沿规则。r23 起记录是否存在就是系统是否成立，BE 不再用独立的 activated 运行时字段决定生命周期，旧 `activated` NBT 标签只作兼容标记。`FlagDirectorySavedData` 仍保存 UUID/名称/维度/核心坐标的路由索引（供全局唯一名称、按名指令和远程盘寻址）及 r22 的轻量远景显示缓存，不存图片字节或红石动作。`FlagSavedData` 只保留作 r11 旧档启动迁移源；`FlagNameTable` 管理名称占用与单调自动编号；客户端从不直接改 BE 字段。
- r13：`FlagControlPanelItem` 覆盖 `useOn` 处理已激活塔体任意部件的 Shift+右键绑定，普通右键经 `use` 打开共享控制界面；`findCore` 只沿连续塔体定位，点击无关方块不会绑定。物品模型改回标准 `parent: minecraft:item/generated` 与 `textures.layer0` 指向实际 PNG；配方注册名和贴图字节未变。`FlagRedstoneRule.triggeredEdge` 集中零交叉判定，`SpecialFlagBlockEntity.serverTick` 只在 inactive/无记录时重置基线、激活后首 tick 仅采样，后续由 `cellPower` 对每格塔体的六向相邻位置分别查询普通/直接红石信号。
- `FlagControlScreen` 主界面名称旁新增改名编辑态；`FlagRenamePacket` / `FlagRenameResultPacket` 与 `FlagService.renameByTarget` 仅改目标系统的目录名和核心记录，沿用 `FlagNameTable` 校验和 UUID；成功后向持有同一 UUID 控制盘的在线玩家刷新提示名，失败保留用户输入。该入口不需要 OP，但要求核心有效且目标交互已授权；命令入口保持 OP。
- r14（历史输入/草稿机制，红石聚合已由 r23/r24 取代）：`logic/FlagConsoleInputs` 保存上次成功提交的移动距离、时长和方向（默认 `5`、`10`、向上），作为核心 NBT 的 `MotionInputs` 持久化；r14 的整塔聚合在 r23 删除，r24 仅恢复紧贴核心正下方的底座输入，并与核心合并成一路，杆身、顶饰和其他位置的底座不参与。`FlagGuiDraft` 的 `adoptCommitted*` 只采纳权威值实际改动的字段，保留无关草稿；`FlagControlScreen` 以目标 UUID 为权威键、核心/远程 target 为草稿键，客户端收包回调 `receiveStateSync` 更新打开的屏幕或后台草稿；`FlagService.notifyViewers` 在成功提交和系统状态变化后推送最新快照。
- r15：新增纯 Java `logic/LocalImageGallery`，以规范化绝对路径 `LinkedHashSet` 保存**客户端当前会话**的本地图库并管理高亮、轮换、停用和移出；它不进入 `FlagGuiDraft`、`GALLERY_IDS` 或服务端存档。`FlagControlScreen` 用原生 `FileDialog.setMultipleMode(true)` / `getFiles()` 多选读取，经 PNG 校验后逐个加入，当前选中图按需重新从路径读取到内存并用现有动态纹理槽预览；本地列表不写磁盘副本，不隐式上传。`ImageUploadPacket` 每块新增 `FlagTransform transform`；`ImageTransferManager.Upload` 固定首次记录的变换并逐块核对其一致，`FlagService.assignUploadedImage(player,target,imageId,transform)` 一次校验并提交图片与完整姿态/幅度/镜像，成功仍走 r14 的查看者广播。
- r16：新增 `client/NativeImageChooser`：Windows 启动隐藏的 STA PowerShell 子进程调用 `System.Windows.Forms.OpenFileDialog` 的 `Multiselect`，仅将选中路径以 UTF-8→Base64 行返回，由纯 Java `logic/FlagDialogSelection.decode` 还原；WinForms 不可用则回退 Swing，其他桌面 macOS 用 AWT `FileDialog.setMultipleMode(true)`、其余用 `JFileChooser` 文件多选。`FlagControlScreen` 继续做逐文件大小/PNG/像素检查，不因换对话框而放宽服务器权威校验；本地图库未动，仍只在内存保留路径与按需预览。r16 修正 r15 文档中把 AWT 当可靠 Windows Explorer 对话框的表述：r15 的 Java `FileDialog` 在用户 Windows 上出现文件夹选择语义，不能稳定完成其设计目标。新增纯 Java `logic/FlagScreenFit`，渲染前将完整 600×384 设计画布等比缩放并居中，鼠标/拖动/滚动/悬停均按同一映射逆变换到设计坐标；未改控件和拖动档位逻辑。
- r17：`config/FlagConfig` 的 19 条 `B.comment(...)` 都改为中文实际说明；`requiredPermissionLevel` 按 r12 之后的权限边界描述为上传新图片及 `/flag` 指令所需等级，不再沿用“每次修改都需要 OP”的旧说法。只改说明和 `mod_version`，不改键名、默认值、范围、访问器、客户端或网络；Forge 自动添加的 `#Range:` 标签仍为英文。已有配置可能保留旧注释，需备份自定义值后让 Forge 重新生成才会出现新说明。
- r21：`src/main/resources/META-INF/mods.toml` 顶层新增 `issueTrackerURL="https://github.com/YutongWind/yutong-flag/issues"`，`[[mods]]` 新增 `displayURL="https://github.com/YutongWind/yutong-flag"`。前者供 Forge 的问题反馈入口使用，后者供模组列表的项目页面使用；两项都只是目标仓库的链接，不新增自动更新检查、发布文件下载、遥测或后台上传。`gradle.properties` 的 `mod_version` 升为 `0.1.0-r21`，由现有 `processResources` 展开进成品元数据。工作区已有 r18～r20 的本地版本标签，本次不复用版本号或标签。README 与发布介绍同步补齐 GitHub 地址及 r21 版本，未改任何 Java、资源行为、语言文本或依赖。
- r22：`logic/FlagViewState`、`FlagViewStore`、`FlagWorldViews` 保存并校验公开的显示快照（身份、维度、杆坐标、图片 ID、完整姿态、朝向、运动计划）；`FlagDirectorySavedData` 增加轻量持久显示缓存，`FlagViewSyncPacket` 广播更新/移除，`ModNetwork` 协议升为 `10`。`client/FlagEntityRenderer` 抽出共用 `FlagShapeRenderer`，原 `FlagEntity` 追踪与阴影路径保留。`client/FlagWorldRenderer` 在 `AFTER_ENTITIES` 仅补画当前维度中未被实体追踪的旗布，协调离散运动、纹理加载与缓存；需要时临时扩展投影远裁剪面、调整该批次的着色器雾参数，最后恢复。杆、底座、顶饰仍是普通方块；不强制加载区块、不改变实体追踪范围或碰撞。详见末尾 r22 记录。
- r23：核心生命周期集中到 `FlagService.ensureCore`／`onCoreLoaded`／`onCoreRemoved`，移除 `FlagStructure`、`StructureShape`、旧塔体红石采样；`PoleBlock` 不再有拆塔回调，`SpecialFlagBlock` 在放置时直接建立系统，右键不再消耗下界之星；`FlagEntity.getRenderY` 回归原版位置插值，`FlagEntityRenderer` 与 `FlagWorldRenderer` 共用纯 `FlagEntityIdentity` 的最小实体 ID 所有权规则，近距仅一个规范实体画布与阴影，远通道在该规范实体未被跟踪时才补画；服务端统一选留一个绑定实体并清理重复项。协议升为 `11`，保留原 NBT、配置键与远景机制。详见末尾 r23 记录。
- r24：`logic/FlagRedstoneSampling` 为纯 Java 算术，`basePower(regular,below)` 合并底座自身六面普通信号与正下方朝上的普通信号，`linkedPower(core,base)` 取核心输入与可选底座输入的最大值并限制在 0～15。`SpecialFlagBlockEntity.measurePower` 仍由核心 BE 统一采样与边沿判断：只有 `core.below()` 是 `ModBlocks.FLAG_BASE` 时才读取该底座的 `surroundingPower` 与 `base.below()` 的朝上信号；否则底座输入为 0。不是分别触发、不新增底座 BE/ticker、不向相邻方块广播电源，装饰拆除不释放核心；删除正在供能的联动底座可使合并输入回零。`FlagRedstoneRule` 仅更新注释，线格式、NBT、GUI 与配置不变。详见末尾 r24 记录。
- r25：`logic/FlagRenderDistance.isWithin(dx,dy,dz,maxRenderDistance)` 是纯 Java 球距离判定，拒绝非有限/溢出偏移，非正上限一律关闭，边界包含在内。`client/FlagWorldRenderer` 每帧读取本地 `FlagConfig.maxRenderDistance()`；非正直接返回，对状态用当前 `renderY` 到相机中心的直线距离筛选，只有半径内且没有规范跟踪实体的旗才加入 `Placement`。因此超限旗不进入 `reachFromCamera`、不触发纹理下载、不估算绘制范围或扩大投影，也不调用 `FlagShapeRenderer`。它不取消对公开状态的遍历或运动插值，不改变服务端 tick、网络同步、核心/底座/杆身方块渲染或近处 `FlagEntityRenderer`/阴影。`FlagConfig` 新增第 20 项 `maxRenderDistance`，COMMON 配置；联机各客户端读各自本地文件。详见末尾 r25 记录。
- r26：仍使用同一 `FlagRenderDistance.isWithin` 与 `client/FlagWorldRenderer` 筛选路径，只把 `FlagConfig.MAX_RENDER_DISTANCE` 的 Forge 生成默认值由 32 改为 72，范围与读取/重载行为不变。默认边界测试同步为 72，并保留任意正半径（含 32、1024）的纯函数测试；没有新增服务端发送、实体追踪或渲染分支。
- r27：`logic/FlagRenderPolicy` 保存有效服务端上限（0～1024）并决定生效半径，离线才回退本地值；`network/RenderSettingsPacket` 与 `event/ConfigEvents` 完成登录及重载下发，`ModNetwork` 协议升 `12`；`logic/FlagRenderLod`、`FlagSoftWave` 的 step 重载与 `FlagShapeRenderer` 按距离用全细节或约 1/4、1/16、1/64 顶点；`FlagEntityRenderer` 与 `FlagWorldRenderer` 共用分级，唯一性扫描和绑定检测去掉每帧临时对象，保留单旗所有权、远投影/雾、贴图与普通运动。
- r28：`logic/PerformanceProbeWindow` 是约 5 秒单线程聚合窗，记录样本间隔、慢/很慢/严重阈值计数及独立工作耗时；阈值可配置，客户端默认沿用帧阈值 33/50/100 ms，服务端 tick 正常基准为 50 ms 而单独使用 60/100/250 ms，避免把大量正常 tick 误报为慢。`client/ClientPerformanceProbe` 在 `FlagWorldRenderer` 的 `AFTER_ENTITIES` 前后及近/远共用 `FlagShapeRenderer` 提交处计时，并在收视图/设置/图片包、解码完成与纹理注册处计数；关闭时零计时/零日志，开启时每报告窗读一次本地性能配置和渲染器/图形模组信息。`logic/ServerPerformanceProbe` 在服务端 START/END 边界采样 tick 间隔与区间耗时，`ModNetwork` 记录公开视图发送和完整图片响应，`CommonEvents` 启停清理。`config/FlagConfig` 新增第 21 项 `enablePerformanceProbe=false`；两套探针独立读取各自本地配置，不新增包、不改变任何渲染或同步决策，详见末尾 r28 记录。r29：完整摘要格式集中于纯 `logic/ProbeLogFormat`，修复客户端四个 LOD 字段错位；两端探针只调用该格式化器，未改变统计值或计时边界。
- `logic/FlagConfig`、`config/yutong_flag/config.toml`：配置与库同根。运行时生成的配置在开发目录 `run/config/yutong_flag/`。

## 状态与同步约定

- 默认旗面位置：绑定特殊杆世界坐标 `(x+0.5, y+2.0, z+0.5)`，高固定 1.5；无图占位宽 1.0，有图时宽 `1.5 * (imageWidth/imageHeight)`（方图宽 1.5）。r09 以杆顶挂点为局部原点，旗布向放置者右手侧局部 +X 展开、向下 −Y 悬挂；旋转、等比缩放、±Z 对称都在该局部空间，世界偏移在该空间外沿世界轴相加。
- 无图时字段仍保留，方便先摆姿态再上传或清图仅清图；`/flag reset` 只复位移动基准并停止，不清图和变换。
- 状态是服务端权威快照：每次操作或刷新返回规范化后的变换、状态与原因。GUI 将原因码本地化显示；命令只返回 0/1。失败静默是保留的原需求。r10 的回显只更新权威快照/结果，不覆盖客户端未提交草稿；可提交时仍由服务端对实际提交值校验并规范化。
- 新移动替换旧目标并保存 `targetY`、`moveSpeed`、剩余 ticks 等权威字段；客户端按同步的起点、终点、时长与已进行 tick 连续线性采样显示，服务端仍是位置权威。服务器保存/加载时保持正在执行的运动；最终 tick 吸附并停止。
- 图片成功后变更记录 imageId 并同步实体属性到跟踪者；客户端 viewer 收到同步向服务端发 ImageRequest，再在客户端缓存登记。未请求成功不会显示伪造的服务器 ID。
- r07：特殊杆拥有四向 `facing`，按玩家放置时的面向取反方向（摇把始终位于放置者右手边）；模型/碰撞及绑定旗面共用该水平基准。朝向写入旗杆记录与旗面 NBT，旧记录缺失时默认 `north`。旗面的世界轴偏移仍按世界轴，图片原始 XY、缩放与用户的 yaw/pitch/roll 相对旗杆基准朝向。
- r08：所有绘制的旗面在固定变换上叠加柔波，固定 3.8 秒周期、深度主摆约 0.12 局部单位并沿自由边渐强；附加底缘左右约 0.04、提落约 0.055 的轻摆以让正面也能看出布料起伏。波浪顶边保持平直固定，颜色亮度范围约 0.72～1.0。没有新增配置项、网络包或服务端逻辑。
- r09：局部桅杆系原点在杆顶挂点，`+X` 飞向放置者右手侧、`+Y` 沿杆向上、`+Z` 朝放置时面对核心的玩家；`facing` 存该右手方向。AB 为局部 `x=0,z=0` 的整条竖边，所有高度保持零位移与零斜率；自由布面在主波上叠加小幅度局部 Y/Z 摆动，窄旗按宽度缩小左右摆幅防止布面折返。旋转顺序仍为核心朝向 → 用户 yaw（局部/桅杆 Y 轴）→ pitch → roll → 等比缩放，位移在外层世界轴。对称枚举 `NONE/HORIZONTAL/VERTICAL/BOTH` 仅交换 UV，NaN 默认无效输入回 NONE；`FlagTransform`、记录 NBT、实体同步数据、快照、样式包和快照回传都携带该字段。协议升至 4，存档字段缺失取 NONE。
- r10：外观增加 `waveAmplitude`（有限、默认 `1.0`、安全上限 `4.0`；实际允许区间由服务端 `minWaveAmplitude`..`maxWaveAmplitude` 校验）。它线性缩放局部摆幅，不改变相位速度或网格。协议升至 5：样式包与快照携带幅度；状态同步追加 `uploadId`，客户端只有匹配自己待上传事务的回执才结束进度。`FlagGuiDraft` 按维度+特殊杆坐标存储与会话同生命周期，不参与服务端存档；`FlagNameTable` 是唯一名称/自动编号所有权来源。重新打开/同步只重绘，不清除草稿。
- r11：草稿的幅度从自由文本改为固定档位索引（`0..3`），四档数值为 `0.0 / 0.5 / 1.0 / 2.0`，对应 `still / breeze / standard / strong`；将指针由左至右统一映射到 `0..3`，边界夹取、相邻档中点归较强档（如 `0.25→微风`、`0.75→标准`、`1.5→强风`），使四档可预测。旧版保存或命令输入的任意合法幅度只按最近档位显示，不自动提交改写；指针按下、拖动或滑条档位变化后草稿才变化，点击“只应用飘扬幅度”才向服务端提交 `2.0` 等档位值。网络协议仍 `5`，不动 `FlagRecord` 的浮点幅度字段。新发行名称用于 `itemGroup.yutong_flag`、GUI 标题、`META-INF/mods.toml` 与发布文档；机器标识继续为 `yutong_flag`，资源目录和现有命令不变。
- r12：协议升为 `6`。GUI/命令数据包用 `ControlTarget(ResourceLocation dimension, BlockPos pos, boolean remote)` 区分本地核心与远程盘；远程授权解析到目标维度，但须玩家手持的控制盘 NBT UUID 与当前位置系统的 UUID 匹配，不另查玩家到目标的距离；本地核心仍要求同维度且在 `maxInteractDistance` 内。`FlagSnapshot` 尾部追加 `canUpload`（服务端按上传 OP 等级计算）与 `redstoneRule`，仍保持 r11 已有前缀字段。名称/身份在目录与核心 BE 之间核对：加载有效核心时以目录已有名称校正 BE，核心 NBT 仍有效但目录缺少其条目时可从 BE 恢复路由；陈旧目录/核心 id 不一致不会被当成同一系统。普通 GUI 操作放开 OP，但新图片上传、命令和本机图库导入保留 OP 校验。
- r13：协议升为 `7`。`OpenControlGuiPacket` 的面板手部字段改按与服务端写入一致的 signed byte 读取（`-1` 表示本地核心、`0/1` 主手/副手），修正远程界面错开面板模式导致底部名称框与绑定功能异常的问题。新增 `FlagRenamePacket(target,newName)` C2S、`FlagRenameResultPacket(target,result,currentName)` S2C；改名回执随后仍有权威状态同步。其余 r12 包结构及图片 `transferId` 关联不变。
- r14：协议升为 `8`。`FlagSnapshot` 在规则后追加本次成功提交的移动输入（`consoleInputs`）和系统记录 UUID（`flagId`），客户端以 UUID 判断是否同一系统、仅更新服务端已提交的字段。`SpecialFlagBlockEntity` 将同样的移动输入写入 `MotionInputs`，旧 r13 核心缺失时回退默认值。成功移动、改名、动画/规则/图片应用、重置、红石触发与核心失效均向其他在线查看者发送定向状态同步；操作者仍收到原操作的请求回执，上传仍只由匹配的 `uploadId` 结束本地进度。未提交草稿不离开客户端，不因同步发包而写入核心 NBT。
- r15：协议升为 `9`。`ImageUploadPacket` 保留 `transferId/target/totalChunks/index/data`，每个分块新增点击“上传并应用”时从草稿解析的 `FlagTransform`（八个浮点姿态/幅度字段及镜像枚举）；其他状态、动作、样式、图库、红石、改名与下载包布局沿用。服务端仍先验证 OP、分块大小/顺序及总字节上限，规范化入库后再在 `FlagService.assignUploadedImage` 校验有效目标、数值、授权和图片存在性，一并写入图片 ID、偏移、缩放、旋转、对称与幅度；任何一步拒绝都不替换已生效的图片或姿态。操作者的成功回执仍由匹配的 `uploadId` 结束进度并采纳已提交字段。未改动任何核心 NBT 标签或规范图库文件格式。
- r16：网络协议仍为 `9`、`ModNetwork.PROTOCOL="9"`，全部数据包与每条核心 NBT/配置字段沿用 r15。变化只在客户端选择窗口、绘制/输入映射和旗面渲染：`entityCutoutNoCull` 以纹理 alpha 裁切、丢弃 alpha 0 像素、保留足够不透明像素并写入不透明深度，不是 translucency 排序；`shadowRadius=0.6F` 恢复原版实体阴影。服务端及世界存档不需要迁移；不从客户端选择框直接传路径到服务端。
- r22：协议升为 `10`。登录与状态变化通过 `FlagViewSyncPacket` 同步可供任意观察者绘制的场景描述，不复用带权限快照；客户端 `FlagViewStore` 拒绝畸形/越界数据、按 UUID 幂等更新并区分维度，退出清理。已由普通实体通道跟踪的旗帜仍由原渲染器绘制，世界空间通道只补缺失的旗布，避免双画、双影。离散运动在客户端按 `FlagMotion.sampleY` 连续采样；服务器权威高度、实际区块加载、存档 NBT 与配置键均未改，不新增区块强制加载或实体追踪距离配置。
- r23/r24：网络协议仍为 `11`，r23 已把 `FlagViewSyncPacket` 等既有包随核心统一所有权调整到该协议；r24 只改变服务端核心采样算术与文案，不增删包、不改字段或顺序，r24 成品沿用协议 `11`。不能把 r24 与协议 `10` 或更早版本混用；建议双端安装同一 r24 成品。
- r25：协议仍为 `11`，线格式与 r24/r23 相同；只新增一个本地客户端渲染配置，不修改世界显示状态的广播条件、携带字段、NBT 或服务端玩法权限。r25 可与协议 11 的 r24/r23 通信，但推荐双端同用 r25。远景半径是各客户端渲染预算，不能由服务端配置文件强制远程客户端执行。
- r26：协议仍为 `11`，不修改 r25 的距离筛选与 r23/r24 的同步、核心或红石。只是本地配置的生成默认值改为 72，并同步注释/测试/文档/版本；已有配置文件中的数值保留，不会自动迁移到 72。
- r27：协议升为 `12`。新增第 15 个 S2C 包 `RenderSettingsPacket`，登录和配置重载时由服务端下发整数 `maxRenderDistance`；客户端只在有效范围更新权威覆盖，退出会话清除，避免下一次登录前沿用旧服设置。它与公开旗面视图、授权快照、NBT、命令和核心逻辑分离；r27 不能与协议 11 或更早的客户端/服务端混用。
- r28：协议仍为 `12`，全部包和核心 NBT/玩法逻辑沿用 r27。r28 只新增默认关闭的本地诊断开关，日志基于各端已发生的事件/耗时聚合；客户端退出/登录清窗口和图形环境缓存，避免跨会话计数泄漏，服务端启停清空。开启时仅客户端可能额外读一次 GL 版本/厂商字符串及已加载模组列表，服务端日志只有人数/目录条目数与聚合性能计数，不记录玩家名、UUID、坐标或路径。探针禁用时不存在统计日志，也不替代 spark/JFR。r29 仍为协议 `12`，未改变探针统计内容；r28 客户端日志缺少第四个 LOD 占位符的问题已修，r29 客户端可连接 r28 服务端，取证推荐两端 r29。

## 配置、资源与安全边界

- 主配置 21 项：8 项基础运动/权限/调试 + `maxOffset`、`minScale`、`maxScale`、`maxRotationDegrees`、`maxImageUploadBytes`、`maxImageDimension`、`maxImagePixels`、`storedImageMaxDimension`、`maxGalleryImages`、`minWaveAmplitude`（默认 0，范围 0～4）、`maxWaveAmplitude`（默认 2，范围 0～4）、r25 引入的 `maxRenderDistance`（**默认 72 格**，范围 0～1024，0 关闭独立远景通道）、r28 引入的 `enablePerformanceProbe`（默认 `false`，无 Forge 数值范围，客户端/服务端各读本地此开关，仅输出约每 5 秒的聚合诊断日志）。**r27 起联机远景半径以服务端配置为准**：服务端登录下发并由配置重载事件再次广播，覆盖客户端此次会话的本地回退值；本地值只用于单人游戏或尚未收到服务端设置时。它只限制独立远景布面，不截断原版跟踪的近距实体。已有配置文件保留已存值，新默认值只用于未显式保存该项的配置。Forge 重载可能让边界小于已存记录幅度；显示安全读取不崩溃，重新提交/仅调幅度时按服务端当前范围校验，命令静默返回 0。
- 默认上传/源 PNG ≤8 MiB、解码宽高 ≤4096、像素 ≤16,777,216；规范最长边 1024（配置最大 2048）。r15 客户端原生多选后不按扩展名筛选，逐个做文件大小（客户端预览上限 64 MiB）、PNG 魔数、可解码尺寸和像素（客户端预览上限 67,108,864 像素）检查，以便宽限预览本机图片；服务端独立按实际配置完整校验且是唯一决定入库/应用的权威。因此本机预览成功不保证超限图能通过服务端上传。
- 规范化不放大，只等比缩小；保留原始画布、透明留边、alpha 256 级。保证整图不裁剪不拉伸。库以规范化后字节的 SHA-256 命名，同图去重；规范名之外文件不列为图库可选条目，`/flag gallery` 只接受单个安全基名，检查父目录确为目标库、普通文件、大小、PNG 真格式后入库。
- 管理员源文件导入后保留原文件；规范文件留在同一 gallery 目录。客户端“服务端图库”只接收 hash ID 列表，再按 ID 请求读取；不存在任意文件读/外网 URL。r15 的“本地图库”完全不同：只在客户端会话保存用户亲自在原生对话框选中的本机路径和当前预览，不将路径发往服务端、不列服务端目录，也不复制图片到任意目录；上传完成后服务端仍按原规则生成/去重一个规范哈希文件。
- 预分配限制常量之外，读取与上传传输有活跃玩家配额、字节预算、分块索引范围/长度/总块数检查、超时清理。服务端不信任客户端给的尺寸、路径、变换、权限或目标状态。
- 调试日志 `debugLogging` 不记录玩家名/UUID；默认关闭。

## 自动测试与验证（本轮实际运行）

环境：Windows，Gradle Wrapper 8.8，固定 Oracle JDK 17.0.8，Minecraft 1.20.1，Forge 47.4.0（ForgeGradle 6.0.54），Mojmap official。r04～r09 的最终构建主要经 `mc_gradle`；r10/r11 及 r12 的排障中部分工具调用停在依赖 transform，改用直接离线 wrapper 后成功，具体命令与结果逐项记录：

| 检查 | 结果 |
| --- | --- |
| 首次更新后 `compileJava logicTest` | BUILD SUCCESSFUL；13 个旧 JUnit 测试通过；编译只报 Mojmap 1.20.1 的 ResourceLocation/String 构造及 FML 上下文弃用提示，无错误 |
| 增加结构文法和图库测试后 `logicTest` | **BUILD SUCCESSFUL；15 tests found / 15 successful / 0 failed** |
| 结构测试 | 4 段与 5 段（两根加高杆）成立；缺少加高杆、缺少顶饰、顺序错误、POLE 中间空气/异种方块、底座缺失、特殊杆位置错误均拒绝 |
| 图库测试 | 只列出两个合法 64位小写hex规范 PNG，排序稳定；大写名、非规范短名、源 PNG、`.tmp`、错误后缀、不存在目录均不计入 |
| PNG 测试 | 透明、半透明、不透明 alpha 保留；错误 magic、超字节/尺寸拒绝；角度归一化 |
| 运动与限流测试 | 上下计划、终点吸附/无越过、零距离、保存状态异常停止、范围/NaN校验；每玩家滑窗、过期、清理、拒绝不扣费 |
| 绑定前 `runServer -PsmokeTicks=100`（无 `--offline`） | BUILD SUCCESSFUL；Forge 47.4.0 加载，Done (2.356s)，到 100 tick 由开发冒烟处理器停服并保存；实际生成 `run/config/yutong_flag/config.toml`，Forge 报告首次补全默认键，r04 元数据在 classpath 源集可见 |
| 首次尝试 `runServer --offline` | 240 秒工具超时，未进入服务器 JVM（未写出新日志）；去掉离线参数重试成功。不是模组运行时异常，保留作为工具/环境注意项 |
| 四份模型 JSON 静态检查 | 元素数 15/8/1/10，全部有六个面；核心包围盒、旋转角度和原 `.bbmodel` 对照；所有模型引用的贴图路径由构建资源检查 |
| 最终 `build` 与 jar 内容核对 | 见本文件末尾“最终构建记录”；以那一次成功结果为准 |
| r07 `logicTest` | **18 tests found / 18 successful**；新增每服务端 tick 等距与小数 tick 客户端线性采样测试，见末尾 r07 记录 |
| r07 `build` / `runServer` | 构建成功，成品 139,457 字节 / 108 条目；专用服务端冒烟 100 tick 正常停服，详见末尾 r07 记录；真实客户端视觉交互未自动验收 |
| r08 `logicTest` / `build` | **25 tests found / 25 successful / 0 failed**；构建成功，成品 143,941 字节 / 110 条目，详见末尾 r08 记录 |
| r08 `runServer` | 首次带 `--offline --info` 的尝试停在 Gradle 依赖 transform；去掉这些参数重试后 BUILD SUCCESSFUL in 33s，80 tick 正常停服保存，详见末尾 r08 记录 |
| r09 `logicTest` / `build` | **30 tests found / 30 successful / 0 failed / 0 skipped**；`mc_gradle build --offline --no-daemon --info` BUILD SUCCESSFUL in 13s；成品 148,407 字节 / 111 条目，详见末尾 r09 记录 |
| r09 `runServer` | `mc_gradle runServer --no-daemon --console=plain -PsmokeTicks=80` BUILD SUCCESSFUL in 30s；Done (2.418s)，80 tick 后停服并保存三个维度，无模组异常，详见末尾 r09 记录 |
| r10 `logicTest` / `build` | 首次 47/48 通过，唯一失败是测试对已移除旗再重命名的返回期望写成 `null`，实际为 `UNKNOWN_FLAG`；修正期望并整理循环/size 断言后重跑；最终 **48 tests found / 48 successful / 0 failed**；工具再次停在依赖 instrumentation 后改直接 wrapper 后台运行，退出码 0，BUILD SUCCESSFUL in 12s，详见末尾 r10 记录 |
| r10 `runServer` | 工具等待超时未启动到服务器；直接 wrapper 运行 32s 返回 0，Done (2.942s)，80 tick 后停服并保存三个维度，无模组异常，详见末尾 r10 记录 |
| r11 `logicTest` / `build` | 首次直接 wrapper 测试 52/53，失败为中点档位期望写反；修正测试期望后最终 **53 tests found / 53 successful / 0 failed / 0 skipped**，离线单 worker 构建退出码 0，BUILD SUCCESSFUL in 19s；成品 169,116 字节 / 121 条目，详见末尾 r11 记录 |
| r11 `runServer` | 工具等待及普通连接预检未进入服务器；直接 wrapper 设短连接超时后运行退出码 0，BUILD SUCCESSFUL in 29s，Done (2.412s)，80 tick 后停服并保存三个维度，无模组异常，详见末尾 r11 记录 |
| r12 `logicTest` / `build` | 首次新增测试曾因规则层直接引用 Minecraft NBT 而无法在纯 JVM 测试运行，拆出 `FlagRedstoneNbt` 后初步 56/56；随后修复红石首 tick 基线、边沿判定及非 OP 上传界面，最终经 `mc_gradle build --offline --no-daemon --console=plain` **BUILD SUCCESSFUL in 13s，57 tests found / 57 successful / 0 failed / 0 skipped**，成品 204,739 字节 / 135 条目，详见末尾 r12 记录 |
| r12 `runServer` | 最终版经 `mc_gradle runServer --no-daemon --console=plain -PsmokeTicks=100` **BUILD SUCCESSFUL in 32s**，Done (3.034s)，100 tick 后停服并保存三个维度，无模组异常；仅是专用服务端加载/停服冒烟，不等同真实红石或客户端验收 |
| r13 `logicTest` / `build` | 首次工具冒烟停在 daemon 启动，终止本次卡住进程；显式 JDK17 离线 `logicTest` 57/57，随后 `build` **BUILD SUCCESSFUL in 10s**，10 tasks（5 executed、5 up-to-date），57/57，成品 211,421 字节 / 137 条目，详见末尾 r13 记录 |
| r13 `runServer` | 首次普通连接启动停滞，终止本次进程后离线单 worker 成功，**BUILD SUCCESSFUL in 30s**，Done (2.615s)，100 tick 后停服并保存三个维度，无模组异常；无玩家自动验收，不等同真实红石或客户端实测 |
| r14 `logicTest` / `build` | 离线单 worker 构建退出码 0，**63 tests found / 63 successful / 0 failed**，BUILD SUCCESSFUL in 13s；成品 217,205 字节 / 139 条目，详见末尾 r14 记录 |
| r14 `runServer` | 最终版离线单 worker 冒烟退出码 0，**BUILD SUCCESSFUL in 33s**，Done (2.389s)，100 tick 后停服并保存三个维度，无模组异常；无真实玩家或红石布置，详见末尾 r14 记录 |
| r15 `logicTest` / `build` | 首次新增本地图库测试 68 项中 2 项失败（测试期望与既有“选择优先保留已有项”语义不符），修正测试后最终离线单 worker 构建退出码 0，**68 tests found / 68 successful / 0 failed / 0 skipped / 0 aborted，16 容器成功**，BUILD SUCCESSFUL in 14s，成品 222,637 字节 / 141 条目，详见末尾 r15 记录 |
| r15 `runServer` | 最终版离线单 worker 冒烟退出码 0，**BUILD SUCCESSFUL in 29s**，Done (2.254s)，80 tick 后正常停服并保存三个维度，无模组异常；无真实玩家选图/上传，详见末尾 r15 记录 |
| r16 `logicTest` | 新增 7 项窗口适配及回传解码测试；直接离线 wrapper 最终 **75 tests found / 75 successful / 0 failed**，BUILD SUCCESSFUL in 2m 5s；只保留既有弃用警告 |
| r16 `build` | 用短网络超时避免 ForgeGradle 环境探测卡住，离线单 worker 最终退出码 0，**BUILD SUCCESSFUL in 15s；75/75 tests 成功**，成品 230,075 字节 / 144 条目，详见末尾 r16 记录 |
| r16 `runServer` | 最终版离线单 worker 冒烟退出码 0，**BUILD SUCCESSFUL in 30s**，Done (2.622s)，100 tick 后正常停服并保存三个维度，无模组异常；没有真实玩家窗口或光影客户端，详见末尾 r16 记录 |
| r21 `logicTest` / `build` | 仅元数据补齐的既有验证：75/75，BUILD SUCCESSFUL in 13s，十项任务五项执行；按小改边界未运行服务端冒烟，详见末尾 r21 记录 |
| r22 `logicTest` / `build` | 显式 JDK 17 离线单 worker 构建退出码 0，**BUILD SUCCESSFUL in 11s**；`logicTest` **84 tests found / 84 successful / 0 failed / 0 skipped**、19 个测试容器成功；成品 **254,607 字节**，详见末尾 r22 记录 |
| r22 `runServer` | 显式 JDK 17 离线单 worker 退出码 0，**BUILD SUCCESSFUL in 27s**，`Done (2.481s)!`，100 tick 后停服并保存三个维度；日志未发现异常或模组报错，无真实客户端玩家，详见末尾 r22 记录 |
| r23 `logicTest` / `build` | 显式 JDK 17 离线单 worker 最终完整构建退出码 0，**BUILD SUCCESSFUL in 10s**；`logicTest` **85 tests found / 85 successful / 0 failed / 0 skipped**，20 个测试容器成功；成品 **250,536 字节 / 148 条目**，详见末尾 r23 记录 |
| r23 `runServer` | 最终成品同源码离线单 worker 退出码 0，**BUILD SUCCESSFUL in 26s**，`Done (2.439s)!`，100 tick 后停服并保存三个维度；最终 `latest.log` 8,161 字节，`Exception|ERROR` 匹配 0，详见末尾 r23 记录 |
| r24 `logicTest` / `build` | 显式 JDK 17 离线单 worker `logicTest` 首轮新增断言 87/88 通过，修正测试对重叠供电的预期后重跑 **88 found / 88 successful / 0 failed**；最终完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s**，成品 **251,553 字节 / 149 条目**，详见末尾 r24 记录 |
| r24 `runServer` | 最终源码离线单 worker 退出码 0，**BUILD SUCCESSFUL in 25s**，`Done (2.438s)!`，100 tick 后停服并保存三个维度；`latest.log` 8,226 字节，`Exception|ERROR` 匹配 0，详见末尾 r24 记录 |
| r25 `logicTest` / `build` | 显式 JDK 17 离线单 worker `logicTest` 退出码 0，**BUILD SUCCESSFUL in 9s**，92/92 通过；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s**，92 found / 92 successful / 0 failed，成品 **252,636 字节 / 150 条目**，详见末尾 r25 记录 |
| r25 `runServer` | 最终源码离线单 worker 退出码 0，**BUILD SUCCESSFUL in 26s**，`Done (2.601s)!`，100 tick 后停服并保存三个维度；`latest.log` 8,913 字节，`Exception|ERROR` 匹配 0；生成配置核对 `maxRenderDistance = 32`、范围 0～1024，详见末尾 r25 记录 |
| r26 `build` | 显式 JDK 17 离线单 worker 退出码 0，**BUILD SUCCESSFUL in 11s**，21 个测试容器成功、**92 found / 92 successful / 0 failed**；成品 **252,636 字节 / 150 条目**，仅改默认值与相关文档，**用户要求不冒烟**，详见末尾 r26 记录 |
| r27 `logicTest` / `build` | 显式 JDK 17 离线单 worker `logicTest` 退出码 0，**BUILD SUCCESSFUL in 7s**，**98 found / 98 successful / 0 failed**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s**，98/98 通过，22 个容器成功，成品 **257,983 字节**，详见末尾 r27 记录 |
| r27 `runServer` | 最终源码离线单 worker 退出码 0，**BUILD SUCCESSFUL in 26s**，`Done (2.547s)!`，100 tick 后正常停服并保存三个维度；`latest.log` 8,606 字节，关键行无异常，Java 进程已退出。只是专用服务端加载/保存烟测，不是性能或真实配置往返验收，详见末尾 r27 记录 |
| r28 `logicTest` / `build` | 先导显式 JDK 17 离线单 worker `logicTest` 退出码 0，**BUILD SUCCESSFUL in 8s**，102 found / 102 successful / 0 failed；服务端冒烟发现沿用帧阈值会误报正常 tick 后，为探针窗加入可配置阈值并新增第 103 项；校对日志标识后最终完整离线 `build` **BUILD SUCCESSFUL in 11s**，**103 found / 103 successful / 0 failed**，23 个容器成功，成品 **269,454 字节 / 157 条目**、SHA-256 `17237DD013DBBB4E1F0539B9ECF665B3E2C81A42A405F49FF74A5D30E6543F18`，详见末尾 r28 记录 |
| r28 `runServer` | 最终源码离线单 worker 临时 `enablePerformanceProbe=true`、`-PsmokeTicks=140` 退出码 0，**BUILD SUCCESSFUL in 30s**，`Done (2.949s)!`，正常保存三个维度；实际输出 `[yutong-flag-probe/]: server … tickIntervals=101 tickRate=20.0 … slowGap>=60/100/250ms=4/0/0 …`，`latest.log` 8,689 字节，`Exception|ERROR` 匹配 0，Java 残留 0；无真实玩家或客户端，详见末尾 r28 记录 |
| r29 `build` | 显式 JDK 17 离线单 worker 完整 `build` 退出码 0，**BUILD SUCCESSFUL in 11s**，**106 found / 106 successful / 0 failed / 0 skipped**；成品 **270,330 字节 / 158 条目**，SHA-256 `2513E793D3A5D2817138A513F44A189FD9772602CE3DFCE0C7FF95D032B64CB7`。新增 `ProbeLogFormatTest` 三项真实整行格式化核对，未重跑服务端冒烟或真实客户端，详见末尾 r29 记录 |

以上为阶段性记录；最终一次 `build` 与 `runServer` 的结果见下方最终构建记录。

`runServer` 日志里首次配置的 Forge `Incorrect key ... corrected from null to default` 是首次创建 ForgeConfigSpec 新文件时的正常补全键提示，随后正常启动、运行 tick 与停服，不是启动失败。`yutong_flag (version 0.1.0-r03 -> 0.1.0-r04)` 为 Forge 读取开发运行旧缓存清单版本与 classpath 新资源时的差异提示；最终 jar 用 `mods.toml` 解包检查版本。

### 未自动验证/需要真实客户端手工验收

- 本环境没有完成带真实 OpenGL 窗口的游戏客户端手工验收。因此不声称已肉眼确认四段在光影、Sodium/Embeddium、资源包或不同 GUI Scale 下的外观；逻辑与编译通过不等于像素级视觉效果已验收。
- FileDialog 原生系统文件框、鼠标键盘输入与鼠标悬浮预览、文本输入在不同 OS 上的实际体验未自动化；本机 Java/OS 正常支持 AWT FileDialog，界面逻辑已编译。
- r15 的 `FileDialog.setMultipleMode(true)` 调用与返回 `File[]` 收集/校验/入队已编译、成品字节码已核对，但**未由本代理在真实 Windows/macOS Minecraft 窗口实际点选多张照片，也未肉眼验收新增四行按钮在不同 GUI Scale/中英文下的排布、滚动与截断**。不同系统的原生窗口按键/拖选行为属于平台 UI，不在纯 JVM 列表测试范围；请用真实客户端验收并保留异常日志。
- 两名真实玩家之间上传/下载的实际带宽、图片缓存内存压力、透明混叠的视觉质量未用客户端压力测试验证。服务端加载和纯逻辑已验证；没有伪造“全流程已实测”的结论。
- 旋转顺序/绕中心合成与包围盒保护为代码审查及矩阵数学检查；模型在世界中挂旗位置的具体美观程度需游戏内确认。
- 非等比三轴缩放没有实现，这是遵循“保持比例、缩放只改变大小”的取舍；若未来要求不同比例拉伸，需要先重新确认与不拉伸规则的关系。
- r10 的独立创造页签图标与排列、重排后 GUI（尤其预览右侧镜像按钮和左下幅度框）、重新打开后的草稿恢复、图库轮换真实点击、可调幅度实际观感与不同 GUI Scale 未由本代理实机验收；仍须真实客户端操作观察。逻辑测试不等同网络两端集成测试。
- r11 的滑块实际鼠标拖动/松手吸附/滚动与键盘操作、四档标签与当前档位读数在真实分辨率及 GUI Scale 下是否重叠、中文/英文创造页签和内容摘要里作者/许可的可见呈现、个人使用许可的展示与发布页呈现未由本代理实机验收。滑块类与档位纯逻辑已编译并有 53 项自动测试覆盖，但不能据此声称用户已在实际游戏里拖动验收。
- **r12 需要真实客户端/世界验收**：控制盘图标与名称、面板底部名称框/绑定按钮、主界面新增红石入口、红石规则页两行动作/四个数字框/结果文字在不同 GUI Scale 或中英文下的排布，均未由本代理实机肉眼确认。边沿触发纯逻辑及离线构建已验证，但**未在真实 Forge 世界摆塔接红石比较器/拉杆/红石块、逐 tick 验证所有供电面、跨维度远程盘、手持绑定、拆塔重置、NBT 重启恢复或 r11 旧世界迁移**；这些路径只做源码审阅和编译。服务端冒烟没有玩家连接或自动布置测试塔，不应当作端到端功能已实测。测试世界请备份，分别验证上升沿、持续通电、下降沿、中间电平、停止、拆塔后新核心和重启。
- **r13 验收边界**：用户报告 r12 的紫黑材质、无法绑定/填名和红石不触发；r13 针对根因修改并通过纯规则回归、完整编译、成品资源/字节码核对与专用服务端冒烟。**未在本环境用真实用户 r12 世界或真实客户端复测三个故障的修复效果，也未实机点击改名按钮检查中英文/不同 GUI Scale 的排布**。仍须用真实世界确认物品图标、普通右键开界面、Shift+右键任意塔段、底部名称框输入/提交/留空解绑、跨维度远程操作、改名/占用重试，以及底座/核心/杆/顶饰各供电源的升降沿。离线服务端没有玩家连接或测试塔，不能宣称上述交互已经实机通过。
- **r14 验收边界**：用户确认 r13 的材质、绑定/填名与红石已可用，新反馈是控制盘与核心 GUI 所填信息要对应并互相更新、底座正下方接红石无反应。r14 的权威数据采纳、未提交草稿保留及下方输入聚合仅做纯逻辑测试；输入方向对照本地 Mojmap `RedStoneWireBlock.getSignal` 字节码，普通/直接信号查询仍走真实 Minecraft 方法，但**未在真实双客户端/专用服务端用两名玩家同时操作，也未自动搭建真实世界红石回路验收 r14 的最终效果**。需备份后实机验证：核心移动/停止/重置/姿态/幅度/图库/规则各提交一次，控制盘立即随之变化，反向同样生效；重新打开与改名后依然一致，失败或只应用部分字段不污染其他草稿；底座下方红石线通断分别触发上升与下降沿。不得把编译与冒烟写成已完成真实世界多人验收。
- **r15 验收边界**：用户反馈本地 PNG 加载体验需改原生多选、本地/服务端图库应分开，并质疑服务端目录多出的复制图片。r15 已通过本地图库纯逻辑测试、完整构建、成品元数据/资源/网络协议核对和专用服务端冒烟；**未用真实玩家完成多选→本机预览→轮换/移出→OP 上传→另一界面采纳的端到端实机流程，也未测多人上传中同时修改姿态、拒绝/超时/重试与真实客户端内存占用**。服务端保留原名导入源与规范化哈希缓存是 r06 已文档化行为，r15 不删改既有目录；真实误操作或运行异常需真实客户端与服务端日志才能进一步诊断。
- **r16 验收边界与实机反馈**：用户截图中 r15 的选图按钮弹出“选择文件夹”，且要求 x4 逻辑分辨率适配、旗面在光影下产生非透明实体投影；r16 修改三处并做纯逻辑/构建/冒烟核对。**本代理未打开并点击真实 WinForms 对话框，未在真实 OpenGL 客户端肉眼验证各 GUI Scale/中英文布局或拖动四档滑块，也未进带光影的世界检查阴影贴图**。Windows PowerShell 脚本已由 PowerShell AST 语法解析 0 错误，Java 编译/成品类及常量核对；未直接执行自动弹窗以避免干扰桌面。`FlagDialogSelection` 验证的是回传解码，不冒充 OS 对话框自动化。真实光影是否将裁切网格纳入其阴影通道由光影实现决定，本模组只提供标准非透明裁切类型、保留法线/顶点与正阴影半径，不承诺特定光影包效果。需要用户在 r16 客户端复测：点击添加出现文件窗口、Ctrl/Shift 多选、取消、中文/空格路径，x4 下完整显示且四档滑块/右侧四行能点击拖动，光影中为镂空/不透明区域产生期望的影子。
- **r22 验收边界与已知范围**：用户要求像 MTR 的轨道渲染一样远处仍可看见旗帜实体。r22 的实际验证为纯逻辑/网络编码回归、两轮编译、完整构建、成品类核对和专用服务端冒烟；**本代理未启动真实 OpenGL 客户端远眺、未肉眼确认不同距离下的轮廓、动画、遮挡与雾效果，也未自动验证真实玩家跨维度/重连时的远端同步**。远距通道只补画加载区块中已经激活的有效旗帜**旗布**；旗杆、底座、顶饰仍由普通方块渲染，未加载区块不生成旗面、不强制加载。近处仍由原实体渲染并提供原版投影；远景补画使用独立无雾批次，不承诺所有光影/第三方渲染器兼容，也不改变小地图或其他模组对实体的可见性。若有视觉异常，请记录双方版本与协议、距离、视角、光影/渲染模组、截图和日志。
- **r23 验收边界与已知范围**：升旗双旗的修复依据用户 r22 截图与源码审阅，统一了近距实体所有权、位置插值与远距补画条件；**本代理未在带 Complementary/Reimagined/Embeddium 等模组的真实 OpenGL 客户端里重现并肉眼确认修复后的升旗全过程**。自动测试覆盖规范所有者选择、空/多实体/离场接管等纯逻辑；渲染集合/阴影路径与网络同步经编译、成品核对，不等于实机或双客户端集成验收。核心重构也未用真实旧世界自动遍历验证；旧核心若仍在且保存了有效 `FlagSystem`，可在缺少装饰时恢复，曾因旧版拆塔而被清空的记录没有可供恢复的数据。装饰破坏不再影响核心，核心自身的破坏、区块卸载、区块未加载及 `/kill` 删除实体语义仍受 Minecraft 生命周期约束；新建/加载核心自动生成或修复唯一实体，不强制加载远处区块。新红石只读核心邻接信号，旧档的塔体规则保留但需按新输入来源重测；建议备份世界后分别实机确认裸放核心、加装/拆除装饰、升起/停止/重置、服务器重启、手持控制盘仅绑核心，以及核心六面的上升/下降沿。
- **r24 验收边界与已知范围**：用户确认 r23 后指出底座红石接收被一并移除，要求只恢复底座的接收能力，使核心和紧贴其下的底座都能作为输入。r24 的自动验证是纯算术/零交叉规则回归、编译、完整构建、成品类与资源核对及专用服务端冒烟；**未在真实 Forge 世界自动布置红石回路，也未开客户端手动测试**。应备份世界后实机确认：带或不带装饰时核心六面输入；仅紧贴正下方的底座接收侧面/上方的供能方块，以及底座下方红石线经朝上信号给底座；底座单独供电能触发上升沿，核心供电持续期间再给底座供电不重复触发上升沿；两处都断电才回零并允许下一次触发；拆除或更换供能底座、拆除核心及持续供电/零间电平变化符合规则；“重置”只移动旗面不重置边沿状态。纯函数测试不能替代真实方块更新顺序、信号强度或 NBT 重载测试，旧存档规则仍由核心保存。
- **r25 验收边界与已知范围**：本版结论来自静态代码审阅、纯距离函数回归、编译/打包和服务端开发冒烟，**没有对用户的服务端做 JFR/Spark/MSPT 采样，也没有真实 OpenGL 客户端性能实测**。默认 32 格只限制独立远景补画的球半径（相机到当前渲染的旗面挂点），不限制原版跟踪的近距实体；联机时读取各客户端自己的配置，专用服务端修改同名项不会限制玩家。超距仍在每帧遍历轻量状态并对移动状态采样高度，但不会构建/提交其布面、请求纹理或扩大远投影；服务端仍向在线客户端同步轻量显示描述，半径本身不会减少登录/更新数据包。若单人或联机仍卡，请用实际 F3 FPS、光影/实体负载、服务端 MSPT 或 spark 等定位，不要仅凭动画迟缓判定为服务端逐帧绘制；未对所有光影/第三方渲染器作兼容保证。
- **r26 验收边界**：本版只修改新配置默认值及其测试/注释/版本/文档，92 项测试与离线构建通过。按用户“这是小改动、不用冒烟”的要求，**未运行服务端冒烟或真实客户端**，因此不声称已观察生成的新文件实际值或默认 72 格的游戏内画质/性能；默认值由 Java 常量与自动测试核对。既有配置文件保留原值，升级不会自动从 32 改到 72；需要新默认效果时手动修改自己的客户端配置。没有服务端数据采样或帧率基准，也不改变 r25 的客户端预算/性能边界。
- **r27 验收边界**：已对服务端权威距离、非法值与离线回退、LOD 档位/顶点计数/采样一致性和缓冲区边界作纯逻辑回归，编译打包和专用服务端冒烟成功；**未用真实 Forge 客户端验证登录及 `/reload`/配置重载的端到端画面变化，未测客户端 FPS、GPU 帧时间或服务端 MSPT**。用户日志可确认此次运行加载 r25，不能据此断言所有卡顿均由本模组造成；Oculus、Embeddium、Distant Horizons 等同时加载时，光影/渲染兼容与性能应以隔离测试为准。网速/上传、实体与方块负载、客户端原版追踪范围等仍需分别排查；LOD 是降低网格成本，不保证消除卡顿。
- **r28 验收边界与后续实测**：已审阅服务端广播/图片响应、客户端近远旗布提交/LOD、纹理解码注册与会话生命周期，并完成探针窗口纯逻辑回归、离线构建和**实际开启探针的专用服务端**冒烟。没有运行真实 OpenGL 客户端、Oculus/Complementary/Euphoria/Distant Horizons 环境、真实联机网络或用户服务器，故**没有客户端探针实机样例、联机帧率对比或 MSPT/Spark/JFR，也没有证实已找到卡顿根因或修复它**。请双方用同一 r28 成品；分别在客户端与服务器各自本地配置临时开启探针，复现升旗/多旗飘扬后收集两端记录器 `yutong-flag-probe`（行内为 `[yutong-flag-probe/]`）的日志及所用光影/地平线配置。客户端总帧时大而远/近提交极小指向其他帧阶段或GPU，上传或收包尖峰才继续查相应链路；服务端 tick 落后而客户端正常则优先查服务端整体负载。CPU提交计时不等于GPU执行完成时间，tickWork也不等同于本模组独占耗时，首窗可能含启动抖动。

## 版本与发布记录

- **0.1.0-r26**：将客户端独立远景绘制的 `maxRenderDistance` 生成默认值由 32 格提高到 **72 格**，范围仍 0～1024、0 关闭；筛选、服务端、近距实体、GUI/命令/红石/NBT 均不变，协议仍 `11`。92 项自动测试通过，离线完整构建成功；按用户要求不跑冒烟，已有配置保留原值，详见末尾 r26 记录。
- **0.1.0-r27**：联机远景半径改为服务端权威，登录与配置重载下发，本地值仅离线回退；按距离使用全细节/约 1/4、1/16、1/64 顶点波浪网格，近远路径统一分级并减少临时分配。协议升 `12`，双端必须同用 r27。98 项测试通过，离线构建和 100 tick 专用服务端冒烟成功，真实客户端性能未实测，详见末尾 r27 记录。
- **0.1.0-r28**：新增默认关闭的 `enablePerformanceProbe`（第 21 项 COMMON 配置），客户端分项记录渲染帧/旗布提交/选旗/LOD/图片/网络，服务端记录 tick 间隔/工作区间/视图和图片响应；阈值独立避免正常 50 ms tick 被误判，服务端实际启用探针冒烟成功。协议仍 `12`，不改玩法、渲染/同步决策、NBT或输出历史jar；103 项测试通过，真实客户端与用户服务器性能诊断仍待收集，详见末尾 r28 记录。
- **0.1.0-r29**：修复 r28 客户端探针第二行日志缺少第四个 LOD `%d` 导致 Long 参数全部错位并崩渲染线程的问题；新增纯 `ProbeLogFormat` 与三项整行格式回归。保持协议 `12`、21 项配置、渲染/同步/动画不变，106 项测试、离线构建成功；不能把修复诊断日志崩溃当作修复飘扬卡顿，详见文末 r29 实测记录。
- **0.1.0-r25**：针对远景动画卡顿给独立世界空间旗布通道加本地可配置上限 `maxRenderDistance`，默认 32 格、范围 0～1024，0 关闭；超距不建布面、不请求贴图、不扩大远投影，近距原版实体路径与服务端同步机制保持。协议仍 `11`，只新增客户端读取的 COMMON 配置项，不改 NBT/权限/命令/GUI。92 项自动测试通过，完整构建与 100 tick 服务端冒烟成功并核对生成默认值；无真实客户端性能基准，详见末尾 r25 记录。
- **0.1.0-r24**：保留 r23 核心独立系统与单旗绘制，仅恢复底座红石输入。直接紧贴核心正下方的 `flag_base` 读取自身六面及正下方朝上的信号，与核心六面取最大值，合并为同一路输入共用一次零交叉边沿检测；不恢复整塔聚合，不新增底座 BE/独立规则/配置/NBT/网络包。协议仍 `11`，与 r23 线格式相同，建议双端更新 r24。88 项测试通过，完整构建与 100 tick 专用服务端冒烟成功；真实世界红石连接尚待手工验收，详见末尾 r24 记录。
- **0.1.0-r23**：修复升旗双旗：近距每个核心只由一个规范旗面实体负责旗布和阴影，统一用原版位置插值，远通道仅在规范近距实体未追踪时补一面；服务端创建、加载、同步时选留一个绑定实体并清理重复。旗帜系统收敛为核心：放下即建立并生成旗面，无需四段塔形、下界之星或激活；底座/普通杆/顶饰纯装饰，破坏装饰不影响核心；只有核心承载、保存、释放完整系统；红石只采样核心六邻，远程盘只绑定核心。协议由 `10` 升到 `11`，两端须同时更新。85 项测试通过，最终完整构建、100 tick 专用服务端冒烟与成品解包通过；真实光影客户端升旗验证尚待实机，详见末尾 r23 记录。
- **0.1.0-r22**：新增 MTR 思路的独立世界空间远景旗布绘制：服务端持久化并同步公开显示快照，客户端仅补画当前维度未被实体跟踪的旗面，按需扩展远裁剪面并绕过该批次雾距；近处原渲染路径和阴影保持，不重复绘制。不强制加载区块、不改变碰撞、运动规则、命令、GUI 或配置。协议由 `9` 升为 `10`，客户端与服务端必须同时更新；新增 9 项远景状态/存储回归，共 **84 项通过**；完整构建和 100 tick 服务端冒烟成功，真实客户端远眺尚未实机验收。详见末尾 r22 记录。
- **0.1.0-r21**：补齐 Forge 元数据中的项目主页 `displayURL` 与问题反馈 `issueTrackerURL`，均指向公开 GitHub 仓库及 Issues；发布介绍填写 GitHub 地址，README 中英双语同步版本与链接说明。不改 Java、客户端/服务端行为、配置、资源文本、许可证或存档；协议仍 `9`，与 r17 的协议号相同。75 项自动逻辑测试通过，完整构建成功；按纯元数据小改动边界不执行服务端冒烟，游戏内链接点击未由本代理实机操作。详见末尾 r21 记录。
- **0.1.0-r17**：配置文件的 19 条英文说明翻译为中文，并修正权限说明以符合当前仅上传新图与命令要求 OP 的规则。只改注释字符串和版本号，网络协议仍 `9`，配置键、默认值、范围、行为与存档不变；75 项自动测试全通过，完整构建成功。按用户约定此类纯文本小改动不执行服务端冒烟。详见末尾 r17 记录。
- **0.1.0-r16**：Windows 原生文件选择改用 WinForms `OpenFileDialog` 真多选（macOS 原生 AWT、其他桌面 Swing 备用）；控制台按当前逻辑视口等比适配并逆变换鼠标/拖动，解决 x4 过大；旗面改为 alpha 裁切非透明类型并恢复实体投影半径。网络协议仍 `9`、无数据迁移；新增 7 项适配/解码测试，总计 75 项；成品 230,075 字节。详见末尾 r16 记录。
- **0.1.0-r15**：新增原生多选客户端会话本地图库，与服务端共享图库列表/操作分离；保留本机源文件，不复制、不上传直到显式上传。修正“上传并应用”只换图不提交草稿的问题：每块携带点击时捕获的完整姿态/镜像/幅度，服务端完成校验后原子写入图片与完整外观。服务端原名源 PNG 与哈希规范缓存的重复原因已说明，不删除用户现有文件。协议升为 9，新增 5 项本地图库纯逻辑测试，总计 68 项；成品 222,637 字节。详见末尾 r15 记录。
- **0.1.0-r14**：核心控制台与绑定控制盘共享权威状态，提交成功实时同步另一界面与其他查看者；服务端保存上次成功提交的移动输入，只更新发生变化的已提交字段，不覆盖其他未提交草稿。补齐底座正下方方块的向上红石输出读取，并入塔体最高信号与零交叉边沿判定。协议升为 8，新增 6 项纯逻辑测试，总计 63 项；成品 217,205 字节。详见末尾 r14 记录。
- **0.1.0-r13**：修复 r12 反馈的控制盘紫黑丢失材质、无法绑定核心或填写名称、红石失灵；红石按塔体每格相邻六面普通/直接信号聚合，控制盘支持对任意塔段 Shift+右键绑定及统一界面按名绑定；主界面系统名旁新增原地改名按钮，保留 UUID、绑定、外观、运动与规则。协议升为 7，r12 存档/配置沿用。详见末尾 r13 记录。
- **0.1.0-r12**：每座核心用自己 BE 的 NBT 保存整面旗和红石规则，拆除即释放并重置；新增塔体聚合信号的零交叉边沿控制、远程控制盘物品与 UUID/按名绑定、统一核心控制台与红石页，仅上传新图仍强制 OP。协议升为 6，旧 r11 旗系统启动迁移。详见末尾 r12 记录。
- **0.1.0-r11**：GUI 飘扬幅度输入改为四档固定吸附滑块（静止/微风/标准/强风），旧幅度只按最近档显示且不自动改写；正式中英文名称、作者邮箱与发布介绍；以自拟个人使用许可声明个人非商业使用、禁止未经授权的修改及服务器使用，并将许可原文打包进成品。沿用协议 5 与存档格式。详见末尾 r11 记录。
- **0.1.0-r10**：最后收尾。新增使用所提供图标的独立创造页签；GUI 数值/方向/镜像/幅度草稿在重开与同步间保留，图库选择由易错下标改为规范 ID 身份，上传回执绑定传输 ID；幅值独立可调并同步持久化，增加 `/flag wave`；抽出名称表并加强损坏/重复记录恢复、拆除清理、已加载失效对账与真实 `/kill` 保留语义。协议升至 5，旧存档默认幅度 1。详见末尾 r10 记录。
- **0.1.0-r09**：用户实机确认 r08 柔波后要求微调：AB 杆侧整条固定、风由桅杆侧 AB→CD；波形定义在桅杆局部系内，随核心朝向和绕杆 Y 旋转整体转动；旋转/缩放枢轴改到杆顶挂点；新增 GUI 左右/上下镜像、`/flag symmetry` 命令与持久化/同步；修正实体正面随放置方向朝向玩家。协议升至 4，旧存档兼容。详见末尾 r09 记录。
- **0.1.0-r08**：客户端柔波原型，32×24 细分网格、固定相位/幅值/约 3.8 秒周期；所有显示旗面自动生效，独立于权威升降与用户变换。仅客户端视觉，不改协议（仍为 3）、存档或配置；需 r08 客户端才可见。详见末尾 r08 记录。
- **0.1.0-r07**：特殊杆按放置方向确定朝向，摇把处于放置者右手；模型、碰撞形状、绑定旗面及用户的旋转随该朝向定位。移动改为每服务端 tick 等距推进，客户端逐帧连续线性采样，网络协议升至 3；两端需同时更换，旧存档默认朝北。
- **0.1.0-r06**：实机确认 r05 界面与命令修复生效后，进一步修复图库命令的源文件名易用性：`/flag gallery kaz_01 flag_1` 可省略 `.png`；`/flag image flag_1 kaz_01` 可按图库源名称导入并应用，不再要求玩家先查 64 位规范哈希。仍为 OP 专用、仅限库目录 basename、不改动 PNG 校验/内容哈希/网络协议。
- **0.1.0-r05**：根据用户 2026-12-25 的真实 Forge 客户端截图与日志修复：`/flag gallery <filename> <flagName>` 读错参数名导致命令异常；GUI“向上”/“向下”按钮重合导致文字重叠；空图预览改用明确提示文字，不再把红色旧占位当作用户图片；本地选图后提示还需点击上传。功能、指令名称、网络协议和资源路径未变。
- **0.1.0-r04**：本文件所述正式拆分模型/塔形/自动绑定/远程OP控制/PNG透明上传与图库/自由变换/独立配置目录。
- `0.1.0-r03`：r03 原型的运动、只读/控制 GUI、基础占位资产和绑定清理；不含本版图片功能。
- `0.1.0-r02`：修复激活但实体缺失被误重建的中间构建；历史 `mods.toml` 元数据问题由 r03 修正。
- `0.1.0-r01`：首次可构建骨架，只保留为历史产物。

## r04 最终构建记录（历史）

以下为 2026-12-25 最终实际执行结果：

- **最终构建**：`mc_gradle` 执行 `build --no-daemon --console=plain`，**BUILD SUCCESSFUL in 16s**，10 个任务（7 executed、3 up-to-date），依次完成 `compileJava`、`processResources`、`jar`、`reobfJar`、`compileLogicTest`、`logicTest`、`test`、`build`。只有 2 条编译弃用警告（Mojmap `ResourceLocation(String,String)`、Forge `FMLJavaModLoadingContext.get()` 属旧版本兼容入口，不影响本次 1.20.1/Forge 47.4.0 运行）；没有编译错误或测试失败。
- **测试**：最终 `logicTest` 为 **15 tests found / 15 successful / 0 failed / 0 skipped**，7 个容器全部成功。
- **最新服务端冒烟**：最终重新执行 `mc_gradle runServer --no-daemon --console=plain -PsmokeTicks=80`，**BUILD SUCCESSFUL in 27s**。日志确认 Forge 47.4.0 / Java 17.0.8 / Minecraft 1.20.1，`Done (2.402s)!`，80 tick 后冒烟处理器自动停服、世界保存完成，没有服务器异常。
- **最终库目录**：最新冒烟之后确认 `run/config/yutong_flag/` **实际存在**，包含 `config.toml` 与 `gallery/` 目录，且 `gallery/` 是目录；这是新增启动钩子 `ServerImageLibrary.ensureGallery()` 的实测结果。
- **最终可安装产物**：`build/libs/yutong-flag-0.1.0-r04.jar`，134,648 字节，SHA-256 `5DDDCCBE1FD004042FFA272C9FCFC8CB120C92315C0FF520CCCD33F0A7A5D74D`。r01/r02/r03 三枚历史 jar 均仍在 `build/libs`，未清理。
- **最终 jar 解包核对**：107 个条目；`META-INF/mods.toml` 可读且 `version="0.1.0-r04"`、`modId="yutong_flag"`、`forge [47,)`、`minecraft [1.20.1,1.21)`。包含四份独立方块模型、四份物品模型、四份方块状态、四份掉落表、通用银色图集 `textures/block/silver_flagpole.png`、实体贴图、中英文语言、挖掘标签、网络/客户端类；`FlagControlScreen.class` 和新增语言键均实际在 jar 内。
- **交付边界**：已自动验证编译、逻辑、打包与服务端加载；仍未在真实打开的游戏客户端里手工验收模型视觉、鼠标键盘/原生文件框、透明渲染质量和双玩家同步体验。详见上文“未自动验证/需要真实客户端手工验收”。

## r05 实机反馈修复记录

用户在实际 Forge 47.4.13 测试客户端运行 r04，提供了命令错误面板、控制界面截图和日志路径。只读日志确认 `Command exception: /flag gallery kaz_01 flag_1` → `java.lang.IllegalArgumentException: No such argument 'name' exists on this command` → `FlagCommand.name(FlagCommand.java:71)` ← `lambda$register$11(FlagCommand.java:68)`。根因是 `gallery` 的 `flagName` 参数分支错误调用了读取 `name` 的 helper，异常发生在 `gallery()` 方法体执行之前，因此也没有执行到图片入库。现改为直接读取 `flagName`。同一轮静态核对其余带名分支的实参，均对应已声明参数。

界面截图同时显示“向上”“向下”两个按钮位于相同坐标。现把这两个按钮分开排列（左侧 68、68 像素宽，移动按钮在右侧），按钮文字不再重叠。截图里的实心红色预览实为 r03 起沿用的 `flag_entity.png` 空图占位；现修改 GUI 空图片状态为两行文字提示，并在选好本地文件但尚未上传时显示明确提示。世界中的无图默认旗面仍沿用该贴图，未改变渲染逻辑。

**r05 最终实际验证结果**（2026-12-25）：

- **构建**：`mc_gradle build --no-daemon --console=plain` → **BUILD SUCCESSFUL in 15s**，完成 `compileJava`、`processResources`、`jar`、`reobfJar`、`logicTest`、`check`、`build`；无编译错误或弃用警告输出。`logicTest` 保持 **15/15 通过，0 失败/跳过**。新增的两处界面修复和参数修复在现有纯 JVM 测试范围之外，未把旧测试计作它们的自动回归。
- **编译字节码核对**：`javap -c -p` 检查重混淆前的 `FlagCommand.lambda$register$11(CommandContext)`，它先 `ldc "flagName"`，再 `StringArgumentType.getString(context, "flagName")`，随后调用 `gallery(context, String)`；另一分支传 `null`。确认实际执行路径已不再读取 `name`。
- **产物**：`build/libs/yutong-flag-0.1.0-r05.jar`，**134,783 字节**，107 个条目，SHA-256 `C996993DB93E3F069C9F7939FF3A31B8227ADDFC2350C572265D9298D426E828`。解包读取 `META-INF/mods.toml` 确认 `version="0.1.0-r05"`、`modId="yutong_flag"`；中英文新增的三条 GUI 文案实际在 jar 内。r01–r04 历史产物保留。
- **服务端冒烟**：r05 第一次 `runServer -PsmokeTicks=80` 经工具 300 秒超时，未写入新服务器日志（与 r04 偶发的 Gradle/工具未启动现象相同）；原命令重试后 **BUILD SUCCESSFUL in 44s**，Forge 47.4.0 / Minecraft 1.20.1 / Java 17.0.8，`Done (2.527s)!`，80 tick 后自动停服保存，无模组异常。开发运行目录内旧存档的 Forge `r04 -> r05` 版本差异提示为开发运行时已知缓存提示，最终 jar 已单独确认 r05 元数据与重混淆类。
- **仍需实机确认**：r05 的真实客户端界面排布、原生文件框选择本地 PNG、按钮启用和上传后的全服显示未由本环境手工操作；交付 r05 时用户给出的截图来自 r04，需替换 r05 后再实测。测试客户端 `gallery/kaz_01.png` 已确认真实 PNG（2560×1280，246,521 字节，在默认限制内）。这里当时写的 `/flag gallery kaz_01 flag_1` 漏了 r05 实际要求的 `.png` 后缀，已由 r06 兼容并在下文更正；同目录 `kaz_02.jpg` 是 JPEG，设计上不接受。

## r06 图库源名称兼容修复记录

用户在测试客户端运行 r05 后再次提供界面截图与命令：`/flag gallery kaz_01 flag_1` 不再报异常，但界面仍为空；`/flag image flag_1 kaz_01` 无效果，底部显示“服务端结果：图片必须是有效的 PNG”。本环境只读核对如下：

- 测试客户端 `mods/yutong-flag-0.1.0-r05.jar` 与交付 r05 的 SHA-256 完全一致（`C996993D…6E828`），日志确认加载 r05，不再出现此前 `No such argument 'name'`。Forge 自身 `Embeddium-MixinTaintDetector`、更新检查 HTML 等日志来自其他模组，不是本模组命令异常。
- `logs/latest.log` 与 `logs/debug.log` 只记录到本次旗帜 `activated ... as flag_1`，没有本次命令异常；本模组的命令按原需求静默失败，成功也无聊天回执。客户端图库目录仍只有管理员提供的原始 `kaz_01.png`（246,521 字节），没有规范化哈希产物，说明第一次导入没有写入任何图片。
- 根因一：r05 的 `ServerImageLibrary.importLocal` 只接受完整 `名称.png`，用户按交付说明输入的源名称 `kaz_01` 无后缀，未匹配就被静默返回 `null`；根因二：`/flag image` 分支只接受 64 位规范哈希或 `clear`，把 `kaz_01` 当哈希查询失败，随后返回 `IMAGE_INVALID`，因此界面底部显示的就是第二次命令的失败原因。不是因为这次 PNG 损坏或超限：用交付构建的 `ServerImageLibrary.normalizePng` 实际处理该文件成功解码为 2560×1280 的有效图像（原文件不透明），输出 57,025 字节规范 RGBA PNG；独立哈希为 `7ba9ad1ebb2fd03ad9391f8e8e757ff485cacd4e317415110f947c07f75f2ea2`（该值仅用于核验此输入与规范化确定性，不是测试客户端已写入的产物）。
- 修复：`ServerImageLibrary.sourceFilename` 统一接受带/不带 `.png` 的库内 basename（只补扩展名、不改路径允许规则），`importLocal` 复用它；`/flag image <name> <value>` 若值不是 64 位规范 ID，则先核验 OP，再由同一受限 `importLocal` 解析为规范化哈希并广播图库，最后复用统一服务端 `applyImageNamed`；`clear` 忽略大小写。别名解析不在客户端、不绕过 OP/距离外的命名控制规则或上传校验，不改变任何数据格式/协议。README 的导入示例、参数说明和版本引用同步更新。

**r06 最终实际验证结果**（2026-12-25）：

- **构建**：`mc_gradle build --offline --no-daemon --console=plain` → **BUILD SUCCESSFUL in 30s**，10 个任务（8 executed、2 up-to-date），完成 `compileJava`、`processResources`、`jar`、`reobfJar`、`compileLogicTest`、`logicTest`、`check`、`build`，退出正常。仅原有两条兼容入口弃用提示，无编译错误。
- **自动测试**：`16 tests found / 16 successful / 0 failed / 0 skipped`，7 个容器全成功；新增 `gallerySourceNameAcceptsBaseNameOrPngFilename` 覆盖无后缀、带 `.png`、大写后缀归一、中文、两端空白及空/null 输入。其余 15 项运动、限流、透明 PNG 规范化、塔形、规范图库列表回归保持通过。实际 `kaz_01.png` 的规范化通过已用独立 JVM 运行交付构建类验证；原生文件框点击与真实网络收发仍需客户端实测，不把逻辑测试算作其自动验收。
- **产物**：`build/libs/yutong-flag-0.1.0-r06.jar`，**135,088 字节**，107 个条目，SHA-256 `E607A2B19792292CDD9401B2142D7145C7B64FD3AE5EF1B8970DE5449F74B268`。解包确认 `META-INF/mods.toml` 的 `version="0.1.0-r06"`、`modId="yutong_flag"`，中英语言和命令/图库类存在；`javap -p -c` 确认 `imageNamed` 对非规范引用调用 `importLocal` 再 `applyImageNamed`，`gallery` 同样经 `importLocal`。r01–r05 五枚历史/发行 jar 均保留，新增 r06 为第六枚，未清理。
- **本机测试客户端未由本代理修改安装**：用户当时仍运行 r05；可直接在 r05 用旧要求 `/flag gallery kaz_01.png flag_1` 验证，或退出游戏替换为 r06 后使用 `/flag gallery kaz_01 flag_1` / `/flag image flag_1 kaz_01`。导入成功后界面由服务端同步自动显示所选旗图片，无需拖拽文件。r06 的实机显示与交互结果待用户反馈。

## r07 朝向与平滑匀速运动

用户反馈 r06 功能可用后提出两项改进：特殊杆及绑定旗面的朝向应随放置方向确定；移动应告别按距离/时间瞬时或粗略跳进，呈现实时流畅的匀速直线动画。实现保持服务端权威，未将运动或朝向判定移给客户端。

### 实现摘要

- **四向放置**：`SpecialFlagBlock` 增加 `FACING`（north/east/south/west），`getStateForPlacement` 取玩家水平朝向后反向，使摇把位于右手侧；模型轮廓与碰撞 VoxelShape 一并水平旋转。资源生成器为特殊杆生成 8 个方块状态组合（4 朝向 × activated 两态），朝向变体使用对应 Y 旋转，激活前后仍共享同一模型。
- **绑定与外观**：`FlagRecord` 保存特殊杆朝向；`FlagEntity` 同步并持久化 `facing`，区块重载和停服之后仍保留。渲染器先按该朝向确定基础 XY 平面，再在该基准上应用图片的世界轴偏移、等比缩放及用户 yaw/pitch/roll；摇把不新增动画。r06 及更早的存档没有 `facing`，按北向读取。
- **匀速直线**：移动继续使用原有运动计划与终点吸附，严格沿 Y 轴，不修改 X/Z。`FlagEntity` 对跟踪者启用逐 tick 位置更新（`updateInterval(1)`），保持正常的服务端 tick 推进与方块/区块持久化。新增的同步动画计划描述本段起点、终点、总 tick、已进行 tick 和是否运动；客户端在渲染刻按进度计算连续 Y，不提前修改权威坐标，也不在 GUI 做乐观预测。极慢速度低于网络位置量化精度时，由客户端线性采样保持视觉平滑；`stop` 停在权威当前位置，`reset` 仍为明确的瞬移，终点最终精确吸附。
- **同步兼容**：`ModNetwork.PROTOCOL` 升为 `3`。r07 两端必须同时替换；旧存档的旗杆/旗面/图片/名称/配置仍沿用，缺少的新朝向字段取默认北向。

### r07 最终实际验证结果（2026-12-25）

- **自动测试**：`mc_gradle logicTest --offline --info` → **18 tests successful / 0 failed / 0 skipped**，7 个测试容器。新增 `everyServerTickAdvancesByAnEqualDistanceForFractionalDurations` 覆盖 1.01 秒、1.04 秒、0.1 秒、极小时间等产生非整数 tick 的场景，检查每 tick 位移等长、不越过终点、结束精确到达；`renderSamplingIsLinearInFractionalTicksAndClampedToItsSegment` 检查小数 tick 连续采样、上下方向及越界钳制。原有运动/限流/PNG alpha/结构/图库 16 项回归全部保持通过；模型旋转与渲染/同步 API 的验证见编译和字节码核对，不把纯 JVM 测试算作实机观感验收。
- **构建**：`mc_gradle build --offline --no-daemon --console=plain` → **BUILD SUCCESSFUL in 17s**，10 个任务中 6 executed、4 up-to-date，完成编译、资源处理、测试、打包与重混淆。只有 4 条既有弃用兼容 API 提示，无编译错误或测试失败。
- **产物**：`build/libs/yutong-flag-0.1.0-r07.jar`，**139,457 字节**，108 个条目，SHA-256 `30521F6ECA41D2CDF433EE6572A962845C11AC9261967E19EDF44958B66F2512`。解包 `META-INF/mods.toml` 确认 `version="0.1.0-r07"`、`modId="yutong_flag"`、Forge `[47,)`、Minecraft `[1.20.1,1.21)`；`flag_pole_special.json` 有 8 个变体。成品类经 `javap` 确认 `PROTOCOL="3"`、`SpecialFlagBlock.FACING`、实体同步朝向、客户端 `getRenderY` 采样入口及 `FlagMotion.sampleY` 等存在。r01–r07 七枚构建产物均保留，未清理。
- **专用服务端冒烟**：`mc_gradle runServer --no-daemon --console=plain -PsmokeTicks=100` → **BUILD SUCCESSFUL in 29s**；Forge 47.4.0 / Java 17.0.8 / Minecraft 1.20.1，`Done (2.447s)!`，100 tick 后自动停服，三个维度保存完成，无模组异常。日志的 `0.1.0-r05 -> 0.1.0-r07` 为开发缓存旧版本提示，最终 jar 内元数据已单独核对。
- **验收边界**：本机自动验证覆盖编译、单元逻辑、资源/字节码及专用服务端加载；尚未由本代理在真实 OpenGL 客户端中亲手旋转四个方向逐帧观看运动，也未修改用户的测试客户端。两端替换 r07 后，建议面向四个方向各放一座最小结构确认摇把在右手、旗面原始 XY 与旋转跟随，再运行一次长距离/数秒运动查看连续观感；发现偏差请提供截图或日志继续修。

## r08 客户端柔波原型

用户确认 r07 正常后，要求试做一个柔波效果。本轮仅增加客户端程序化布面波动，不引入风场模拟、预设、编辑器、红石或新的服务端指令；r07 的权威运动和四向基准未改。

### 实现摘要

- **纯数学采样**：新增 `logic/FlagSoftWave`，不依赖 Minecraft 类。网格 `COLUMNS=32`、`ROWS=24`，825 个顶点；`sample(u,s,width,height,timeSeconds)` 返回位置、法线和柔和明暗，`fillGrid(...)` 复用 renderer 的 `float[]`，不在每帧分配网格对象。`u` 从左到右、`s` 从上缘 0 到下缘 1。
- **造型与节奏**：上缘无位移且明亮；`s^1.45` 包络使摆幅向下渐增。空间波长目标约 2.4 格，但宽度越窄周期数越少，底缘能看出单次拱起；主波叠加少量次谐波，深度摆幅约 0.12 局部单位。底缘另有约 0.04 的左右轻摆和约 0.055 的上下提落，让正面也能察觉连续变形，而非仅贴图明暗变化。零位移区保持完全平整，避免挂接边缘脱离杆身。
- **帧间连续与渲染**：renderer 用实体的 `tickCount + partialTicks` 换算秒，把同一高度/图片宽高输入网格；每格发两个三角形并携带随波形变化的法线与亮度。颜色仍用 RGBA alpha，保留透明图片；渲染只用既有 pose 变换栈，不写实体的权威 Y、不发网络包。服务器未安装客户端类也不会加载它。
- **范围与限制**：当前是固定参数原型，无启用开关或配置项；无论是否应用图片、是否正在移动都会播放。它只让悬挂旗面产生柔波，不模拟迎风飞展、整根旗杆摇晃、布料碰撞或撕裂。客户端 `FlagEntityRenderer` 仍负责所有视觉；测试不替代真实 OpenGL 观感验收。

### r08 最终实际验证结果（2026-12-25）

- **构建与测试**：`mc_gradle build --offline --no-daemon --console=plain --info` → **BUILD SUCCESSFUL in 13s**，10 个任务（7 executed、3 up-to-date），主代码、资源处理、重混淆、打包与测试完成，无编译错误；仅既有弃用 API 提示。`logicTest`：**25 tests found / 25 successful / 0 failed / 0 skipped**，8 个容器全成功（原 18 项 + 新 `FlagSoftWaveTest` 7 项）。
- **柔波自动测试覆盖**：顶边固定且平直全亮；沿自由边渐强的位移包络与幅度上限；时间推进连续且周期复现；帧间小步长变化；每点有限且归一法线、明暗受限；底缘面内轻摆非零且受限；复用的 `float[]` 与直接采样逐项一致；非法宽高/时间/边界值回退且无 NaN；输入数组过短或为空明确拒绝。测试证明数学属性，不等同实机视觉观感。
- **产物**：`build/libs/yutong-flag-0.1.0-r08.jar`，**143,941 字节**，110 个条目，SHA-256 `081E23FDFB230B94A0E75C743937B486FABE1E36BE4D897A9328A17E35C5E087`。实际解包 `META-INF/mods.toml` 的 `version="0.1.0-r08"`、`modId="yutong_flag"`，MANIFEST `Implementation-Version: 0.1.0-r08`；成品包含 `FlagSoftWave.class`、`FlagSoftWave$Sample.class`、`FlagEntityRenderer.class` 及内部类。r01～r08 全部八枚 jar 保留，未执行清理。柔波数学与渲染在最终构建前已编译；最终构建及成品类核对覆盖补强后的版本。
- **专用服务端冒烟**：首次 `mc_gradle runServer` 带 `--offline --no-daemon --console=plain --info` 及随后直接 wrapper 的同类离线重试，均停在 ForgeGradle 的依赖 instrumentation transform，未运行到服务器 JVM，终止尝试后确认无残留 Java 进程。随后去掉 `--offline --info`，直接执行 `gradlew.bat runServer --no-daemon --console=plain -PsmokeTicks=80` → **BUILD SUCCESSFUL in 33s**，返回 0。`run/logs/latest.log` 实际确认 Forge 47.4.0 / Minecraft 1.20.1，`Done (2.418s)!`，80 tick 后开发处理器自动停服，三个维度保存完成，无模组异常或崩溃；仅有 Forge 自带语言模块缺少 `mods.toml`、原版资源 URL schema、首次开发缓存 `0.1.0-r07 -> 0.1.0-r08` 版本差异等已知提示，最终 jar 的 r08 元数据已单独解包确认。此冒烟只证明专用服务端能加载 r08 并运行/停服，不代表柔波已在客户端肉眼验收。
- **验收边界**：未由本代理在真实 OpenGL 客户端中查看 r08 的波浪观感、透明图片混叠、四向放置与各种姿态下的效果，也未修改用户的测试客户端。建议替换客户端（服务端同步 r08 更完整）后先用静态旗面观察，再用 `/flag move flag_1 up 12 8` 确认既有匀速升降与布料柔波同时存在；若觉得摆幅过小、晃动过大、速度偏快或想增加形态预设，可据实机反馈继续调固定参数。原型未承诺性能基准；网格开销较 r07 单面增加较多，后续可据实机帧率采样优化。

## r09 固定杆侧柔波、绕杆变换与对称

用户确认 r08 观感后提出收尾要求：按示意图固定紧贴杆的 AB 整条边，让风沿桅杆从 AB 吹向 CD；明确定义桅杆轴，使绕竖杆 Y 旋转及用户变换后动画仍跟随；加入变换对称；旗面实体的初始朝向跟随旗杆核心放置方向，激活时正面朝玩家。本轮仅调整客户端几何/姿态与加一个可选外观属性，不改为动画摇摆整根模型，也不改摇把、升降速度或权威移动计划。

### 实现摘要

- **固定杆侧 AB**：`FlagSoftWave` 不再用上缘作不动边。局部原点为杆轴顶部挂点，`u=0` 的整条系旗边 AB 对所有高度 `s` 与时间都满足 `(x,y,z)=(0,-sH,0)`、法线 `+Z`、亮度 1，零位移且零斜率；随 `u` 增大位移与斜率渐强。局部 +X 是自由飞边方向。
- **AB→CD 行波**：主波相位 `φ = (2π·cycles/width)·(u·width) + 1.15s − ωt`，负号表示波峰向 +X 传播。主波叠加 14% 次谐波；每点解析求 `P_s × P_u` 归一法线，并按法线与固定前向光做 0.72～1.0 浅明暗。自由布面另有小幅度局部左右/提落，增强正面动态。保留固定约 3.8 秒周期、主摆最大约 0.12 局部单位、32×24 网格与零逐帧几何分配；没有新配置或开关。
- **数值稳健性**：包络导数在 `u=0` 直接取 0，避免 `0^-0.55` 产生 Infinity/NaN；很窄的旗按宽度缩短横向轻摆，防止摆动比旗布本身还宽而使其折返或让法线朝后。调试中 JUnit 捕获了这两个边界，修正后重跑全部通过。
- **桅杆轴/初始朝向**：`facing` 为放置时玩家的水平右手方向（特殊杆骨块四向旋转同源）。渲染局部 `+X` 映射到该方向；四种放置面向的旋转为 `EAST→0°、SOUTH→−90°、WEST→180°、NORTH→+90°`。例：玩家面向北（−Z）放核心，右手东（+X）为展开方向，图片正面 +Z 朝南、正对放置侧玩家；玩家面向东放核心，则展开方向南、正面西、正对玩家。初始朝向由核心放置时的状态决定，不由激活者位置重算；激活时写入实体/绑定记录并同步。
- **统一局部姿态**：去掉围绕旗面中心的补偿平移。世界平移只含实体网络/插值高度、用户世界偏移；随后以挂点为原点接入核心基准旋转、Y yaw、X pitch、Z roll、等比缩放。波顶点先生成在局部系，所以这些旋转作用于完整波形；Y yaw 就是绕桅杆竖轴转动，AB 在水平旋转下保持贴在杆轴上。偏移仍为世界轴，与移动方向一致。
- **对称**：新增纯枚举 `logic/FlagSymmetry`（NONE/HORIZONTAL/VERTICAL/BOTH，稳定 id），`FlagTransform` 由 7 个浮点分量扩展到 7+对称枚举，旧构造仍可用且默认 NONE。`FlagRecord` NBT、`FlagEntity` 同步数据/NBT、`FlagSnapshot`、`FlagStylePacket` 全链携带；镜像仅把 UV 的 `u` 或 `v` 换成 `1−u/1−v`，布面仍从杆边向右展开、风向和三角形绕序不变，黑边/透明 alpha 不变。
- **操作入口**：GUI 在预览右侧暂存“左右镜像/上下镜像”开关，随“应用变换”提交，不本地预测世界结果；只读、上传中继续禁用。新增 OP 静默命令 `/flag symmetry <name> <none|horizontal|vertical|both>`，保留其它变换和图片；旧 `/flag style` 继续保留已存对称。`ModNetwork.PROTOCOL` 升为 `"4"`，包顺序新增枚举整数字段；旧存档缺字段按 NONE。

### r09 最终实际验证结果（2026-12-25）

- **单元与逻辑**：重写 `FlagSoftWaveTest` 为 8 项，新增 `FlagSymmetryAndTransformTest` 4 项；`mc_gradle build --offline --no-daemon --info` 的 `logicTest` **30 tests found / 30 successful / 0 failed / 0 skipped**，9 个容器全部成功。自动覆盖 AB 全高度/多宽度/多时刻固定平直全亮、位移由 AB 到 CD 渐强且有界、波峰传播相位、周期复现与帧间连续、有限单位法线与明暗范围、自由边两向轻摆、窄旗防折返、退化输入、对称枚举/未知 id/解析、四组合镜像、变换复制与默认 NONE。
- **构建排障**：`mc_gradle logicTest --offline --info` 首次等待依赖 transform 后 300 秒超时；其后离线 wrapper 的首轮编译运行到 1 项数学断言失败，修正后一次 wrapper 在编译后停滞，终止仅本任务的进程，将同一已编译测试直接交 JUnit 独立控制台快速复核；最终 `mc_gradle build --offline --no-daemon --info` 完整成功。早先直接 JUnit 实际发现宽 0.05 的法线折返，修正后通过，不能把最终成功写成首次就通过。
- **最终构建**：`mc_gradle build --offline --no-daemon --info` → **BUILD SUCCESSFUL in 13s**，10 个可执行任务（6 executed、4 up-to-date），编译、资源处理、重混淆、打包与测试全部完成；仅既有 Mojmap/Forge 弃用 API 警告，没有编译错误。
- **产物**：`build/libs/yutong-flag-0.1.0-r09.jar`，**148,407 字节**，**111** 个条目，SHA-256 `02E264C01A0D1719A808E1EDC427074A7B509FBFC39A1F1AA5B266370A99C6E1`。解包确认 `META-INF/mods.toml` 的 `modId="yutong_flag"`、`version="0.1.0-r09"`、MANIFEST `Implementation-Version: 0.1.0-r09`；中英语言各 77 键且含新镜像文案；`javap` 确认成品 `ModNetwork.PROTOCOL="4"`、`FlagSymmetry` 四值及 id/fromId，`FlagEntityRenderer` 包含新的朝向与姿态调用。`build/libs` 中 r01～r09 九枚 jar 全部保留，没有执行 `clean`。
- **专用服务端冒烟**：`mc_gradle runServer --no-daemon --console=plain -PsmokeTicks=80` → **BUILD SUCCESSFUL in 30s**，返回 0；Forge 47.4.0 / Java 17.0.8 / Minecraft 1.20.1，`Done (2.418s)!`，开发处理器 80 tick 后自动停服，三个维度全部保存完成，无模组异常或崩溃。Forge 列出已知开发缓存版本 `0.1.0-r08 -> 0.1.0-r09`；实际交付 jar 元数据已单独确认 r09。该冒烟只验证服务端加载/运行/保存，不替代客户端视觉验收。
- **验收边界**：本代理未操作真实 OpenGL 客户端，尚未肉眼验收 r09 新波形观感、不同 GUI Scale 下预览右侧两枚镜像按钮排布、四向放置时立即可见的正反面、绕杆与镜像实际渲染。逻辑测试证明固定边、传播方向和连续性，不证明用户一定喜欢幅度；若实机摆动不合适可仅调原型参数。自动测试没有模拟真实玩家激活/保存重载后的画面；颜色/光照仅限当前自发光 soft shading。

## r10 独立创造页签、GUI 草稿、可调飘扬幅度与命名生命周期

用户确认前几轮效果后，最后要求：给模组独立创造物品栏并使用提供的图标；GUI 重新打开不应重置数值，服务端图库也不能出现所选顺序错位；飘扬幅度可调；完工前核对每面旗的命名及系统失效后的名称处理。本轮不扩展到预设、编辑器、红石或多旗模式。

### 实现摘要

- **独立创造页签**：新增 `registry/ModCreativeTabs`，以独立 `DeferredRegister<CreativeModeTab>` 注册标题键 `itemGroup.yutong_flag`；`displayItems` 只陈列 `FLAG_BASE/FLAG_TOP/FLAG_POLE/FLAG_POLE_SPECIAL` 四件已有物品。移除 `CommonEvents` 把四件物品塞进原版建筑页签的做法。页签图标是 `FLAG_BASE` 的一个带 `CustomModelData=1` 的物品栈，覆写指向 `item/tab_icon` 模型；PNG 使用用户提供的 32×32 RGBA 原图，没有新增可见物品或改变四段模型。
- **GUI 草稿与会话边界**：新增纯 Java `logic/FlagGuiDraft`，按当前旗杆目标保存距离/时间原始文本、上下方向、三轴偏移/缩放/旋转/幅度输入原文和左右/上下镜像。初始默认距离 `5`、时间 `10`（r09 界面误写为 `2`，会使默认时间偏短）；已有旗首次进入用服务端已保存外观初始化。`FlagControlScreen` 的控件在每次 `init` 从草稿填回，`applyServerSync` 只更新权威 `snapshot/lastResult` 并重算可操作状态，不调用 `showTransform` 覆盖；上传成功或图库广播也不清草稿。退出服务器会话由 `ClientSessionEvents` 清理。草稿不写服务端存档，未点击提交的修改不会修改世界；选择本地文件仍是独立未发送候选，成功提交外观或关闭时会丢弃未上传字节，这不影响数值草稿。
- **图库顺序与预览身份**：`FlagGuiDraft` 选中的是规范图片 ID，不是整数游标。`applyGallery(ids)` 更新列表后仍保留仍存在的选中 ID；缺失才回落首张并取消图库预览标记。按钮位置按 `indexOf(selectedGalleryId)+1/size` 实时计算，应用图库还要求 ID 仍在当前列表。轮换由选中 ID 找下一项，列表新增/重排不会把原来第 N 位的另一张图当成选择；首次打开只显示当前旗面实图，不把列表首张当已选。预览仍只展示原图或本地候选，不预测服务端变换。
- **上传回执隔离**：`FlagStateSyncPacket` 增加可为空的 `uploadId`，`ImageTransferManager` 完成、失败或拒绝时回传同一传输 ID；仅匹配本界面当前待上传事务的回执能结束进度/清理未发送预览。刷新按钮上传时禁用，其他旗杆同步由坐标过滤，不会被误当作上传结果。
- **飘扬幅度**：`FlagSoftWave` 的安全归一化强度（有限、0～4、默认 1）线性作用于前后主摆与次谐波、自由面内轻摆和提落；相位、周期、固定 AB、网格及法线/明暗计算保持。`0` 为完整静止平面，默认 `1` 保持 r09，增加位移不改变位图比例。`FlagTransform` 扩展为 7 float + `waveAmplitude` + `FlagSymmetry`，旧构造保留默认值；`FlagConfig` 新增 `minWaveAmplitude=0`、`maxWaveAmplitude=2`（范围均 0～4）。`FlagRecord`/`FlagEntity` 存档和同步数据、`FlagSnapshot`、`FlagStylePacket` 全链保存/同步；缺失旧字段默认 `1`，非法存档回退，客户端渲染器每帧传给 `fillGrid`，不逐帧发包。
- **振幅入口与提交边界**：GUI 左下增加输入框和“只应用飘扬幅度”；该按钮取服务端快照已存图片与原姿态，只替换幅度后提交，不提交其他尚未应用的草稿。整体“应用变换”、图库应用与清图携带当前幅度；`/flag wave <name> <amplitude>` 只改幅度，旧 `/flag style` 保留已存幅度与对称。服务端验证有限性、配置范围、权限、限流、目标系统有效后才写入并同步绑定实体，无权限/超范围等不改现存外观。`/flag symmetry` 只改镜像，不动幅度。
- **协议与持久化兼容**：`ModNetwork.PROTOCOL="5"`。r10 样式包增加幅度，状态同步增加上传 UUID，快照/实体/记录扩展；两端必须同时升级。r09 的存档格式主体未重写，缺少新键的旧旗记录幅度取默认 1、对称仍按 r09 的缺省规则；配置由 Forge COMMON 自动补新键。未改移动计划、朝向放置、上传规范、图库目录或旧 jar 文件。

### 命名与失效核对

| 场景 | 身份、名称与资源的处理 |
| --- | --- |
| 新建 | 塔形完整并由下界之星激活后创建新随机 UUID；`FlagNameTable.allocate` 分配 `flag_N`，计数器递增，跳过仍被占用名称，不回收已退役编号且到整数上限不绕回；新记录写为 dirty |
| 改名 | `/flag rename` 只改同一 UUID 的名称，不换身份、不重置图片/姿态/幅度/运动。名称不区分大小写且唯一，`Locale.ROOT` 键；保留 `up/down` 不能作名；允许 Unicode 字母/数字/`_`/`-`，最长 32；支持只修改自身名称的英文大小写；占用别旗名称返回 `NAME_TAKEN`，非法返回 `INVALID_PARAMS`，失败不删旧索引、不改记录；成功持久化 |
| 拆塔 | 任意组成方块移除，原逻辑按同维度/同 x,z 的塔范围收集失效系统，`removeAll` 仅删匹配 UUID 且同对象记录，`FlagNameTable.remove` 释放名称，同时解除绑定并移除该杆的全部绑定实体；可再手动使用已释放的字面名称，但自动分配不会回收旧编号 |
| 已加载但陈旧/损坏 | `resolve`、GUI/命令服务入口及启动 `reconcileLoaded` 对已加载声明目标复查真结构、BE 与激活状态；失效则释放记录、名称、绑定实体并返回 `WRONG_BLOCK`，不留下可远程操作的幽灵名称 |
| 未加载区块 | 按名控制先以 `server.getLevel` 与 `hasChunkAt` 判断，未加载返回 `NOT_LOADED`，启动只检查已加载区块；不加载新块、不误删存档名与状态 |
| `/kill` 或实体丢失 | 只移除绑定实体，不伪造成功；塔体仍完整且激活，记录/名称/UUID 保留，快照 `active=true, hasEntity=false, allowed=false, NO_ENTITY`。再次用星右键不会重建或扣星；修的是实体缺失，不应靠自动改名/重新激活掩盖 |
| 清理重复实体 | 外观同步与拆除清理不再只找第一只绑定实体，而是遍历并处理所有同一坐标的绑定实体，避免残余副本继续显示陈旧样式 |
| 存档恢复 | 恢复先拒绝缺 UUID、读取异常、重复 UUID、已占用维度+坐标、非法或重复名称（不分大小写）；有效行同时恢复双向名称索引，计数器不因删除/损坏记录回退；重复/坏行跳过并告警，不覆盖先前有效系统 |
| 权限/距离/限流/未知目标 | 统一保留服务端拒绝码，静默命令返回 0；只读观察不修改命名或外观。上传/样式失败不改已有状态 |

> 最终核对把“名称释放”和“实体存在”分开：拆塔才是正常释放该系统的生命周期终点；丢实体保留身份以如实显示异常；离线未加载不等于失效。名称表是纯 Java 可测试所有权源，`FlagSavedData` 委托而不另存第二份名称真值。

### r10 最终实际验证结果（2026-12-25）

- **自动测试**：首次 `mc_gradle logicTest --offline --no-daemon --console=plain --info` 后完整测试输出 47/48，通过中唯一失败为已移除系统再次改名时测试误期 `null`，实际正确返回 `UNKNOWN_FLAG`；修正期望并整理测试后最终日志为 **12 containers successful / 0 failed，48 tests found / 48 started / 48 successful / 0 failed / 0 skipped / 0 aborted**。覆盖新增名称表（分配单调/占用跳过/改名保持身份/大小写与非法/失败无副作用/删除释放/恢复跳过损坏与重复）、GUI 草稿（原文、方向、镜像、重开/同步保持、按 ID 顺序及首项语义）、幅度（0 平布、默认与两倍缩放、有限范围）并保持既有运动、PNG、结构、对称、柔波回归。没有把纯 JVM 测试写作原生窗口/网络实机测试。
- **最终构建与排障**：`mc_gradle build --offline --no-daemon --console=plain --info` 再次停在 ForgeGradle 依赖 instrumentation，300 秒超时无有效构建结果，确认无残留 Java；改用本工程 wrapper 后台直接运行离线完整构建并重定向日志，退出码 0，**BUILD SUCCESSFUL in 12s**，编译、资源、reobf、打包和 `logicTest` 全完成，仅原有弃用 API 提示。
- **产物**：`build/libs/yutong-flag-0.1.0-r10.jar`，**161,443 字节**，**118** 个条目，SHA-256 `5D4DAD83C8D5013A08E0EE636ABE3F463DA905EB1939D628DE1CAAB4FC87C211`。解包 `META-INF/mods.toml` 确认 `modId="yutong_flag"`、`version="0.1.0-r10"`、Forge `[47,)`；MANIFEST `Implementation-Version: 0.1.0-r10`。实际核对独立页签/草稿/名称表/柔波类与中英新键存在；`flag_base.json` 的 `custom_model_data=1` 覆写和 `tab_icon` 模型资源为正式资源；jar 内 `textures/item/tab_icon.png` 为 1,031 字节且 SHA-256 `6E3D0B340D84C556D72600F7FF4974807063BD41C4D92FD76754B8492D70C549`，与所给原图一致。`build/libs` r01～r10 十枚 jar 全保留，未执行 `clean`。
- **专用服务端冒烟**：`mc_gradle runServer --no-daemon --console=plain -PsmokeTicks=80` 工具等待再次未启动到新服务器 JVM；直接 wrapper 同等参数退出码 0，**BUILD SUCCESSFUL in 32s**。实际 `run/logs/latest.log`：Forge 47.4.0 / Minecraft 1.20.1，`Done (2.942s)!`，80 tick 后冒烟处理器停服，overworld/nether/end 三份保存完成，无模组异常或崩溃。只有 Forge 常规开发资源提示、开发缓存旧版本提示 `0.1.0-r09 -> 0.1.0-r10` 及自动补全两个幅度键；`run/config/yutong_flag/config.toml` 实查 `minWaveAmplitude=0.0`、`maxWaveAmplitude=2.0`。最终 jar 的 r10 元数据独立核对，不把开发缓存版本提示当作成品错误。
- **验收边界**：本环境没有操作真实 OpenGL 客户端/真实鼠标键盘。因此创造页签新图标与四物品排列、GUI 重排后的视觉与不同 GUI Scale、真实重开时草稿保留、图库点击顺序、独立幅度提交及 0/1/2 的实际观感仍待用户实机反馈；r10 的自动测试验证了对应数据结构、所有权规则和数学，不代替客户端人工验收。服务端冒烟只证明专用服务端加载/运行/保存正常。若实机发现具体布局或行为偏差，应提供复现场景/截图或日志继续小版本调修。

## r11 四档飘动滑块、正式命名元数据与个人使用许可

r10 运行后，用户确认命名与所有权检查的方向，并给出新的界面截图：GUI 左下已有“飘扬幅度”输入框与“只应用飘扬幅度”按钮，希望改成固定四档的滑动档位。同时要求把中文名定为“雨桐的旗帜”、英文名定为“Yutong's Flag”、命名空间保留 `yutong_flag`，补全作者、简介与发布材料，并声明个人非商业使用、未经授权不得修改或在服务器使用。r11 不更改波浪算法、档位对应倍率、旗面运动或命名生命周期规则。

### 实现摘要

- **固定四档**：纯 Java `logic/FlagWaveDetents` 是唯一档位定义及指针映射源。`VALUES = {0.0F, 0.5F, 1.0F, 2.0F}`，顺序为静止、微风、标准、强风；`indexOf` 按最近值四舍五入并优先较高档，用于显示旧值；`nearestIndex` 将 `0.0..1.0` 的归一化滑块位置等距离散到四档，两端钳制；`levelKey` 返回 `gui.yutong_flag.wave_level.still/breeze/standard/strong`。静止仍是真正零位移平布，标准保持 r09/r10 默认手感和已有默认存档，强风是标准位移的两倍，周期不随档位改变。
- **滑条与草稿**：新增 `client/FlagAmplitudeSlider` 继承原版 `AbstractWidget`，不增加外部库或自定义字体，自绘四档轨道、刻度、滑块和读数。它贴合左下原输入框位置，只在世界操作启用时接受点击与拖动。按下/拖动实时按最近档位更新草稿的 `waveDetentIndex` 并由回调刷新界面；松手结束拖动；滑块自身不发送网络包、不直接改服务端记录。没有实现额外的滚轮或键盘步进，当前交互入口是鼠标指针。`FlagGuiDraft` 从原文 `transformFields[7]` 改用整型档位，缺省标准档；按目标保留到退出会话，重建界面/刷新/无关同步仍不覆盖草稿。r11 草稿不记录用户未提交的新图片，本地候选及其预览维持原清理边界。
- **应用与服务端校验**：读取草稿时生成 `waveAmplitude = FlagWaveDetents.VALUES[index]`，既有的整体应用、应用图库和清图路径携带档位。“只应用飘扬幅度”仍从最新权威快照取图片、其他变换与镜像，只替换幅度；提交后由 r10 已有的服务端有限性/配置范围/权限/目标有效性检查决定是否写入，客户端预览/权威显示不乐观修改。OP `/flag wave` 的任意有限数值入口在 r11 未删除：它是管理细调，GUI 只展示最近固定档，打开不会静默改写；只有实际应用档位才写成四档值之一。默认配置 `0..2` 覆盖全部四档。
- **名称、作者与资源标识**：中文独立页签和 GUI 标题使用“雨桐的旗帜／雨桐的旗帜 · 控制台”，英文使用 `Yutong's Flag` 及 `Yutong's Flag · Control Console`；创造页签继续是 `itemGroup.yutong_flag`，内部 `mod_id/modid/namespace` 仍全部是 `yutong_flag`，不改变世界、配置、网络频道或存档兼容性。Forge `mods.toml` 的 `displayName` 为 `Yutong's Flag`，作者署名 `YuTong_wind`，邮箱按用户提供原样写为 `lmk554487857@outlook`（地址在用户消息里没有顶级域，发布前建议确认是否应为更完整地址）；中文名称由语言资源加载。`build.gradle` 版本仍读 `gradle.properties` 的 `mod_version=0.1.0-r11`。
- **发布介绍与许可**：新增 `DISTRIBUTION.md`，给出一份可直接粘贴到发布页的中英双语介绍，保留用户简介“一个新颖的旗帜功能扩展模组，快丢掉原版的旗帜吧~”，详细描述围绕模型部件/朝向/塔形/主功能、透明 PNG 与图库、升降/柔波/对称/飘动档位与独立创造页签写成，明确以实际 jar 为准，不把仍待实机验收的内容写成已完成基准。GitHub 地址按用户“先空着”留待填写，不虚构仓库。
- **个人使用许可**：新增根 `LICENSE`（Yutong's Flag 个人使用许可 v1.0，中文正文，约 4.5 KiB），署名 Copyright (c) 2026 YuTong_wind。文本明确是**仅限个人、非商业使用**，并限制未经授权的修改与服务器使用；保留许可与署名要求，声明不构成任何形式的担保，并要求遵守适用法律。这是依用户意图起草的专有/源代码可见个人使用许可，**不是 MIT/Apache 之类的开源许可**，不授予商业使用、修改、代传代发或公开再分发权；权利限制以许可正文为准，发布者仍需自行确认目标平台条款及必要的法律审查。构建脚本在 `processResources` 中读取根许可原文并嵌入成品 `META-INF/LICENSE`，不是额外依赖；没有对既有 jar 追溯修改其旧许可文本，当前版本开始用该许可。

### r11 最终实际验证结果（2026-12-26）

- **测试实况**：先经 `mc_gradle logicTest --offline --info` 遇到依赖 instrumentation/网络等待，未得到新结果；改用 wrapper `logicTest --offline --no-daemon --console=plain --info` 实际运行，首轮 53 项中 1 项失败：新增 `FlagWaveDetentsTest` 对 `0.5` 归到微风还是标准的期望写反（另一处由代码观察到的半档比较也一并按等距与较强档规则修正）。调整测试期望后重跑，四档唯一/递增、两端与中点吸附、越界夹取、旧幅度最近档位和不自动提交、非有限值回退、草稿重开/同步保持均通过。这里不把首轮写成 53/53。
- **最终构建**：`.\gradlew.bat build --offline --no-daemon --no-watch-fs --console=plain --max-workers=1` 完成并退出 0，**BUILD SUCCESSFUL in 19s**；`53 tests found / 53 successful / 0 failed / 0 skipped / 0 aborted`。`gradle.properties` 的 JVM 参数调整为 `-Xmx2G -Dfile.encoding=UTF-8` 后稳定使用；此前普通连接的 ForgeGradle `EnvironmentChecks.testServerConnection` HTTPS 握手等待属于构建网络环境，不是模组编译/运行错误。
- **产物**：`build/libs/yutong-flag-0.1.0-r11.jar`，**169,116 字节、121 条目**，SHA-256 `E193C0A5C3CB7131DCF475CE6716372FFBC17C5D92D240A0E7AAEA2EF0CBE7F9`。解包确认 `modId="yutong_flag"`、`modLoader="javafml"`、`version="0.1.0-r11"`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、`license` 指向该个人使用许可、`forge [47,)`、`minecraft [1.20.1,1.21)`；MANIFEST `Implementation-Version: 0.1.0-r11`。`META-INF/LICENSE` 与根许可字节一致；中英语言各 85 键，标题/页签/滑条提示/四档档名实际存在；滑条、档位、原生页签、GUI、名称表等类与既有图标均在。`build/libs` r01～r11 十一枚 jar 全保留，未执行 `clean`。
- **专用服务端冒烟**：前两次 wrapper 等待 ForgeGradle 连接预检未到服务器 JVM，终止后确认无残留 Java。最终 `.\gradlew.bat runServer --no-daemon --no-watch-fs --console=plain --max-workers=1 '-Dsun.net.client.defaultConnectTimeout=3000' '-Dsun.net.client.defaultReadTimeout=3000' -PsmokeTicks=80` 退出 0，**BUILD SUCCESSFUL in 29s**；日志确认 Forge 47.4.0 / Java 17.0.8 / Minecraft 1.20.1，`Done (2.412s)!`，80 tick 后由冒烟处理器自动停服并保存 overworld/nether/end 三个维度，无模组异常或崩溃。开发缓存仍提示旧清单 `0.1.0-r10 -> 0.1.0-r11`；最终 jar 元数据单独解包核对，不把缓存提示当作成品版本错误。
- **验收边界**：r10 已有用户真实 r10 截图作为界面可运行的反馈，r11 新滑块、名称可见呈现与许可页尚未由本代理在真实 OpenGL 客户端用鼠标键盘验收；自动测试验证档位数学、草稿和构建资源，原生滑条的拖动阻尼、真实 GUI Scale 下标签间距与中文显示须用户替换 r11 后确认。Forge 的 `displayName` 是单字符串，本版优先保持用户指定英文 `Yutong's Flag`，中文名称实际显示于自定义游戏内页签、GUI 标题与本地化发布稿，未谎称 Forge 原生模组列表可同时显示两种标题。

## r12 每核心独立存储、红石边沿控制与远程控制盘

用户确认 r11 滑块实机可拖动后，要求为每个旗杆核心保存独立旗帜数据，系统摧毁后重置，不使用共同 NBT；红石接收参考科技类模组的信号处理，按核心预设动作移动；新增使用所给遥控器材质的控制盘，每盘绑定一座系统，以 Shift 右键或名称绑定，并接入继承完整核心 GUI。随后确认：边沿触发、可分别配置上升/下降沿、塔体任意部分均可接收；全部数据归核心；仅服务端上传新图强制 OP，普通 GUI 控制放开；本轮只在创造页签取得控制盘。

### 存储、身份与生命周期

- `SpecialFlagBlockEntity` 是运行时旗帜数据权威：`saveAdditional/load` 保存激活标记、核心自己的 `FlagSystem`（UUID、名称、维度/位置、朝向、运动、图片、姿态、对称、幅度）以及 `RedstoneRule`。每个系统独立实例、独立 NBT；不再向共享 `FlagSavedData.byId` 写入运行记录。未提交的客户端草稿不写入任何服务端存档。
- `FlagDirectorySavedData` 是轻量路由索引（`yutong_flag_directory.files`），仅记录 UUID、显示名称、维度和核心坐标，用于跨已加载核心的名称唯一性、按名指令、远程盘寻址与结构清理归属；不保存图片、姿态或红石规则。`FlagNameTable` 维持不分大小写唯一、自动名单调不复用、自定义名释放后可手动复用、改名保留 UUID。
- 激活时目录分配 UUID/名称并写入当前核心；完成加载时核对激活标记、结构与目录身份。有效核心能按自身记录修复缺失/陈旧路由；占用同坐标的新核心不会被旧目录重定向。失效核心清空自身 `FlagSystem`/规则并释放目录名称。拆除底座、核心、加高杆或顶饰会定位所属系统，释放名称、移除绑定旗面并清空剩余核心 NBT；重建得到新 UUID，不复用旧图片、姿态、红石规则或绑定。
- r11 的 `FlagSavedData` 只作为首次启动的旧档迁移源；迁移有幂等的 `migrated_r12` 标记，迁移完成只保留标记和编号种子，旧表不再充当运行时权威。源记录须对应有效已激活核心；缺少核心/结构的陈旧源不受强行迁移。启动/加载核验已加载核心，不强制加载所有声明区块；`/kill` 仅删实体时保留系统、名称与 UUID，实体缺失状态不会伪称可控制。

### 红石控制

- 纯逻辑 `FlagRedstoneAction`（`NONE / MOVE_UP / MOVE_DOWN / STOP`）、`FlagRedstoneRule`（独立的 rising/falling `Edge`，每个含动作、距离、时长）；`FlagRedstoneNbt` 独自承担 Minecraft NBT 序列化，让规则测试可在纯 JVM 运行。非移动动作保存时忽略数值；移动动作复用 `FlagMotion.planMove` 与配置范围校验。规则是每核心配置，不保存实时能量、计时器或脉冲历史。
- `SpecialFlagBlockEntity` 注册服务端 ticker。`measurePower` 对底座、核心、全部连续加高杆、顶饰分别取六向普通信号与直接信号的最大值，塔体任意处充能均参与聚合。`triggeredAction/triggeredEdge` 只在 `0 → 正数` 与 `正数 → 0` 时触发；持续供电、同值、非零之间或任意非零中间电平变化只更新基线，不重复执行。未激活或无记录不积累旧边沿，激活/加载后的第一 tick 只采样；能量回到零前不会重复上升沿。移动调用 `FlagService.runRedstoneAction` 从当前权威高度启动/覆盖计划，STOP 停车；不消耗玩家限流配额。核心无效或已拆时不执行，并清理失效结构。
- `FlagGuiDraft` 保存两沿动作及原始距离/时长；`FlagControlScreen` 在同一界面内切到红石页，动作循环选择、四个数值框、保存即发 `FlagRedstonePacket`，并展示当前保存规则与结果。草稿与已保存规则分开；无动作/停止不提交隐藏旧数值，非法输入本地拒绝。

### 远程控制盘与统一 GUI

- `ModItems` 注册 `yutong_flag:flag_control_panel`，使用 `FlagControlPanelItem`、单件堆叠，进独立创造栏；模型引用随 r12 打包的 32×32 遥控器原图（1,451 字节）。物品 NBT `BoundFlag` 保存系统 UUID，`BoundName` 为显示提示，不复制旗面或红石数据。
- 普通右键打开面板 GUI；对已激活核心 Shift+右键调用 `bindToCore`，只改手持盘的 UUID。面板底部名称框发 `FlagPanelBindPacket`，`bindPanelByName` 按目录名称查找并绑定，空名解绑；未知名失败且保留原绑定。改名后按 UUID 跟随；拆毁后旧 UUID 不再能控制新系统，必须重新绑定（名称绑定会解析到当时同名系统）。
- `ControlTarget` 区分本地核心与远程盘并随 GUI/操作包发送。`FlagService.authorize` 是统一入口：本地核心仍需同维度、`maxInteractDistance` 内；远程须实际手持绑定目标位置当前 UUID 的控制盘，不查距离、可跨维度，但区块未加载则拒绝且不加载。陈旧/失效盘只读，不触发清理同坐标新核心；伪造目标/名称不能越权。核心与远程共用移动、图库、外观、幅度、清图和红石控件。
- 协议 `6`：操作/样式/上传/状态同步采用 `ControlTarget`；新增红石规则包、面板绑定请求和绑定结果。上传事务仍按 `transferId` 配对，面板与核心草稿按各自 target 隔离，服务端同步/重开界面不覆盖草稿。
- **权限**：普通 GUI 的运动、停止、重置、应用/清除已有图片、姿态、幅度与红石规则不再要求 OP（但 `enableControlGui`、核心有效性与目标授权仍生效）。新图片上传保持服务端 `requiredPermissionLevel` 校验；客户端 `uploadButton` 的可用性也要求 `snapshot.canUpload()`，非 OP 可选图并在本机预览，但不能启动传输，状态行明确显示“上传新图片需要 OP 权限”。`/flag` 命令与管理员本机图库导入继续 OP。上传完成后的服务端应用再次检查权限与目标。

### r12 最终实际验证结果（2026-12-26）

- **测试与构建**：新增红石/面板测试曾因规则层直接引用 NBT 失败，拆出 `FlagRedstoneNbt` 后 56 项；继续补首 tick 基线、零交叉中间电平和非 OP 上传界面保护后，最终 `mc_gradle build --offline --no-daemon --console=plain` 完成编译、资源、重混淆、测试与打包，**BUILD SUCCESSFUL in 13s，10 actionable tasks: 6 executed, 4 up-to-date；57 tests found / 57 successful / 0 failed / 0 skipped / 0 aborted，14 容器全部成功**。纯 JVM 测试覆盖动作编号/清理、两沿独立数值、隐藏草稿输入、零交叉/中间电平判定、核心/远程目标区分等，并保留 r11 及更早 53 项回归；测试任务 `test` 在专用构建配置中跳过，实际由 `logicTest` 运行。未把测试写作端到端世界集成。
- **最终产物**：`build/libs/yutong-flag-0.1.0-r12.jar`，**204,739 字节 / 135 条目**，SHA-256 `6DDF701B3EDEB72D081B6B3B376DF288AE8D40E6DA5C4AFC9303923494AFC27E`。实际解包确认 mod id `yutong_flag`、版本 `0.1.0-r12`、Java FML、Forge `[47,)`、Minecraft `[1.20.1,1.21)`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、个人使用许可；MANIFEST `Implementation-Version: 0.1.0-r12`。中英 lang 各 **113 键**，包含红石页、控制盘提示和 `upload_op_only`（中文“上传新图片需要 OP 权限”/英文“Uploading a new image requires OP”）；`META-INF/LICENSE` 与根许可字节一致；控制盘模型/贴图存在，1,451 字节 PNG 哈希 `7CD7A957FF8D13A024EBEA3E18270EAA4CFBD327E0FACE714C0332F2D4E1C91B` 与所给原图一致。核心方块实体、目录、控制盘、规则/NBT、目标、统一样式/上传/状态网络和界面类均在 jar。r01～r12 共十二枚 jar 全保留，无 `clean`。
- **专用服务端冒烟**：最终版 `mc_gradle runServer --no-daemon --console=plain -PsmokeTicks=100` 完成，**BUILD SUCCESSFUL in 32s**。日志确认 Java 17.0.8、Forge 47.4.0、Minecraft 1.20.1，`Done (3.034s)!`，100 tick 后开发烟测停服，overworld、the_nether、the_end 均已保存，无模组异常或崩溃；仅 Forge 常规语言模块/资源 schema、开发缓存旧清单等提示。服务端内存烟测无玩家、无自动放塔，不能替代实机红石/操作/迁移验收。
- **验收边界**：本代理未打开真实 OpenGL 客户端，未肉眼验收 r12 控制盘图标与持握、核心或面板底部名称框/绑定按钮、红石页在不同 GUI Scale 与中英下的布局，未用真实玩家验证 Shift+右键绑定、按名绑定/失效重绑、跨维度远程、非 OP GUI 全流程与上传禁用提示。也未在真实世界放置多种供电源/比较器/拉杆测试底座、核心、各杆、顶饰聚合及逐 tick 边沿/加载基线，未实际创建 r11 世界验证迁移和重启重载；这些路径仅代码审阅、编译与纯逻辑测试。用户实机验收前请备份世界，并分开检查拆塔新核心、持续通电/中间电平、跨维度绑定、非 OP 上传和旧档升级。

## r13 控制盘、红石采样修复与核心原地改名

本版响应用户 r12 实机反馈：控制盘图标紫黑、无法绑定核心或填写名称、红石控制不触发，以及主界面系统名称旁需要改名入口。网络协议由 `6` 升为 `7`，两端须同时换用 r13；核心 BE NBT、目录索引、物品注册名、命令、配置与 r12 存档格式沿用。

### 根因与实现

- **控制盘材质**：保留用户附件原 PNG（32×32、1,451 字节，未重绘），修正物品模型为 `minecraft:item/generated` 的 `layer0: yutong_flag:item/flag_control_panel`，成品核对引用与贴图哈希。不是重新注册物品，已有控制盘 NBT 不变。
- **绑定与名称输入**：`FlagControlPanelItem.useOn` 在服务端处理 Shift+右键，沿连续普通旗杆找到已激活核心并绑定手中盘；对无关方块或结构无效的塔不绑定。普通右键仍走 `use` 打开控制盘界面。`OpenControlGuiPacket` 的 `panelHand` 按有符号 byte 编解码，远程盘以 `-1` 区分、不会把负数位模式误当主手索引；客户端对应屏幕收到非负 `panelHand` 才进入底部名称框/绑定编辑路径，包字段顺序和含义与写入端一致。主/副手明确传递。
- **原地改名**：`FlagRenamePacket` 携带 `ControlTarget` 与候选名，`FlagService.renameByTarget` 与核心 GUI 操作使用同一交互授权（核心须可达有效、远程须实际绑定目标 UUID），不额外要求 OP。`FlagDirectorySavedData.rename` 先校验名称与占用，成功后更新该核心的 `FlagRecord.name` 并保存 BE；失败不改 UUID/名称/外观。`FlagRenameResultPacket` 回传结果与该目标当前权威名，随后状态同步刷新；输入框成功关闭，占用/非法等失败保留内容供修改。命令 `/flag rename` 与 `/flag name` 的 OP 校验保持。改名按 UUID 刷新在线持有同一控制盘的显示提示，物理绑定不丢失。
- **红石输入**：`SpecialFlagBlockEntity` 从底座、核心、连续加高杆到顶饰逐格检查；每格的六个方向先取相邻位置，再分别查询普通信号和直接信号，取最大输入电平。r13 修正了查询坐标误用塔体自身而非邻居的问题。规则仍是每核心独立 NBT 的上升/下降两沿动作和独立距离/时长；只有零与非零交叉触发，持续通电或非零间波动只更新基线，首 tick/激活不补触发。`FlagRedstoneRule.triggeredEdge` 保留并覆盖纯规则回归。
- **界面与文档**：主界面系统名行右侧增加“改名”按钮；点击原地编辑，Enter/确定提交、Esc/取消退出，失败文本保留；上传或只读期间禁用。显示名、物品提示、红石页与帮助的中英文键同步补齐；README、发布说明和版本记录升到 r13。许可/发布信息沿用 r11 的内容，无未提供的 GitHub 地址。

### r13 最终实际验证结果（2026-12-26）

- **逻辑测试**：显式 JDK17 离线 `logicTest` 退出码 0，**57 tests found / 57 successful / 0 failed / 0 skipped**，14 个测试容器全部成功。该集合继续覆盖零交叉、忽略中间电平、两沿独立数值、草稿、四档滑条、名称所有权及其他 r11/r12 回归；r13 的材质、交互、byte 读取、邻居坐标及 GUI 改名不走纯 JVM 世界测试，不把原有 57 项声称为新增端到端测试。
- **完整构建与产物**：离线 `build` **BUILD SUCCESSFUL in 10s**，10 actionable tasks：5 executed、5 up-to-date；退出码 0。成品 `build/libs/yutong-flag-0.1.0-r13.jar`，**211,421 字节 / 137 条目**，SHA-256 `55CAEB4E17E5538F4C4D34090D096807F562EFBBD881E89892A824D3C2B12CEA`。核对 mod id `yutong_flag`、版本 `0.1.0-r13`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、个人许可、Forge `[47,)`、Minecraft `[1.20.1,1.21)`，MANIFEST `Implementation-Version: 0.1.0-r13`，网络协议 `7`。模型引用的 PNG 1,451 字节，SHA-256 `7CD7A957FF8D13A024EBEA3E18270EAA4CFBD327E0FACE714C0332F2D4E1C91B` 与用户附件一致；中英资源各 116 键包含新增改名相关文案；许可原文照常打包。r01～r13 共十三枚 jar 全保留，无 `clean`。
- **专用服务端冒烟**：离线单 worker `runServer -PsmokeTicks=100` **BUILD SUCCESSFUL in 30s**，退出码 0。Forge 47.4.0 / Minecraft 1.20.1 / Java 17.0.8，`Done (2.615s)!`，100 tick 后正常停服并保存 overworld、the_nether、the_end；无模组异常，只有开发缓存版本 r12→r13 等常规提示。该检查不打开真实客户端、不模拟玩家点击或红石电路。
- **验收边界**：以上修复经过源码审阅、编译、契约/资源核对、纯规则测试与服务端冒烟；**本代理未在真实 r13 客户端或世界复测三个反馈故障、未实机点击名称框/改名按钮或验收布局，也未自动验证世界红石、跨维度绑定或真实旧档迁移**。需要用户在备份后的真实世界确认紫黑消失、普通右键开界面、Shift+右键底座/核心/杆/顶饰均能绑定、底部名称框可填可取消、红石各供电源升降沿及改名/重名拒绝。若仍异常，请提供客户端与服务端 `latest.log`、对应堆栈和塔体附近方块/信号布置；不以离线冒烟替代真实功能确认。

## r14 核心与控制盘权威同步、底座下方红石输入

r13 已由用户实机确认控制盘材质、绑定/填名和红石基本可用。随后用户提出：仪表盘控制盘 GUI 要与所绑定的核心 GUI 信息对应，在 GUI 填写数据后核心 GUI 随之改变；并给旗杆底座单独检测红石信号，示意为底座正下方紧贴红石线。协议由 `7` 升为 `8`，两端必须同时更换；没有修改命令、配置、注册名、物品材质、许可或 PNG 规范。

### 实现摘要

- **保存上次成功提交的输入**：新增纯记录 `logic/FlagConsoleInputs(distance, duration, up)`，默认 `5`、`10`、向上；非有限值独立回退默认。`SpecialFlagBlockEntity` 新增 `motionInputs`、getter/setter 与 NBT `MotionInputs`，只在值变化时标脏；在激活后成功提交移动/向上/向下、重置到默认时写回，并在销毁时清理。此数据属于核心自己的 BE NBT，不写目录或客户端草稿。旧 r13 核心缺该标签加载默认；只是红石触发动作不会覆盖玩家的移动输入配置。
- **权威快照与持久身份**：`FlagSnapshot` 追加 `consoleInputs` 与 `flagId`（记录 UUID），保留 r13 的规则、权限与全部门面字段。服务端在操作者请求回执与给其他查看者的后续同步中都使用最新规范化数据和真实 UUID。没有新增保存外观图片等复制字段，也没有把仪表盘做成另一份可漂移的存档。
- **提交后主动通知**：`FlagService.notifyViewers(level, pos, actor)` 枚举服务端的在线玩家，排除正在直接收操作回执的 actor，对同一系统的 `ControlTarget.core` 与 `ControlTarget.panel` 分别按该玩家权限生成快照并发送 `FlagStateSyncPacket(target, view, view.reason(), null)`。无效/未授权者只收到权限范围为空、allowed=false 的快照；没有发送任意玩家背包或图片内容。成功激活、成功 GUI 移动/停止/重置、红石动作实际启动或停止、改名、样式/姿态/对称/幅度/图库/清图提交、上传图片完成、保存红石规则、核心被破坏或失效均调用通知。改名保留 r13 的专用结果包给操作者；图片上传仍只由匹配的 `uploadId` 结束本地进度。
- **双入口共源且不同草稿隔离**：`FlagControlScreen` 增加以维度+核心坐标索引的 `AUTHORITATIVE` 权威快照缓存，按 UUID 识别是否仍是同一系统；草稿仍按核心/远程 target 分开，后台其他屏的草稿也保留。定义 `acceptAuthoritative(target, fresh)`、`adoptCommitted(draft, previous, current)` 与 `receiveStateSync`：同 UUID 时仅把上次成功提交与本次成功提交之间真正变化的字段写进已存在草稿，未改动的原始输入、未提交字段、其他系统或另一入口的草稿不受影响；此前未缓存或 UUID 变更（新核心/重绑到另一系统）则替换为基于新快照的新草稿，避免旧系统输入污染新核心。收包总是运行在客户端主线程。
- **按字段采纳而非整体覆盖**：`FlagGuiDraft` 增加 `adoptCommittedTransform`、`adoptCommittedRedstone`、`adoptCommittedInputs`、`adoptCommittedImage`。变换只在对应偏移/缩放/旋转/对称或幅度档位变化时改该字段，保留其他未提交数字与原始文本；权威图片变化会取消本地旧预览标记；仅应用幅度不会抹掉草稿里的姿态输入。红石仅更新发生变化的一沿（动作与使用中的距离/时长），保留另一沿未提交草稿；NONE/STOP 的规范化零值正确回显。移动输入只采纳改变了的距离/时长/朝向，未改的本地文本不重写；图片 ID 变化或清除预览标记时更新图库身份，应用服务器新图但图库列表尚未到时也能保留该 ID，不强制回退首张。客户端 `applyServerSync` 仅在 `OK` 时先做权威采纳，随后处理既有结果/上传回执，若有字段变化就重建控件显示新值，否则只更新可用状态；失败不清草稿。接收其他系统快照不影响当前目标；打开中的屏幕或后台缓存均能收到对应更新，重新打开/刷新也从同一权威快照恢复。
- **底座下方红石**：`SpecialFlagBlockEntity.measurePower` 仍然从底座到顶饰逐格取六向普通信号与直接信号最大值，其中底座这一格另外取 `base.below` 的 `getSignal(..., Direction.UP)` 与 `getDirectSignal(..., Direction.UP)`，由纯函数 `FlagRedstoneSampling.basePower(regular, below)` 钳制合并。并非替换其他方向的采样，也不新增独立计时器或假的右键；底座下方的线/电源输出经真实方块状态进入原有聚合、基线及 `FlagRedstoneRule.triggeredAction/Edge` 零交叉边沿判定。`javap` 核对本地 Forge 47.4.0 映射的 `RedStoneWireBlock.getSignal`：`Direction.DOWN` 返回 0，`Direction.UP` 返回线当前 `POWER`，故向下查询不能看见正下方红石线，向上查询才是该面的输出。

### r14 最终实际验证结果（2026-12-26）

- **增量逻辑测试**：首次直接离线 wrapper `logicTest` 为 57/57；新增 `FlagConsoleSynchronizationTest` 后再次执行 `logicTest` 为 **63 tests found / 63 successful / 0 failed**。新增 6 项覆盖输入默认与非有限修复、底座下方输入取最大值/边界夹取、权威变换仅更新变化字段且保留其他草稿与取消预览、规则单沿采纳与隐藏零值、移动输入仅更新变更字段、图片身份采纳/预览清除；既有 57 项继续回归通过。纯逻辑不启动 Minecraft、不模拟真实收包或世界方块，因此不是双客户端或红石端到端测试。
- **完整构建与产物**：显式 JDK17 环境、`build --offline --no-daemon --no-watch-fs --console=plain --max-workers=1`，退出码 0，**BUILD SUCCESSFUL in 13s；63 tests found / 63 successful / 0 failed**，只有既有弃用警告。成品 `build/libs/yutong-flag-0.1.0-r14.jar`，**217,205 字节 / 139 条目**，SHA-256 `3BB8525D969AB14BB91F1489C2E3D890307C7C7929FC5090DE0E7613EA468F79`。解包确认 `modId="yutong_flag"`、版本/ MANIFEST `0.1.0-r14`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、个人使用许可、Forge `[47,)`、Minecraft `[1.20.1,1.21)`；中英 lang 各 116 键；`FlagConsoleInputs`、`FlagRedstoneSampling`、`FlagGuiDraft`、`FlagControlScreen`、`SpecialFlagBlockEntity` 类均在新 jar；控制盘模型引用正确，保持 r13 的 1,451 字节原贴图。历史 r01～r14 共十四枚 jar 全部保留，无 `clean`、不覆盖旧产物。
- **专用服务端冒烟**：显式 JDK17、离线单 worker `runServer ... -PsmokeTicks=100`，退出码 0，**BUILD SUCCESSFUL in 33s**。Forge 47.4.0 / Minecraft 1.20.1 / Java 17.0.8；`Done (2.389s)!`，完成 100 ticks 后开发烟测自动停服，overworld、the_nether、the_end 全部保存，无模组异常或崩溃。只有开发缓存版本 r13→r14 等常规提示；进程已退出，无残留 Java。
- **需要真实客户端/世界手工验收**：本代理没有打开真实 OpenGL 客户端，未用两个玩家/核心与控制盘同时提交检测实时画面，也未在 r14 世界搭红石线验证底座下方实际通断。已有纯逻辑测试和 Mojmap 字节码方向核对只能支持实现推理，不应写成已经实机通过。建议备份后验收：由核心 GUI 提交移动参数、外观与规则，控制盘应即时对应；反向由已绑定盘提交核心也应即时对应。局部只应用幅度时另一界面只变幅度，不改未应用的姿态/规则草稿；未提交的输入不被别的界面清除；改名后盘仍跟随并显示新名，拆塔/换核心后旧盘只读且重新绑定不继承旧输入。底座下方红石线通电应触发上升沿/对应动作，断电触发下降沿/停止；持续通电不重触发。若异常请保留客户端和服务端日志、塔体示意和所填参数。

## r15 原生多选本地图库、图库隔离与上传并应用

r14 已交付后，用户基于核心控制台截图与服务端 `gallery` 目录截图反馈：加载本地 PNG 的按钮逻辑需要按 Windows/macOS 原生文件管理器方式一次选择多张照片；本地图库与服务端图库应分开；服务端目录里为什么在多出来的图片？同时要求核对“上传并应用”是否按界面草稿提交。r15 修复并明确这些边界，协议由 `8` 升为 `9`，两端须同时升级。此次不修改任何配置项、命令、方块/物品注册名、身份证 NBT、许可或旧 jar。

### 三个不同层次与文件重复来源

- **客户端会话本地图库**：`logic/LocalImageGallery` 只在客户端内存维护路径集合；`FlagControlScreen.LOCAL_GALLERY` 与按维度的服务端图库 `GALLERY_IDS`、草稿 `FlagGuiDraft` 无关。原生文件对话框选中后先读取校验，列表保存规范化绝对路径，当前高亮文件才读入内存供透明预览；退出当前服务器会话清空，重启客户端不保留，关闭并重新打开仍在同一次会话内保留。它不向服务端写文件、不发布图片、不上传缩略图；点击上传才发送完整的原候选 PNG 字节（仅在内存分块）。`移除`只移除本地列表当前高亮条目，不删除用户磁盘文件；不同路径即使内容相同仍是两个本地条目（按路径去重）。
- **服务端共享规范图库**：仍是管理员目录 `<config>/yutong_flag/gallery` 与 `ServerImageLibrary`，客户端只拿按内容寻址的 64 位小写 SHA-256 ID 列表并按需下载；客户端上传完成由服务端规范化并写入新的/已存在的哈希文件。管理员 `/flag image`/`/flag gallery` 的原始命名 PNG 导入源仍保留，规范化后的哈希文件是渲染/分发的缓存，两者可能同时存在且字节不同。这不是 r15 本地多选复制出来的，也不是第二份服务器旗面数据。r15 没有自动搬移或删除用户 gallery 已有文件，升级时如需整理请先备份并由管理员自行决定。

### 客户端交互

- 右侧仍保留原有姿态、对称、幅度/滑条、预览与上传能力，面板高度从 `360` 调为 `384`；主操作排列为上行“添加本地 PNG…”/“上传并应用”，第二行“本地图库 N/M”/“移出本地图库”，第三行“服务端图库 N/M”/“应用图库图片”，第四行“应用姿态”/“清除图片”。红石页控件逻辑未改。状态行随之为 `y+348`，核心底部提示 `y+364`；远程控制盘底部名称输入/绑定按钮移到 `y+365`/`y+364`。r11 四档滑块、r13 改名按钮/名称输入及 r14 双向草稿逻辑保留，未以新界面重做。
- `pickLocalPngFiles` 使用 `java.awt.FileDialog.LOAD`、`setMultipleMode(true)` 并读取 `getFiles()`，不在 Java 侧安装扩展名过滤器，窗口由平台提供并按系统原生方式多选；取消/空结果直接保留旧选择。`chooseLocalImages` 对每个文件校验：不是目录、非空、字节数不超过客户端预览上限 `64 MiB`、PNG 八字节签名、`ImageIO` 可解码、宽高为正且总像素不超过 `64M`。有效文件按选择顺序交给本地图库；混有无效项时保留有效项并记录首个错误，全部无效不加入任何项。服务端阈值可更严，客户端预览通过不代表能上传。
- `LocalImageGallery.addAll` 将路径转为绝对并规范化，以插入顺序去重；选入后首个新加入路径成为当前项，若全是已有路径则选择所选的第一个已有项而不增加条目；没有新增/取消不破坏已有列表。`next()` 只循环本地图库并始终显示本地预览；`deactivate()` 在切回服务器预览/提交其他外观时暂时隐藏但保留路径与高亮；`removeSelected()` 只删当前本地路径、清选择并停用本地预览，不操作磁盘或服务器列表，余下文件可用本地图库按钮重新选择。`clearSessionState` 随客户端会话清理。
- 本地项点击后按需重新读取文件，使用现有 `ClientImageCache.putLocalPreview` 的会话内动态纹理槽，不生成 PNG 文件副本。读不到/已损坏/超限不延续旧预览，显示失败结果；`dropStagedLocal` 只清暂存字节与本地激活状态，不清本地路径列表。切换服务端图库、应用已有服务端图片/草稿姿态或清除均不会偷偷把本地候选上传；上传进行中本地/服务端轮换、移除与提交编辑禁用。上传成功清除暂存本地预览；失败保留本地候选供重试。
- “上传并应用”点击时要求授权可写、服务端 `canUpload`、本地激活且有暂存字节，并把当前草稿解析为完整 `FlagTransform`（七项数值/四档幅度/镜像）；解析非法本地拒绝，不把非法草稿送入传输。`PendingUpload` 构造时同时冻结 PNG 字节副本、该变换和分块数，之后 sync 或另一界面修改不改变进行中的请求。非 OP 仍可添加/轮换多张本地候选并预览，但不能开始上传，服务端仍独立强制上传 OP。

### 线格式与服务端提交顺序

- `ImageUploadPacket` 顺序为 UUID `transferId`、`ControlTarget`、八项 float（`offsetX/Y/Z/scale/yaw/pitch/roll/waveAmplitude`）、varInt 对称 ID、`totalChunks`、`index`、字节数组；`ModNetwork.PROTOCOL="9"`，其他包不变。r15 的一个传输只对应点击时的一份姿态，所有分块必须保持一致，不把一个上传拆成多旗杆操作。
- `ImageTransferManager.accept` 仍在服务端线程校验 OP、传输与目标/姿态非空、完整姿态在当前配置内合法。首块不合法立即回 `INVALID_PARAMS`；已存在同一传输遇到非法姿态清除并回应该传输，避免客户端挂在上传中。新传输只允许从索引 `0` 开始；同一传输的 `target` 或 `transform` 与首块不等、顺序错误、超块数或块大小限制都会清理并失败回包。正常顺序收集后完整解码并规范入库，再调用四参 `FlagService.assignUploadedImage`；成功回传 actor 状态同步并按既有机制广播更新后的服务端图库。
- `assignUploadedImage(player,target,imageId,transform)` 必须再次通过有效玩家/目标/合法 64 位规范 ID、OP、请求限流、`authorize` 交互授权、完整姿态范围（含幅度上下限与镜像有效性）及图片实际存在校验，才一次性修改核心记录的图片 ID 和整套姿态；旋转按既有规则归一化后写入 `pole.setRecord`，同步旗面实体并通知其他查看者。此前任何校验拒绝都不修改当前图片、姿态或幅度；若只是入库成功但应用被拒，已生成的规范缓存也不等于已应用到旗面。成功结果由 `FlagControlScreen` 的 r14 字段级权威采纳更新对应核心/控制盘草稿，未涉及字段的本地输入仍保留。旧 r14 分块不含姿态，两端混用会被协议/解码边界拒绝或被新服务端视为非法，必须同时替换。

### r15 最终实际验证结果（2026-12-26）

- **增量逻辑测试**：首次新增用例暴露新测试本身的两处期望写错，修正测试后最终离线单 worker `logicTest` / `build` 退出码 0，**68 tests found / 68 successful / 0 failed / 0 skipped / 0 aborted，16 个容器成功**。新增 `LocalImageGalleryTest` 的 5 项验证多选保序与路径规范化去重、纯重复选择不增项、追加选择优先首个新项、本地循环回绕/停用保留、仅移除高亮条目及空列表行为；原 r14 的 63 项继续全部回归通过。纯逻辑不启动 Minecraft，不模拟文件对话框、不验证 PNG 解码或网络事务。构建与冒烟结束后核对无本次项目残留的 Gradle Java 进程。
- **完整构建与产物**：显式 JDK 17、离线单 worker `build --offline --no-daemon --no-watch-fs --console=plain --max-workers=1` 退出码 0，**BUILD SUCCESSFUL in 14s；10 actionable tasks: 6 executed, 4 up-to-date**，68/68 成功，仅既有弃用警告。成品 `build/libs/yutong-flag-0.1.0-r15.jar`，**222,637 字节 / 141 条目**，SHA-256 `48C2A8B16B0DAE7B3BC07CD875F3022F7308527CFCA88032699E3C44BA8A247E`。实际解包确认 `modId="yutong_flag"`、`version="0.1.0-r15"`、`Implementation-Version: 0.1.0-r15`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、个人许可、Forge `[47,)`、Minecraft `[1.20.1,1.21)`。中英语言资源各 **119 键**，包含本地多选按钮/位置/移除/空列表提示与新结果文案；新 `LocalImageGallery`、修改后的 `ImageUploadPacket`/`ImageTransferManager`/`FlagControlScreen` 等均在成品；MANIFEST 和许可仍打包。历史 r01～r15 共十五枚 jar 全部保留，无 `clean`。
- **专用服务端冒烟**：显式短连接超时、离线单 worker `runServer ... -PsmokeTicks=80` 退出码 0，**BUILD SUCCESSFUL in 29s**。Forge 47.4.0 / Minecraft 1.20.1 / Java 17.0.8，`Done (2.254s)!`，开发烟测在 80 tick 后停止并保存 overworld、the_nether、the_end，无模组异常。日志仅常规开发缓存版本等提示，未用真实玩家连接，无自动选图或上传。
- **需要实机验收的边界**：本代理没有操作真实 OpenGL 窗口，不能声称已肉眼验证原生文件框多选、四行按钮/标签截断、中英文/不同 GUI Scale、四档滑块/底部名称输入在新高度下的点击，也未跨真实 Windows/macOS 验证原生窗口。没有实际用 OP 客户端走通多选→透明预览→本地轮换/移出→上传并显示进度→成功后核心/已绑定控制盘同步；未做并发上传与本地/远程其它修改竞争、超大/损坏/只读/被中途删除文件、非 OP 上传禁用、限流/超时/重试、旧 r14 客户端连接的真实端到端测试。服务端编码/验证/列表纯逻辑与字节码核对不能替代这些实测。若上传/预览异常，请记录所用系统、选择的文件数量/大小、结果提示和客户端与服务端日志再定位。

## r16 原生多选、窗口适配与实体投影

### 用户反馈与根因

- 用户截图显示“添加本地 PNG”弹出“选择文件夹”，确认 r15 的 `java.awt.FileDialog` 在该 Windows 环境不能被当作可靠的 Explorer 式文件窗口；r15 文档声称平台原生多选能直接满足 Windows 体验过于乐观。r16 Windows 路径改由隐藏的 STA `powershell.exe` 运行 WinForms `OpenFileDialog`，明确 `Multiselect=true`、`CheckFileExists/CheckPathExists=true`、`RestoreDirectory=true`，过滤项为首选 PNG 并保留所有文件；不依赖用户当前 PowerShell 工作目录或控制台输出编码。日志不写回选路径，不使用外部网络。
- 用户使用 GUI Scale x3 正常，但 x4 下逻辑视口变小，固定 600×384 控件会被裁切。根因是只设置了窗口宽高而未按实际 `guiScaledWidth/guiScaledHeight` 适配；r16 不按猜测的固定 x4 像素写死，而对任何逻辑视口求 `min(1, availableWidth/600, availableHeight/384)`，保留 4 逻辑像素边距，等比居中。保持 x3/大窗口原尺寸，不把用户设置改成 x3。
- 用户指出光影下旗面无影子。r10～r15 渲染器显式写 `shadowRadius=0`，且几何用普通半透明类型；仅恢复半径不足以改变按不透明裁切参与阴影的队列类型。r16 改为 `entityCutoutNoCull` 并在构造将 `shadowRadius=0.6F`（Mojmap Forge 47.4.0 符号 `f_114477_`）。不改变波网格、顶点绕序、法线、透明通道纹理内容、姿态、服务端运动或碰撞。

### 实现和边界

- `NativeImageChooser.pickPngFiles` 按 OS 选路径：Windows 子进程读取状态、仅回传每行 UTF-8 路径的 Base64；Java 负责解码，非法行跳过，取消返回空列表。PowerShell 非零退出抛 `IOException`，Windows 调用处回退 Swing。macOS AWT 多选、其余桌面的 `JFileChooser` 文件多选是独立分支；不声称本代理在三种系统逐一实机验证。构建成品存在对应选择器及 PowerShell/WinForms 调用常量；独立的 PowerShell AST 解析脚本 0 语法错误，没有在用户桌面自动弹框。
- 选择器只返回选中本地文件路径，原有 `FlagControlScreen` 的逐文件读取、大小、PNG 签名/解码、像素上限、本地图库、动态纹理预览、上传按钮与 OP 校验保留。原生多选不等于批量上传；不会后台导入服务器 gallery、复制源文件或删用户图片。`FlagDialogSelection.decode` 仅白名单解析回传内容并以规范化路径去重；未通过客户端预览的文件不会进入候选，服务器仍独立验证所有上传。
- `FlagScreenFit.fit` 生成只读 `(scale,originX,originY,width,height)`；`FlagControlScreen.render` 在背景后用 `pushPose/translate/scale` 绘制全部原有控件并在 `finally` 恢复，传到控件的鼠标坐标取逆映射后向下取整，拖动/滚轮增量除同一 scale，点击只在绘制矩形内分派。EditBox 光标/选字、四档滑块指针到档位、红石页、图库按钮和右键绑定没有改语义；缩小只影响显示逻辑像素，文本、预览、状态与提示随画布整体缩放。
- 没有改变文件格式、NBT 或网络字段：`ModNetwork.PROTOCOL="9"` 保持，r16 不要求重新上传、重新绑定或重建塔。用户实机截图出于 r15，r16 新窗口与视觉仍需在 r16 客户端确认。

### r16 实际验证（2026-12-26）

- **纯逻辑回归**：新增 `FlagDialogSelectionTest` 3 项与 `FlagScreenFitTest` 4 项，连同 r15 的 68 项共计 75 项。最终直接离线 wrapper `logicTest`：**75 tests found / 75 successful / 0 failed**，BUILD SUCCESSFUL in 2m 5s。测试涵盖回传顺序与 Unicode/空格解码、取消/坏行/去重、正常/x4 缩小/留边与鼠标逆映射；不启动 Minecraft、不打开任何原生窗口、不检查实际 OpenGL 像素。
- **构建排障**：最初完整 build 在 Gradle daemon worker 长时间停在网络读取；线程栈定位为 ForgeGradle `EnvironmentChecks.testServerConnection` 的外部可达性探测，即使任务参数 `--offline` 仍会先尝试检查。结束卡住 JVM 后仅为本次命令设置 `sun.net.client.defaultConnectTimeout=3000` 与 `sun.net.client.defaultReadTimeout=3000`，离线构建立即完成。未改项目依赖版本或永久代理设置，也未删除历史产物。
- **完整构建/成品**：显式 JDK 17、离线单 worker `build --offline --no-daemon --no-watch-fs --console=plain --max-workers=1` 退出码 0，**BUILD SUCCESSFUL in 15s、75/75 成功**，仅既有弃用提示。`build/libs/yutong-flag-0.1.0-r16.jar` **230,075 字节 / 144 条目**，SHA-256 `96A0EB1BFEDA7E946FA94EF53518A1CBB09D34918DB770F96DF727C7EDE0CFFD`。解包核对 `modId="yutong_flag"`、`version/Implementation-Version=0.1.0-r16`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、个人许可、Forge `[47,)`、MC `[1.20.1,1.21)`；中英 lang 各 **119 键**（r15 起无新文案）；新 `NativeImageChooser`、`FlagDialogSelection`、`FlagScreenFit` 和修改后的 Screen/Renderer 均在包内，历史 r01～r16 共十六枚 jar 保留。
- **字节码核对**：r16 成品渲染器构造写入 `0.6f` 到重混淆字段 `f_114477_`，`render` 调用映射 `m_110458_`；本地 ForgeGradle `build/reobfJar/mappings.tsrg` 明确 `f_114477_=shadowRadius`、`entityCutoutNoCull(ResourceLocation)→m_110458_`。成品 `FlagControlScreen` 引用 `FlagScreenFit.fit/containsLogical/toDesignX/Y/Delta` 与多选方法；`NativeImageChooser` 类含 WinForms `OpenFileDialog`/`Multiselect` 脚本及 WIN/Swing/AWT 分支。字节码仅证明打包的调用，不等同真实桌面操作或渲染截图。
- **服务端冒烟**：同短网络超时、离线单 worker `runServer -PsmokeTicks=100` 退出码 0，**BUILD SUCCESSFUL in 30s**；Forge 47.4.0 / MC 1.20.1 / Java 17.0.8，`Done (2.622s)!`，100 tick 后停服保存 overworld、the_end、the_nether，无模组异常，检查后无残留项目 Java 进程。日志仅常规缺失语言 mods.toml、开发缓存/资源 schema 警告；专用服务端无真实客户端、玩家或旗面，不可能验收文件框、GUI 或光影。未伪造原生窗口已实测；建议用 r16 客户端复测 Windows 多选/中文路径/取消、x4 点击四档滑块及按钮、带光影时观察裁切影子。

### r17 配置中文化与实际验证（2026-12-26）

- **改动边界**：用户实机确认 r16 可用后要求翻译配置文件的英文说明，并约定极小改动只重新构建、不运行服务端冒烟。`src/main/java/com/yutong/flag/config/FlagConfig.java` 中 19 条说明翻译为中文，`requiredPermissionLevel` 用当前准确的权限范围表述。键名、默认值、数值范围、校验与所有访问器原样保留；没有修改客户端、服务端逻辑、网络协议、语言资源或存档。自动 `#Range:` 行属于 Forge，未通过改写配置框架强行去除。
- **完整构建**：`mc_gradle build` 首次在 single-use daemon 启动处超时，确认无残留 Java 后使用已有 JDK 17 直接以离线单 worker wrapper 构建，退出码 0，**BUILD SUCCESSFUL in 16s**；`logicTest` **75 tests found / 75 successful / 0 failed**，仅既有弃用提示。此次没有执行 `runServer`、100 tick 冒烟或实机客户端操作，也不声称已有配置会自动重写旧注释。r16 实机确认继续作为视觉/交互验收依据；r17 不改变运行时行为。
- **成品核对**：`build/libs/yutong-flag-0.1.0-r17.jar` **230,295 字节 / 144 条目**，SHA-256 `4C60C6E414E9FE99AAE0194944845EDCAFB7359EE811A67A7B041B344E743D8E`。`META-INF/mods.toml` 核对 `modId="yutong_flag"`、`version="0.1.0-r17"`、Forge `[47,)` / MC `[1.20.1,1.21)`，`META-INF/MANIFEST.MF` 的 `Implementation-Version` 为 `0.1.0-r17`。从成品读取 `FlagConfig.class` 的 UTF-8 常量，确认中文新说明存在、对应旧英文说明已消失；历史 r01～r17 共十七枚 jar 保留。已有 `config.toml` 如需中文说明，先备份并记录自定义值，再移除旧文件让 Forge 下次启动重新生成并恢复自定义值。

### r21 GitHub 元数据与发布记录（2026-12-26）

- **用户请求与范围**：用户确认发布介绍的 GitHub 地址尚空，并要求把模组中缺失的 GitHub 部分填入。此前仓库已公开于 `https://github.com/YutongWind/yutong-flag`，问题跟踪使用其 `/issues`。依据 Forge 1.20.1 的 `mods.toml` 文档，`issueTrackerURL` 是顶层字段，项目展示链接 `displayURL` 属于 `[[mods]]`。没有把 `updateJSONURL` 填成仓库主页或猜造更新清单，也没有改动作者署名、邮箱、许可字段和英文简介。
- **实际改动**：`src/main/resources/META-INF/mods.toml` 新增 `issueTrackerURL="https://github.com/YutongWind/yutong-flag/issues"` 与 `displayURL="https://github.com/YutongWind/yutong-flag"`；`gradle.properties` 改为 `mod_version=0.1.0-r21`；README、发布介绍与本文档同步当前版本、链接和上述边界。没有修改 `ModNetwork.PROTOCOL`（仍为 `9`）、`FlagConfig`、Java 逻辑、模型/贴图/语言资源或依赖。r21 不声称包含 r18～r20 的任何动画或渲染改动；那些版本号已由本地历史标签占用，因此本版顺序使用 r21。
- **构建与回归**：使用已有 JDK 17 直接运行项目 wrapper，参数为 `build --offline --no-daemon --no-watch-fs --console=plain --max-workers=1`，退出码 0，**BUILD SUCCESSFUL in 13s**，10 个任务中 5 个执行、5 个为最新，仅报告既有 Gradle 9 弃用提示。`logicTest` **75 tests found / 75 successful / 0 failed**，18 个测试容器全部成功；`compileJava`、`compileLogicTest` 等复用已编译且被任务输入追踪的输出，资源处理、打包、重混淆与最终构建实际执行。未因版本号变更误称重新跑遍运行时功能。按仅元数据的小改动边界未执行 `runServer` 或 100 tick 冒烟；未实机点击 Forge 模组菜单的两个链接。
- **成品核对**：`build/libs/yutong-flag-0.1.0-r21.jar` **232,869 字节 / 144 条目**，SHA-256 `16DCD3BE2F2C60121A83C8BBD30E7B4F591E360BD7F7BB7E40FE44702E132316`。实际从成品读取 `META-INF/mods.toml` 确认版本 `0.1.0-r21`、`modId="yutong_flag"`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、两项 GitHub 地址、Forge `[47,)` 与 MC `[1.20.1,1.21)`；`META-INF/MANIFEST.MF` 的 `Implementation-Version` 为 `0.1.0-r21`。成品保留核心类，未生成嵌套 Jar；此前全部构建产物保留，本次新增 r21 成品。Forge 菜单中按钮的具体外观与点击后的系统浏览器由 Forge 和桌面环境决定，本记录仅确认打包元数据的字段与 URL 正确。

## r22 远距离旗帜显示（2026-12-26）

### 需求与实现路线

- **用户请求**：希望像 MTR 铁路的轨道实体渲染那样，让旗帜实体隔很远也能看见。r22 借鉴的是“独立于普通实体追踪的客户端场景渲染”思路，没有引入 MTR 依赖，也没有把轨道渲染代码复制进项目。
- **服务端持久描述**：核心的完整记录仍由核心方块实体保存，红石规则、图片、动画状态和运动权威不变。`FlagDirectorySavedData` 在路由索引旁增加轻量可选显示条目，`FlagWorldViews.capture` 从有效核心、已保存记录、当前实体位置与剩余移动 tick 生成 `FlagViewState`；`FlagViewState.isValid` 检查 UUID、维度资源路径、杆坐标、图片 ID、变换字段、朝向、参考系及运动状态。`FlagViewStore` 以 UUID 幂等 upsert/remove，按维度筛选，非法或损坏数据不发布。登录、激活、改名、姿态/图片应用、开始/停止/重置/完成移动、核心拆毁/失效及存档恢复路径刷新或撤销公开显示；仅为描述按需广播，不逐帧发送位置或网格。
- **独立协议**：协议从 `9` 升到 `10`（r22 不兼容 r21 或更早客户端/服务端）。`FlagViewSyncPacket` 只承载公开的显示信息，带 present 的更新/移除、长度受限字符串、完整姿态与运动计划；客户端 `FlagViewStore` 对无效更新安全忽略。不是授权控制台快照的替代品，不携带图片字节、本地路径、控制盘 UUID 或红石规则。登录时同步、退出或切换服务器时清理客户端索引。
- **共用几何，两套可见范围**：`FlagShapeRenderer` 保留原旗面网格、纹理 alpha 裁切、姿态、镜像、柔波、缓动及近处实体的正常投影；`FlagEntityRenderer` 与新增 `FlagWorldRenderer` 共用它。`FlagWorldRenderer` 在客户端 `AFTER_ENTITIES` 阶段运行，只处理当前维度中已缓存的有效状态，并把 `level.entitiesForRendering()` 中实际绑定到同一核心的 `FlagEntity` 排除在补画集合之外；近距离仍由原实体路径画一次，无跟踪实体时才由远景通道补上。不会为了显示把原实体追踪范围改成无限，也不改变碰撞或实体剔除。
- **真正的远景范围**：仅绕过实体追踪不够，原版透视仍会在世界默认远裁剪面之外切掉补画，雾也会吞没远旗。`FlagWorldRenderer` 根据相机到杆、偏移、缩放后的旗面宽度/高度估算最远可见距离，需要时从当前透视的垂向焦距恢复 FOV，以同一帧缓冲宽高比重建更远 far plane（设置合理数值上限避免非有限值），并仅为该批无雾设置着色状态与投影排序；`finally` 恢复原投影、雾起点/终点/形状，之后世界阶段不受影响。默认雾、实体光暗、光照和裁剪仍由实际客户端/光影实现决定；不承诺与所有光影或渲染模组兼容，远距补画不创建新的阴影映射或实体追踪。
- **离散运动与图片**：`FlagWorldRenderer` 对移动状态按到达客户端的权威起点、终点、剩余 tick 与本地单调时钟，用现有纯逻辑 `FlagMotion.sampleY` 连续采样；停止/重置/完成以新状态替换，不持续发包。只引用客户端已经加载且校验过的服务端规范图片，必要时沿用既有请求/缓存机制；未拿到纹理不显示伪造图片。旗杆、底座、顶饰仍然是普通方块，继续受区块加载与方块视距控制；本版不强制加载区块，不改变任何配置键、默认值、命令、GUI 或上传权限。

### 文件与验证边界

- **新增**：`client/FlagShapeRenderer`、`client/FlagWorldRenderer`、`logic/FlagViewState`、`logic/FlagViewStore`、`logic/FlagWorldViews`、`network/FlagViewSyncPacket`、`test/logic/FlagViewStateTest`。**修改**：`client/FlagEntityRenderer`、`ClientPacketHandler`、`ClientSessionEvents`、`ClientImageCache`、`entity/FlagEntity`、`CommonEvents`、`FlagDirectorySavedData`、`FlagService`、`ModNetwork`、`gradle.properties` 及用户文档。未新增语言键或配置项，未改模型、贴图、图库权限与操作方式。
- **新增自动测试（9 项）**：`FlagViewStateTest` 覆盖合法静止/移动/极限范围状态、无效 UUID/维度/坐标/图片/朝向/变换拒绝、非法运动时钟、facing 到 yaw 映射、存储重复 upsert 幂等、维度隔离、非法包忽略、更新/移除、远距离运动 `sampleY`、会话清理与畸形 NBT 回退。它们是不加载 Minecraft 的纯 JUnit 测试；编码格式、客户端同步生命周期和渲染帧须由构建、源码/字节码核对及真实客户端补足。
- **编译与完整构建**：使用已有 Oracle JDK 17.0.8、项目 Gradle Wrapper 8.8，显式关闭 ForgeGradle 联网环境探测并离线单 worker 执行；`compileJava` 先通过了两轮实际编译（初版、最终远投影/雾方案），改版本到 `0.1.0-r22` 后完整 `build --offline --no-daemon --no-watch-fs --console=plain --max-workers=1` 退出码 0，**BUILD SUCCESSFUL in 11s**。`logicTest` 报告 **84 tests found / 84 successful / 0 failed / 0 skipped**，19 个测试容器成功、0 失败；`test` 任务由项目配置跳过，实际回归由专用 `logicTest` 运行。此次工作区中 r18～r20 的本地构建不属于发布成品，不删除任何旧产物，也未对 r18/r19/r20 动画做新宣称。
- **成品核对**：`build/libs/yutong-flag-0.1.0-r22.jar`，**254,607 字节 / 151 条目**，SHA-256 `D41B203A90BA1CD904F8272E945AAE238151F504E2DC48E456AF55D22EE59459`。实际解包确认 `META-INF/mods.toml` 中 `modId="yutong_flag"`、`version="0.1.0-r22"`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、GitHub 项目主页/反馈地址、Forge `[47,)`、Minecraft `[1.20.1,1.21)`；MANIFEST 的 `Implementation-Version` 为 `0.1.0-r22`；r22 新增的状态、存储、同步、共用与远景渲染类均已打入成品。旧版本 jar 保留。
- **专用服务端冒烟**：同显式 JDK 17 离线单 worker `runServer -PsmokeTicks=100` 退出码 0，**BUILD SUCCESSFUL in 27s**；日志显示 `Done (2.481s)!`，到 100 tick 由开发冒烟处理器停服并保存三个维度，无异常、无模组报错。该冒烟证明服务端可加载本版类与生命周期，不含真实客户端玩家、渲染帧或跨距离/跨维度实测。
- **尚未实机验收**：本代理没有带 OpenGL 的客户端窗口，未看到实际远景是否清晰、是否被自定义光影/着色器雾效遮盖、是否与投影/地形深度一致、旗帜移动是否与近处完全同步、FOV/宽高比变化下是否有轻微跳动，也未在真实双端网络里验证登录、重生、跨维度、退出重进、多人并发更新/拆塔/卸载区块。请在 r22 两端同时安装后，从超出普通实体追踪距离的位置观察静止、移动、姿态变换、透明 PNG、清图、拆塔和被山体遮挡等场景，并保留日志与截图以便定位；不要把自动测试或服务端启动冒烟当作已肉眼通过。

## r23 单旗绘制与核心独立生命周期（2026-12-26）

- **用户反馈**：升旗时同一根核心旁同时出现上下两面旗（用户环境截图来自 ComplementaryReimagined + EuphoriaPatches）；并要求把原来依赖底座、特殊杆、加高杆、顶饰四段的系统改为只在核心中维护。放下核心便成立，装饰件可独立拆放；核心放置/破坏是系统建立/释放的边界。以下为 r23 的最终实现与验证。
- **统一近距权威、消除两套时钟**：r22 虽意图只在没有跟踪实体时补画，但近距实体仍走原版追踪位置与渲染姿态，旗布却由 r22 `getRenderY` 的独立墙钟计划计算，意图排除的范围与实际绘制者仍可能错配。r23 的 `FlagEntityRenderer` 不再自行推算移动高度：`FlagEntity.getRenderY(partialTicks)` 直接返回原版 `getPosition(partialTicks).y`，规范近距实体的布面和原版阴影共享插值位置、同一个 `FlagShapeRenderer`。`FlagEntityIdentity.canonicalId/isCanonical` 是纯 Java 规则，同核心所有存活的客户端绑定实体中只取最小实体 ID，其他副本连同其阴影均不绘制；ID 稳定，不会在两个副本之间逐帧闪烁。
- **远通道严格补缺、不抢画**：`FlagWorldRenderer` 仅在规范近距追踪实体不存在时为该核心绘制一次旗布，仍使用原世界视图、运动采样、纹理缓存、远投影与独立雾批次。即使旧服务端暂时同时跟踪一个非规范副本和一个未追踪的规范实体，非规范副本不画且不会错误抑制远通道；一旦规范实体进入追踪，远通道立即让位。这里没有把实体追踪范围改成无限，没有新增普通实体、Mixin 或第三方依赖。近距画布与阴影路径保留，原版和光影是否在特定通道使用它们仍取决于渲染器。
- **服务端单一视觉生命周期**：`FlagService.ensureCore` 是新建/恢复的统一幂等入口；新核心保留原目录/名称规则，创建一条 `FlagRecord` 和一个绑定实体。`findBoundFlag` 遍历同核心的捆绑实体，选留一个并 `discard()` 其余重复副本，`discardBoundFlags` 清掉全部；外观/姿态/图片同步只作用于选留实体。加载旧核心、放置、右键、保存恢复与控制操作均不会重复生成；成功移动完成后仍刷新显示。r22 公开世界视图及协议升为 **11**，本轮未改 `FlagViewSyncPacket` 线格式；r23 与 r22 或更早版本不能混用。
- **放下即系统、无需激活**：`SpecialFlagBlock` 保留原方块属性以免破坏旧世界/资源兼容，但放置 `setPlacedBy`、服务端加载与右键都会调用同一 `ensureCore`；不再检查完整塔形、不再要求下界之星、不再消耗它，也没有“先激活”操作。核心 `ACTIVATED` 方块状态的旧资源保留供兼容，BE 的运行时 `activated` 字段与 `setActivated` 已移除，`isActivated()` 只表示保存的 `FlagRecord` 存在；`activated` NBT 仍随保存写出但只是兼容标记，读档不靠它决定是否需要激活。已有有效记录的旧核心连同外观/名称/UUID自动恢复；旧未激活核心无记录时直接作为新核心建立，不复活曾被清除的数据。
- **核心负责保存、失效与释放**：`isCoreStillValid` 只核对核心自身方块/BE坐标、维度、记录与 UUID 路由一致性，不读取任何邻接装饰；`FlagStructure`、`StructureShape` 及相关旧测试、`PoleBlock.onRemove` 的拆塔调用和 `FlagService.onComponentBroken` 已删除。`onCoreRemoved` 只随核心方块被移除调用，释放目录路由/UUID/名称、移除核心的公开视图、清理实体及核心 NBT。区块卸载只是正常保存，不应当视为拆除；加载时会确保一条实体，不把方块/区块加载改成永久强加载。`reconcileLoaded` 继续只核对已加载核心，未加载条目留待访问；旧 r11 路由迁移只要求核心仍存在并有可迁移记录，不再要求装饰齐全。
- **默认 Y 与装饰边界**：与旧版一致，系统默认旗面挂点在核心方块上方两格（`pole.y + 2`）；实体在完整塔体中原本就独立存在，因此删除装饰不会移走旗面。底座 `flag_base`、普通杆 `flag_pole`、顶饰 `flag_top` 可任意摆放/拆除，仅保留自身模型、碰撞/水体逻辑等装饰属性；它们不驱动系统，不影响命令/改名/上传/绑定与存活。远程控制盘 `useOn` 只接受直接命中核心，立即按当前核心系统绑定；不再扫描其他部件。UI 使用“系统在线/离线”描述生成或缺失实体而不是激活态。
- **红石收敛**：`SpecialFlagBlockEntity.measurePower` 只取核心六邻普通信号与直接信号的最高值，`FlagRedstoneSampling` 及底座下方专用输入已删除。规则仍是核心独立的上升沿/下降沿，读档/新建后首 tick 只采样基线，之后只在零与非零之间切换触发；规则保存成功、拆除核心仍按既有路径同步/清理。旧核心已存规则保留但输入不再包括底座、杆身、顶饰或底座下方，迁移旧世界后应在核心旁接信号重新验收。
- **配置与存储范围**：`gradle.properties` 升 `mod_version=0.1.0-r23`；`ModNetwork.PROTOCOL="11"`。`FlagSystem`/`RedstoneRule`/`MotionInputs` 等既有 NBT 键保留，旧 `activated` 仅兼容，没有要求用户删除配置或重建图片缓存；图片上传/图库/权限边界、远程盘 UUID 绑定、本地草稿、文件名与模型均未重写。中英语言各 120 键并保持键集相同，更新核心/装饰说明、离线在线提示及仅核心红石的文案。
- **自动测试**：新增 `FlagEntityIdentityTest` 3 项，覆盖无序实体列表唯一最小所有者、非规范副本不绘制、最小副本离开后剩余接管、空/null 安全；保留既有关键安全、运动、柔波、图片、草稿、名称、图库/面板与同步测试，移除已不存在结构/塔体红石纯规则测试后共 **85 tests found / 85 started / 85 successful / 0 failed / 0 skipped / 0 aborted，20 containers successful**。最终完整构建为显式 Oracle JDK 17、Gradle Wrapper 8.8、离线单 worker `build`，退出码 0，**BUILD SUCCESSFUL in 10s，10 actionable tasks: 5 executed, 5 up-to-date**。测试不启动真实 OpenGL 客户端或世界，不把纯规则单元测试说成网络/渲染端到端。
- **最终成品核对**：`build/libs/yutong-flag-0.1.0-r23.jar`，**250,536 字节 / 148 条目**，SHA-256 `5170FD4C59AC931A84582E843D3F603459E0D70733B7A3FD9DE641D5AC0CF50B`。解包确认 `META-INF/mods.toml` 为 `modId="yutong_flag"`、`version="0.1.0-r23"`、既有 GitHub `displayURL`/`issueTrackerURL`、Forge `[47,)`、Minecraft `[1.20.1,1.21)`；MANIFEST `Implementation-Version: 0.1.0-r23`。成品含 `FlagEntityIdentity`、更新后的渲染器与核心服务/BE，不含已删除的 `FlagStructure`/`StructureShape`/`FlagRedstoneSampling`。保留 r01～r22 历史产物，未执行 clean 覆盖旧发行版。
- **专用服务端冒烟**：对最终源码构建的成品参数离线 `runServer -PsmokeTicks=100` 退出码 0，**BUILD SUCCESSFUL in 26s**，`Done (2.439s)!`，100 tick 后正常停服并保存 overworld、the_nether、the_end；最终 `latest.log` 8,161 字节，`Exception|ERROR` 匹配 0。服务端无真实玩家或自动布置塔体，只验证加载/运行/保存与开发 smoke 目标，不替代上条所列真实客户端的双旗修复、裸核自动系统、装饰拆除、核心移除界面与红石验收。

## r24 恢复底座红石接收（2026-12-26）

- **用户反馈与范围**：用户确认 r23 的单旗修复与核心独立生命周期后指出，r23 把底座的触发也剔除了；r24 只给旗帜底座恢复红石接收扩展，与核心一起作为输入。不恢复四段塔体成立条件、不恢复整塔聚合、不把底座设成第二个控制器，不修改系统创建/绑定/拆除、旗面绘制、远距通道、GUI 或命令。
- **底座必须直接相邻**：`SpecialFlagBlockEntity.measurePower(Level, BlockPos)` 先对核心调用 `surroundingPower(level, core)`，仍遍历核心六方向，取每一方向相邻方块 `level.getSignal(neighbor, direction)` 与 `getDirectSignal(neighbor, direction)` 的最大值。仅当 `core.below()` 处实际方块为 `ModBlocks.FLAG_BASE` 时，才读取该位置的底座：对底座自身调用同一六方向采样，并读取 `base.below()` 朝 `Direction.UP` 的普通/直接信号。紧贴核心与底座之间的轴线由世界方块状态检查；不是坐标邻近，也不读取杆身、顶饰，或别处的装饰底座。
- **为什么单独读底座正下方**：Minecraft 的普通红石线对朝下的输出为零，而它会给下方方块发送朝上的普通信号；r14 就为此额外采样朝上方向。r24 保留这一读取，只把底座自身六面和正下方朝上的读数交给 `FlagRedstoneSampling.basePower(regular,below)` 取最大并夹在 0～15；r14 的多格整塔循环没有恢复。
- **一处输入、一次边沿**：`FlagRedstoneSampling.linkedPower(corePower, linkedBasePower)` 将核心读数和可选底座读数取最大并限制在 0～15。核心 BE 是唯一执行者，只保留自己的 `lastPower`、`powerInitialized` 和 `FlagRedstoneRule`；底座不需要方块实体、ticker、UUID、初始化步骤或 NBT，不把该内部读数作为电源向外部方块输出。因此核心和底座先后来电只算同一个强度变化：已有任一输入为正时，另一处从无到有不会再次触发上升沿；两处都变为零才形成下降沿，规则下一次才会再接受上升沿。改变正强度但不跨零沿用规则，不重复触发。
- **放置、拆除与基线**：r23 的装饰块破坏不清理核心仍成立；但底座的输入是实时世界状态。拆除或换掉正在供电的联动底座会撤销它贡献的电能，若核心自身仍供电则合并值不归零，否则下一次核心 tick 会从正变零并可能执行下降沿动作；把不供电的装饰拆掉不会产生虚构脉冲。底座接上电源而核心原先无电时，下一次采样会触发上升沿。核心的规则和基线仍保存于核心自身，区块卸载/重载或服务器重启只重建被采样值，不替玩家补发边沿。`reset` 只恢复默认旗面高度与停止运动，不代替下降沿“停止”动作。
- **没有改动的边界**：`gradle.properties` 升到 `0.1.0-r24`；`ModNetwork.PROTOCOL` 仍为 `11`，r23 与 r24 数据包布局相同，建议双端都用同一 r24 成品，不要混用协议 10 或更早版本。没有改 `FlagRecord`、`FlagSystem`、红石规则 NBT、`FlagSnapshot`、配置键、模型、贴图、权限或图库。中英文语言文件各 120 键，仅更新红石页提示：核心自身六面、正下方底座自身六面及底座下方朝上信号，合并为最大强度后只按一次边沿触发，杆身和顶饰不参与，手动控制仍可用。
- **新增与核对文件**：新增 `logic/FlagRedstoneSampling`（纯 Java 采样结果的合并算术）和 3 项回归测试；修改 `block/SpecialFlagBlockEntity`、`logic/FlagRedstoneRule` 的注释、中英文语言文件、版本与文档。源码审阅对照本地 Mojmap 的 `SignalGetter.getBestNeighborSignal`、`getDirectSignalTo` 与 `RedStoneWireBlock.getSignal`：普通六邻按指向邻居的方向查询，朝上可取得红石线自身强度；这些 true Minecraft API 采样由核心 BE 调用，纯 JUnit 只验证传入强度后的合并和边沿行为。
- **实际逻辑测试**：使用固定 JDK 17、项目 wrapper 离线单 worker 运行 `logicTest`。新增测试 `baseReceivesItsOwnNeighboursAndUpwardSignalFromBelow`、`coreAndLinkedBaseShareOneOrInputWithoutDoubleTriggering`、`baseCanTriggerAloneAndLosingTheBaseDropsOnlyItsContribution` 覆盖强度最大值/夹取、单边沿序列、底座独立来电以及移除供能底座贡献。首轮 87/88 通过，失败是测试误以为核心自身已供电为 15 时底座再来电应触发上升沿，实际合并没有零交叉，正确预期为不触发；修正后重跑 **88 found / 88 started / 88 successful / 0 failed / 0 skipped / 0 aborted**，BUILD SUCCESSFUL in 10s。该测试不需要实际打开世界。
- **完整构建与成品**：显式 `JAVA_HOME` 指向 JDK 17，进程环境附加 `-Dnet.minecraftforge.gradle.check.certs=false`，离线单 worker 执行 `build --offline --no-daemon --no-watch-fs --console=plain --max-workers=1`，退出码 0，**BUILD SUCCESSFUL in 9s**，`logicTest` **88 successful / 0 failed**，打包与重混淆成功。`build/libs/yutong-flag-0.1.0-r24.jar`，**251,553 字节 / 149 条目**，SHA-256 `389439F5F1A91DAE4779AD8CA4559ACDED4B118BDA71BF5A3646FA5477B30CC3`。解包核对 MANIFEST `Implementation-Version: 0.1.0-r24`、`mods.toml` 的 `modId="yutong_flag"`、`version="0.1.0-r24"`、显示名/作者/个人许可/GitHub 两地址、Forge `[47,)` 与 Minecraft `[1.20.1,1.21)`；中英文提示为 r24 文案，`FlagRedstoneSampling.class` 已打入成品。r01 起的历史 jar 均保留，没有执行 clean。
- **专用服务端冒烟**：同一显式 JDK 17 与离线单 worker 环境运行 `runServer -PsmokeTicks=100` 退出码 0，**BUILD SUCCESSFUL in 25s**，`Done (2.438s)!`，到 100 tick 停服并保存 overworld、the_end、the_nether；最终 `run/logs/latest.log` 8,226 字节，`Exception|ERROR` 匹配 0，随后 Java 进程为 0。冒烟只验证此版本可加载、运行、保存和停服，没有真实玩家、红石电路或客户端。
- **尚未实机验收**：本代理没有用真实游戏世界点击或布线，不能把构建/纯函数测试当作实际红石接收已肉眼通过。请备份世界后用 r24 双端确认：仅核心接收六面信号；直接紧贴核心正下方的底座由侧面/上方强充能方块或下方红石线供电；底座单独来电和核心单独来电各自可触发；核心通电期间再加底座供电不重复触发上升沿；两路全断才允许下次上升沿；拆掉供能底座/改动其类型后是否按预期下降或保持；杆身和顶饰随意增减不改变系统与红石输入。如实际接线不生效，请记录坐标、底座相对位置、电源类型/充能强度、规则的两沿动作及双端版本，便于核对真实方块信号方向或更新顺序。

## r25 远距旗布的可配置渲染上限（2026-12-26）

- **用户反馈与审阅结论**：用户反馈服务端使用时升旗动画很卡，要求评估加载/绘制实现，并限制无休止渲染，例如默认最大 32 格且能配置。审阅当前 r24 源码后，服务端不生成或提交旗布网格，也不为迎风波浪逐 tick 发送动画包：`FlagEntity.tick` 仅推动计划中的升降高度，每个完成步骤才刷新一次世界显示状态，`FlagWorldViews.syncAll` 在登录时发轻量显示描述；`ImageTransferManager.tick` 在上传表为空时立即返回。真正持续逐帧且 r22 原先没有距离上限的负担在**客户端** `FlagWorldRenderer`：每个公开旗布状态都可能构建三角网格、提交绘制，并扩大整个临时远投影的 far 裁剪范围。用户看到的是联机时的动画观感，因此不能报告“服务端已优化 MSPT”；本版限制的是该客户端通道的额外布面工作，不能控制其他玩家的电脑。

- **配置和单位**：`config/yutong_flag/config.toml` 的 COMMON 配置由 19 增至 20 项，新增 `maxRenderDistance`，默认 `32`，允许范围 `0～1024`，按方块计。半径是**相机位置到旗面当前挂点**（杆坐标各加 0.5，Y 为当前插值渲染高度，即变换前原点）的三维欧氏直线距离，含边界；不是旗面最远角到相机的距离，也不是以玩家脚为中心的圆柱体。`0` 或负值关闭独立远景通道；范围外的值由 Forge 配置校验约束。联机各客户端读取自己的本地配置；专用服务端为玩家代管世界时不会把它的值强塞给远程客户端，服务端管理员不能通过这一项限制所有玩家显卡。

- **每帧筛选顺序**：`FlagWorldRenderer.onRenderLevel` 先取当前维度公开状态并清理无对应状态的插值样本，再读 `FlagConfig.maxRenderDistance()`，非正直接返回。对每个仍存在的状态只做当前高度取值（静止取 anchor，运动中用 `FlagMotion.sampleY` 的墙钟样本），随后计算 `dx=flagX+0.5-camera.x`、`dy=renderY-camera.y`、`dz=flagZ+0.5-camera.z`，调用纯函数 `FlagRenderDistance.isWithin(dx,dy,dz,max)`。超距或非法距离直接跳过：不进入 `Placement`，不调用 `reachFromCamera`（其中对已存图片的查询同时是缺纹理请求触发点）、不扩大远投影、不向 `FlagShapeRenderer` 提交任何顶点。只有半径内且没有精确匹配的规范 `FlagEntity` 的旗帜才由远景通道补画，避免 r23 的双旗重现。

- **距离函数与数值边界**：`FlagRenderDistance.isWithin` 在 `maxRenderDistance<=0` 时返回 false；任一偏移非有限数也返回 false；否则用 `dx*dx+dy*dy+dz*dz <= max*max`（double）。默认 32 时，各轴偏移恰好 32 或 −32 的边界点保留；`Math.nextUp(32.0)` 拒绝；例如 `(-640,480,0)` 距相机 800 在 1024 半径内，而 `(-640,800,0)` 距约 1024.499 被拒绝。平方溢出产生的 Infinity 也不通过上限比较，因此极端坐标、NaN、Inf 不会被误绘。

- **保留原路径与未改变的边界**：半径只约束 r22 的独立全局远景布面通道。已由原版追踪的近处 `FlagEntityRenderer`、正常实体可见距离、阴影和 r23 的单旗所有权不改；`maxRenderDistance=0` 只移除额外的远距复制，不会清掉或截断原版追踪的近距旗。r24 核心/紧贴底座的采样、方块模型/碰撞、命令、GUI、图库、权限、红石规则和 NBT 均不变，也不强制加载旗帜所在区块、不隐藏远的杆身/底座/顶饰方块。r25 仍是 O(全部公开状态) 的轻量扫描及运动插值，不是空间分区；状态表大小由同步的旗帜数量决定，每帧还可能有小量集合遍历分配。半径外不建旗布网格不等于网络同步、遍历或服务端 MSPT 测试为零成本，若大量旗帜仍卡顿应以实际客户端 FPS/GPU 与服务端 MSPT/采样定位。

- **涉及文件**：新增纯 Java `logic/FlagRenderDistance` 和 `FlagRenderDistanceTest`；`config/FlagConfig` 新增可重载的 COMMON 整型项、中文注释和 getter；`client/FlagWorldRenderer` 增加半径提前退出、状态距离判断及相应文档注释；`gradle.properties` 升 `0.1.0-r25`。README、DISTRIBUTION、DEVELOPMENT 中英文/发布说明同步，不改 `ModNetwork`、包布局或 NBT。网络协议仍 **11**，与 r24/r23 线格式相同，建议双端一起更新到 r25；r25 未新增联网字段或远端配置下发。

- **实际测试、构建与成品**：显式 `JAVA_HOME` 指向 JDK 17，进程级 `JAVA_TOOL_OPTIONS='-Duser.language=en -Duser.country=US -Dnet.minecraftforge.gradle.check.certs=false'`，项目 wrapper 离线单 worker。`logicTest` 退出码 0，**BUILD SUCCESSFUL in 9s**，**92 found / 92 successful / 0 failed / 0 skipped**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s**，92 项全部通过并打包重混淆。成品 `build/libs/yutong-flag-0.1.0-r25.jar`，**252,636 字节 / 150 条目**，SHA-256 `41377D9B15E7EB83B41A7D80410544EBAB85E874BF32DF3C85E612511F6AADE3`。解包核对 MANIFEST `Implementation-Version: 0.1.0-r25`，`mods.toml` 为 `modId="yutong_flag"`、`version="0.1.0-r25"`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、个人许可 1.0、既有 GitHub 项目/问题链接、Forge `[47,)` 与 Minecraft `[1.20.1,1.21)`；新距离类和渲染器/配置已打入包。未 clean，保留 r01 起历史 jar。

- **专用服务端冒烟与默认配置实查**：同一显式 JDK 17、离线单 worker 运行 `runServer -PsmokeTicks=100` 退出码 0，**BUILD SUCCESSFUL in 26s**，`Done (2.601s)!`，100 tick 后由开发目标正常停服并保存三个维度，`run/logs/latest.log` 8,913 字节，`Exception|ERROR` 匹配 0。`run/config/yutong_flag/config.toml` 实际生成 `# Range: 0 ~ 1024`、`maxRenderDistance = 32` 与对应中文注释；Java 残留进程为 0。这个烟测只证明 r25 专用服务端能加载、初始化配置、运行并保存，不是性能测试。

- **验收边界**：没有用户的实际世界/性能日志，也没有真实 OpenGL 客户端实测；自动测试证明边界函数和构建成功，不提供“卡顿一定消失”或某个 FPS/MSPT 提升数值。若调低半径后仍有卡顿，请记录单/联机状态、F3 FPS、所用光影、旗帜数量、游戏内修改后的 `/config` 实际值，并在服务端用 MSPT/Spark 等确认是否源于上传传输、区块/方块实体或其他模组；不要仅凭服务端运行时的动画卡顿认定是服务端逐帧渲染。新默认 32 会隐藏更远的独立远景旗布，这是预期的渲染预算限制，并非远距功能被服务端关闭。

## r26 提高远景绘制默认半径至 72 格（2026-12-26）

- **用户要求与范围**：用户认可 r25 的限制后表示“默认设置太小了”，要求将 `maxRenderDistance` 默认调到 **72 格**，明确是小改动、不用冒烟。本次只修改生成默认值、该配置的中文注释、默认边界测试、版本与文档；不改 0～1024 的允许范围、0 关闭、客户端本地读取、相机到旗面挂点含边界的直线距离算法、远端投影/雾或近距原版实体路径。不新增服务端限制、不强制加载区块，不改变 r23 单旗所有权、r24 红石或网络协议 `11`。
- **配置与已有存档**：`FlagConfig.MAX_RENDER_DISTANCE` 的 `defineInRange("maxRenderDistance", 72, 0, 1024)` 调整后，新生成配置与使用 Forge 默认值的条目为 72；已有 `config/yutong_flag/config.toml` 中明确保存的值（例如 r25 的 32）保留，不自动改写或删除。要获得 72 格可手动把本地客户端该行值改为 `72`，重启后检查游戏内配置。该值仍是各客户端自己的预算，服务端同名文件不会替远程玩家决定画面半径。旧 r25 记录中的 32 是当时历史默认，不适用于 r26 的新生成值。
- **默认测试与实现核对**：`FlagRenderDistanceTest` 的默认边界断言改为 72：三轴 ±72 与组合点接受，`Math.nextUp(72.0)`、超过 72.01 等拒绝；通用距离用例仍覆盖任意上限如 32 与最大 1024，非正数/NaN/溢出拒绝规则不变。生产距离类与 `FlagWorldRenderer` 未改，仍为单一球内筛选后交给共用旗布渲染器，超距跳过建网格、纹理查询与远投影估算。
- **涉及文件**：`src/main/java/com/yutong/flag/config/FlagConfig.java`（生成默认与中文注释）、`src/test/java/com/yutong/flag/logic/FlagRenderDistanceTest.java`（默认边界）、`gradle.properties`（`mod_version=0.1.0-r26`）、README、DISTRIBUTION、DEVELOPMENT 中英/发布说明。网络协议仍 **11**，与 r23/r24/r25 线格式相同；没有 Java 渲染逻辑、网络、NBT、GUI、权限或服务端改动。
- **实际测试与构建**：显式 `JAVA_HOME` 指向 JDK 17，进程级 `JAVA_TOOL_OPTIONS='-Duser.language=en -Duser.country=US -Dnet.minecraftforge.gradle.check.certs=false'`，直接运行项目 wrapper `build --offline --no-daemon --no-watch-fs --console=plain --max-workers=1`，退出码 0，**BUILD SUCCESSFUL in 11s**；**92 tests found / 92 tests successful / 0 failed，21 个容器成功、0 失败**（Gradle 专用 `test` 任务仍按项目惯例 SKIPPED，自动测试由 `logicTest` 执行报告）。未 clean，保留 r01 起历史 jar。
- **成品核对**：`build/libs/yutong-flag-0.1.0-r26.jar`，**252,636 字节 / 150 条目**，SHA-256 `1A5E16936A18688596B2EAAD580EDDB8570D79952A58223EC88F4BFEB632FB49`。解包确认 MANIFEST `Implementation-Version: 0.1.0-r26`；`mods.toml` 为 `modId="yutong_flag"`、`version="0.1.0-r26"`、`displayName="Yutong's Flag"`、`authors="YuTong_wind"`、个人许可 1.0、既有 GitHub 项目与问题链接、Forge `[47,)`、Minecraft `[1.20.1,1.21)`。
- **验证边界**：遵循用户要求**不运行冒烟**，不声称已启动 r26 服务端、已实机检查远距旗布或生成一份新的默认配置。默认常量由生产源码、自动断言和成品版本核对；已有用户配置的实际值仍以对方磁盘为准。此次没有新的性能测量、MTR/光影客户端测试或服务端 MSPT 采样。

## r27 服务端权威远景距离与自适应飘扬网格（2026-12-26）

- **反馈与日志核对**：用户报告服务端设置 128 格而客户端仍按 32 格，且飘扬动画卡顿，并提供本次客户端 debug 日志和 latest 日志。日志显示实际加载的是 **r25**，不是 r26；r25 的半径只读本地配置，因此服务端改值不会自动影响客户端。日志的模组加载列表包含 Oculus、Embeddium、Distant Horizons 等；本代理只据日志核对运行环境，不把卡顿武断归因于其中任一渲染模组，也不声称完成了真实客户端性能测试。
- **服务端权威设置**：新增纯 Java `logic/FlagRenderPolicy`：`acceptServerLimit(int)` 仅接受 0～1024 的有效值，拒绝越界时保留旧值；`effectiveDistance(int localFallback)` 优先使用有效服务端值，未收到时回退到本地配置。r27 在 `CommonEvents.onPlayerLoggedIn` 已同步旗面视图后向该玩家发送服务端当前 `FlagConfig.maxRenderDistance()`；`ConfigEvents` 监听 Forge `ModConfigEvent.Reloading`，仅在主配置重载且服务端在运行时向全部在线玩家广播新值。客户端 `FlagWorldRenderer` 每帧用生效值筛选，退出清理服务端覆盖，下一次登录及重连重新同步。专用服务端现在的数值会覆盖远程客户端本地值，例如服务端 128、本地 32 实际使用 128；服务端 0 可关闭所有在线客户端的独立远景通道。单人/离线仍以本地配置为准；已有 `config.toml` 不被改写，修改服务端文件后需重载或重启才发送新值。
- **独立设置包**：新增 `network/RenderSettingsPacket(int maxRenderDistance)`，编码仅一个 VarInt。`ModNetwork.PROTOCOL` 由 `11` 升为 `12`，该包注册为第 15 个 S2C 包，由 `ClientPacketHandler` 转交 `FlagWorldRenderer.handleRenderSettings`。它不是客户端上报值，不授予客户端改服务端的权限，也不改变旗面显示快照或授权控制包；两端必须同用 r27。`FlagConfig.MAX_RENDER_DISTANCE` 仍为 20 项配置之一，默认 72、范围 0～1024，中文注释改为说明联机以服务端为准、本地仅离线回退。
- **减少飘扬网格开销**：新增纯 Java `logic/FlagRenderLod`，按到主相机的距离平方分档：20 格内 `step=1`，达到 20 格用 2，达到 48 格用 4，达到 96 格用 8；NaN/负值/未知步长安全回退 1。全网格 33×25=825 个采样点、768 个四边形、3072 顶点；step2 为 17×13=221 点/192 四边形/768 顶点，step4 为 9×7=63 点/48 四边形/192 顶点，step8 为 5×4=20 点/12 四边形/48 顶点。分别保留约 1、1/4、1/16、1/64 顶点，四档是离散简化而非远近不同布料模型。`FlagSoftWave` 新增 `gridStep`、顶点/行列计数及带级距的 `fillGrid` 重载，每隔 step 选同一排布公式的原顶点，旧重载继续等同 step1，波形公式、固定杆侧、相位和幅度均不变。`FlagShapeRenderer` 新重载用紧凑采样数组写对应 UV；同一贴图、姿态、镜像、裁切材质与亮暗计算保留。
- **近远统一与所有权**：`FlagEntityRenderer` 用相机到规范近距实体挂点的距离平方选同一分级，保留普通阴影。`FlagEntityRenderer` 的唯一性扫描改为单遍选择最小存活实体 ID，避免每帧构造候选列表；`FlagWorldRenderer` 以 Primitive 坐标绑定检查替代为每面旗创建 `BlockPos`，`FlagEntity` 增加对应 `isBoundTo(int,int,int)`。远距通道仍只绘有效半径内未被规范近距实体跟踪的加载旗布，保留 r23 防双画、r24 红石及既有投影扩展/雾参数恢复。未改服务端逐 tick 移动、网络动画频率、实体追踪范围、区块加载、纹理格式、NBT、命令、GUI、权限或依赖。
- **新增回归**：`src/test/java/com/yutong/flag/logic/FlagRenderBudgetTest.java` 共 6 项，覆盖服务器 128 覆盖本地 32/72、服务器 0 关闭、清除覆盖回退本地、越界服务端值忽略且保留旧有效值、LOD 阈值和非法输入、各档采样/四边计数、粗档采样位置/法线/亮度与全细节一致（误差不超过 1e-6），以及紧凑数组不足安全抛错。全项目由 92 增至 **98 项通过**，都是纯逻辑/编码/数学测试，不等于真实 OpenGL 或网络端到端测试。
- **实际测试与构建**：显式 `JAVA_HOME` 指向 JDK 17，进程级 `JAVA_TOOL_OPTIONS='-Duser.language=en -Duser.country=US -Dnet.minecraftforge.gradle.check.certs=false'`，项目 wrapper 离线单 worker。`logicTest` 退出码 0，**BUILD SUCCESSFUL in 7s**，98 found / 98 successful / 0 failed；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s**，10 个任务中 5 执行、5 最新，98/98 通过，22 个测试容器成功、0 失败。成品 `build/libs/yutong-flag-0.1.0-r27.jar`，**257,983 字节 / 154 条目**，SHA-256 `F6211BEA0E829D84C6054FA7E08A4826B7BF9DB880F9926A6A699C077334F76F`。实际解包核对 MANIFEST `Implementation-Version=0.1.0-r27`，`mods.toml` 的 `modId="yutong_flag"`、`version="0.1.0-r27"`、显示名、作者、个人许可、GitHub 项目/反馈地址及 Forge/Minecraft 依赖；新 `FlagRenderPolicy`、`FlagRenderLod`、`RenderSettingsPacket`、`ConfigEvents` 与两渲染器类均在成品。保留旧 jar，未执行 clean。
- **专用服务端冒烟**：同一显式 JDK 17、离线单 worker 执行 `runServer -PsmokeTicks=100`，退出码 0，**BUILD SUCCESSFUL in 26s**，`Done (2.547s)!`，100 tick 后开发停服逻辑保存 overworld/the_nether/the_end。`run/logs/latest.log` 8,606 字节，关键行无 ERROR/Exception，模组正常加载；冒烟进程已退出，无 Java 残留。这个烟测只证明服务端能启动、初始化与保存，不含真实玩家连接，不证明登录/重载包到达客户端或动画帧率变化。
- **验收边界**：没有在用户实际服务器上采集 MSPT/Spark/JFR，也没有真实客户端画面/FPS/GPU 基准；服务端权威距离的端到端实机画面及重载广播仍需客户端验证。更远的布面按设计会降低波浪平滑度，这是性能取舍；若仍有卡顿，需要分别测服务端 MSPT、客户端 FPS 与 GPU、所用光影、旗帜数量及 r27 服务端日志是否成功重载。建议双端替换为 r27，检查服务端自己的配置值，而不是继续只改远程客户端文件。

## r28 联机飘扬卡顿审查与取证探针（2026-12-26）

- **需求与证据范围**：用户先反馈服务端距离设置无效、动画卡，r27 修复了服务端权威半径并做 LOD；随后确认用户仍觉得多人飘动逐帧卡，而单人多旗在其环境中正常，要求先审多人路径而非继续盲改。已查看用户先前提供的两份客户端日志，其中版本为 r25、出现 Oculus、Embeddium、Distant Horizons 等模组及与本模组无关的字体/渲染栈；这些旧日志没有 r28 探针数据，不能当作 r27/r28 的归因或帧率实测。
- **静态审阅结论**：r27 的旗面运动由既有位置/姿态/时间驱动，飘扬网格在客户端绘制时生成；服务端 `FlagEntity` tick 只在移动完成等边界刷新世界状态，`FlagWorldViews` 和 `FlagDirectorySavedData.updateView` 只在变化时广播/置脏，登录执行 `syncAll`，常规迎风摆动不逐帧发包。`FlagWorldRenderer` 只对已加载、当前维度、生效半径内且未被规范近距实体跟踪的旗补画；网格已按距离 1/1/4/1/16/1/64 降密；`ClientImageCache` 解码上传后登记，按内容 ID 取纹理，请求有 5 秒重试与退出清理。没有发现多人专属的服务端逐帧动画包或每帧图片上传路径；这仍不足以断言帧卡一定来自/不来自本模组或其与光影交互，必须收集分项耗时。
- **客户端探针**：新增 `client/ClientPerformanceProbe`。`FlagWorldRenderer` 在 `AFTER_ENTITIES` 帧入口启用计时，收尾提交后记录总帧间隔与远景工作耗时；远景按半径、规范追踪、贴图缺失、LOD 档位分别计数。`FlagEntityRenderer` 在共用 `FlagShapeRenderer.render` 的提交处记录近景调用、成功提交、三角形数、平均/最大网格耗时；`ClientPacketHandler` 统计视图 upsert/remove、渲染设置、图片包并在解码处理前后计时；`ClientImageCache` 在注册新动态纹理后计数。`ClientSessionEvents` 登录/退出清空当前窗和计数，避免跨服残留。开启时打印生效半径、已加载视图数、渲染器字符串与指定图形/优化模组 id=version，约每 5 秒 INFO 两行；关闭时不读时钟、不累计也不打印。探针不改变纹理请求、绘制决策或动画时钟。
- **服务端探针**：新增纯 `logic/PerformanceProbeWindow`、`logic/ServerPerformanceProbe`。`CommonEvents` 在 START/END 包围采样 tick 间隔和 START→END 区间耗时，启停清理；`ModNetwork.sendFlagView` 计成功发送的 upsert/removal，图片请求完整读取并计划/发送后累计请求数、块数和字节数。约每 5 秒 INFO 汇总在线人数、目录条目、配置半径、tick rate、间隔均值/最大值、慢 tick 分布、工作区间、视图/图片计数；不输出玩家名、UUID、坐标、图片或文件路径。`PerformanceProbeWindow` 默认帧阈值为 33/50/100 ms，新增构造参数允许服务端使用 60/100/250 ms；初版烟测沿用默认阈值会把 101 个正常约 50 ms tick 中的 99 个算慢，属于诊断误报，已按独立阈值修正并复验。START/END 区间计时是整段派发区间而非本模组独占，首窗可含启动开销，不等价 MSPT。
- **配置与协议**：`FlagConfig` 新增 `COMMON` `enablePerformanceProbe`，默认 false、中文注释，不计 Forge `#Range` 数值限制；总配置 20→21。两端各读本地值，服务端覆盖项只涉及原有 `maxRenderDistance`，不会把客户端探针开关远程开启。r28 未新增或修改包字段，`ModNetwork.PROTOCOL` 保持 `12`，NBT、命令、GUI、权限、红石、渲染/同步决策及既有 jar 均不变；r27/r28 线协议兼容，但仅 r28 两端提供探针，推荐双端同时 r28。已有配置继续可用，缺失键由 Forge 默认生成；临时 run 配置已恢复 `false`，不提交。
- **新增回归与最终构建**：`src/test/java/com/yutong/flag/logic/PerformanceProbeWindowTest.java` 5 项覆盖间隔样本/均值/最大值/三种阈值、独立工作耗时与负值拒绝、滚动/丢弃旧窗不泄漏、时钟回退重置及非法 interval、正常 50/51/59 ms tick 不算慢而 60/100/250 ms 边界启用；全项目由 98 增至 **103 tests found / 103 successful / 0 failed**，23 个容器成功。终审校对日志筛选标识及配置注释后，使用显式 JDK17、进程环境 `JAVA_TOOL_OPTIONS='-Duser.language=en -Duser.country=US -Dnet.minecraftforge.gradle.check.certs=false'`、离线单 worker `gradlew build` 又完整重建，退出码0，**BUILD SUCCESSFUL in 11s**。最终成品 `build/libs/yutong-flag-0.1.0-r28.jar`，**269,454 字节 / 157 条目**，SHA-256 `17237DD013DBBB4E1F0539B9ECF665B3E2C81A42A405F49FF74A5D30E6543F18`。已解包核对 MANIFEST `Implementation-Version=0.1.0-r28`，`mods.toml` modId/版本/依赖/GitHub 链接；包内含 ClientPerformanceProbe、ServerPerformanceProbe、PerformanceProbeWindow、更新后的 FlagWorldRenderer/FlagEntityRenderer/FlagConfig/ModNetwork/ClientImageCache 等，历史 jar 保留未 clean。前述实际探针冒烟与首次完整构建是同一功能源码；之后只更正 `FlagConfig` 注释中的记录器写法及文档，再作最终完整重建，没有变更探针行为。
- **实际服务端探针冒烟**：最终源码离线单 worker `runServer -PsmokeTicks=140`，临时将 run 的本地探针设 true（结束后 false），退出码0，**BUILD SUCCESSFUL in 30s**，`Done (2.949s)!`，140 tick 后保存 overworld/the_nether/the_end。实际输出 `[yutong-flag-probe/] server window=5.04s dedicated=true players=0 directoryEntries=0 maxRenderDistance=32 tickIntervals=101 tickRate=20.0 tickGapAvg=49.83ms tickGapMax=85.84ms slowGap>=60/100/250ms=4/0/0 tickWorkCalls=102 tickWorkAvg=14.293ms tickWorkMax=85.747ms viewTx upserts=0 removals=0 imageRequests=0 imageChunks=0 imageBytes=0`。`run/logs/latest.log` 8,689 字节，`Exception|ERROR`匹配0，Java 确认退出。该空服烟测证明真实服务端开关、计时、窗口日志与停服清理可运行；没有玩家连接，所以广播/图片计数为零、不能作为负载或客户端渲染验收。
- **验收边界与下一步**：未进入真实 OpenGL 客户端、光影环境或用户服务器；客户端探针只编译打包，没有真实采样日志或 FPS 对照，不能保证已修复卡顿或将根因归于 Oculus、Embeddium、Distant Horizons、光影或服务端。请两端更新 r28，在各自本地配置临时设 `enablePerformanceProbe = true`，重启后复现升旗/多旗飘扬约15～30秒，发回双方 `logs/latest.log` 中记录器为 `yutong-flag-probe`（行内为 `[yutong-flag-probe/]`）的行（保留多窗）和图形模组配置；必要时再在相同场景关闭探针对比，并用服务端 spark/MSPT 或客户端 JFR/F3 进一步定位。大帧时却小 `farPass/near`、低 `imageWork` 更像其他帧阶段/GPU，若相应尖峰才继续查网格、纹理上传、网络/同步。GPU 提交异步，本探针是 CPU 计时，无逐帧栈或 GPU timer query。
- **r29 实测证据与边界**：上述 r28 客户端探针未在真实图形客户端验证的缺口已被真实联机测试暴露：用户进入测试服务端，服务端正常、客户端首次约 5 秒第一行环境摘要成功，第二行摘要抛 `IllegalFormatConversionException: f != java.lang.Long`，Render thread 崩溃。r29 由完整真实格式回归覆盖此路径，并已安装到测试客户端；尚未收到 r29 客户端的实际第二行摘要/多窗性能数据，不能宣称已复现并修复飘扬卡顿。正式发布只保留成品 jar，不提交客户端配置、存档、日志或备份。
## r29 探针日志格式崩溃修复与真实联机记录（2026-12-27）

- **需求与真实复现**：用户要求直接启动服务端由其加入测试；测试客户端加载成品 r28，在本地配置开启 `enablePerformanceProbe`，服务端也开启并生效 `maxRenderDistance=128`。用户两次加入后断开，客户端在 2026-12-27 10:51:34 生成 `crash-2026-12-27_10.51.34-client.txt`。第一行客户端探针约 5 秒摘要成功输出，`connection=remote`、检测到 Embeddium/Oculus/Rubidium，`effectiveFarLimit=128 loadedViews=0`，显卡 NVIDIA RTX 4060 Laptop、GL 4.6；第二行立即失败。服务端同时仍正常监听、保存与采样，没有本模组服务端异常；该次目录条目为 0，尚未取得任何有旗场景的性能数据。
- **根因与修复**：`ClientPerformanceProbe.logWindow` 的第二条 `String.format` 格式串写了 `lod1/2/4/8=%d/%d/%d`，只有三个整数占位符，实际却依次传入四个 `long` 档位计数以及后续 near/net 参数。三个 `%d` 消耗 `farLod1/2/4` 后，`farLod8` 被 `near calls=%d` 消耗，随后各值错一位，最终 `nearTriangles` 的 `Long` 到达 `avgMesh=%.3fms`，抛 `IllegalFormatConversionException: f != java.lang.Long`，沿 `endFrame → FlagWorldRenderer.onRenderLevel → EventBus` 终止 Render thread。r29 在完整模板中补足四个 `%d`，将客户端环境行、客户端窗口行、服务端窗口行统一移至纯 `logic/ProbeLogFormat`；两个探针原计时和计数逻辑不变，日志内容与标签保留。该错误只在探针启用并到输出窗口时触发，默认关闭时不走日志路径。
- **回归测试**：新增 `src/test/java/com/yutong/flag/logic/ProbeLogFormatTest.java` 三项：①用同时含 `Long`、`Double` 的实际类型参数渲染完整客户端窗口，逐字校验四个 LOD 桶 `11/22/33/44` 后 near/net 每一字段并对齐；旧模板会在此抛同类异常；②校验客户端环境第一行；③校验服务端 tick/tickWork/viewTx 整行。此前只测聚合窗数值，未调用真实完整格式串，是 r28 的验证缺口。最终离线 `build` 实际退出码 0，**BUILD SUCCESSFUL in 11s**，**106 found / 106 successful / 0 failed / 0 skipped**。首次中间编译因清理 import 时仍被 `readGraphicsMods` 使用的 `Locale` 漏留失败，补回后全部通过，不是最终缺陷。
- **成品与安装验证**：`gradle.properties` 升至 `0.1.0-r29`；成品 `build/libs/yutong-flag-0.1.0-r29.jar`，**270,330 字节 / 158 条目**，SHA-256 `2513E793D3A5D2817138A513F44A189FD9772602CE3DFCE0C7FF95D032B64CB7`；解包核对 MANIFEST `Implementation-Version: 0.1.0-r29`、新增 `ProbeLogFormat.class` 与两端探针类，协议仍 `12`，未新增包、配置、NBT、渲染或玩法改动。仅将测试客户端旧 r28 移入该实例 `mod-backups`（保留崩溃版本），复制并核对 r29 hash；客户端 `enablePerformanceProbe=true`、`maxRenderDistance=128`。服务端是仍在运行的 r28 开发实例，r29 客户端协议兼容；未停服、未改世界，不提交任何客户端/服务端测试日志、存档或配置。r29 未重跑专用服务端冒烟，因为完整构建已验证编译/测试/打包，实机服务端仍正常运行；真实 r29 图形客户端多窗日志尚待用户重启复测。
- **结论边界**：r29 解决的是自己引入的客户端诊断崩溃，不等于解决多人飘扬卡顿。仍需在 r29 下实际复现有旗联机场景并对照客户端 FPS/慢帧、`farPass/near/imageWork/lod` 与服务端 `tickGap/tickWork/viewTx`，再据证据决定动画与渲染优化；不能把尚未采集的用户环境性能归因于地平线、光影或服务端。
