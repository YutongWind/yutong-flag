# Yutong's Flag · 开发与验证记录

当前分支版本：**1.0.1-alpha-r38**（从 r21 分出的原版渲染分支）。运行说明与用户操作见 [README.md](README.md)，发布介绍见 [DISTRIBUTION.md](DISTRIBUTION.md)，使用权利与限制以 [LICENSE](LICENSE) 为准，最初需求见 [开发要求文档.md](开发要求文档.md)。r30–r32 恢复核心独立系统、原版实体追踪、同步绑定与逐帧匀速显示；r33 增加默认隐藏、手动或成功应用非空图片自动显示，并修复命令权限、目录、上传与暂停问题；r34 新增仅 OP 可用的调试扳手、模板和纯指令 /flagbatch 批处理；r35 移除四方向复制和线长，只保留取源与单次粘贴，并允许批量换图按 gallery/ 中 PNG 文件名导入或使用图库 ID；r36 将核心控制台与调试扳手的图库选择改为两行五列有界缩略图弹窗；r37 让待确认预览中的确认命令可点击填入聊天栏但仍须 Enter。**r38 将可点击确认命令单独设为天蓝色（AQUA）、保留下划线；调试扳手取源并粘贴时复制源旗当前相对自身底部的举升高度，新旗停在该相对高度且不继承运动；新增服务端配置 `defaultFlagVisible=false`，决定新建及未保存显隐状态的旧记录，已保存状态优先。** r38 沿用网络协议 **17**、15 种包；配置由 19 增至 **20 项**，核心/实体 NBT 与图库格式不变，不新增持久化字段、区块强制加载、远距或探针。113 项纯逻辑/契约测试与完整构建通过；未运行服务端冒烟，也没有真实客户端颜色、点击或旗面复制实机验收。以下 r04–r37 为保留的历史记录，当前行为以本节、代码地图 r38 条和文末 r38 记录为准。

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

- `registry/ModBlocks`：四段注册、统一金属属性与体素形状。各部件依据模型包围盒的轴对齐近似决定选中与碰撞，斜肋条/斜摇把不是渲染网格的精确逐三角碰撞；选择哪个方块仍由 Minecraft 的体素命中决定。r23/r30 已移除 `FlagStructure`，普通方块不再驱动核心生命周期。
- `resources/assets/yutong_flag/models/block/*.json`：直接处理过的四份 Blockbench 导出。保留 faces 的 UV/旋转/原点，父模型为 `minecraft:block/block`，粒子贴图引用各部件图集。`textures/block/` 图集和 `textures/entity/flag_entity.png` 为静态资源。
- `entity/FlagEntity`：r31 的绑定坐标由 `DATA_BOUND_POS`（`EntityDataAccessor<Optional<BlockPos>>`，原版 `OPTIONAL_BLOCK_POS` 序列化器）在 `defineSynchedData` 定义，`bindTo` 写入不可变坐标，`isBoundTo`/`getBoundPos` 从 `SynchedEntityData` 读取；已删除 `boundX/Y/Z` 与 `hasBinding` 字段。NBT 仍用旧三键读取/保存绑定以兼容已有旗，但与网络显示同步以访问器为准。r30 删除 `shouldRenderAtSqrDistance` 恒真覆盖，继承原版距离/视距倍率判断；仅保留随当前 scale/offset 扩张的保守 `getBoundingBoxForCulling`，用于正确视锥裁剪大旗面，不扩大实体追踪范围。r32 的 `getRenderY(partialTicks)` 在客户端读取已同步的动画版本、moving、起点、终点、总 tick，加实体链上的私有 `FlagMotionRenderSampler`，以 `getPosition(partialTicks).y` 作新版本首次锚点和无效计划回退，传 `System.nanoTime()`；服务端读取或非客户端返回原版高度。同步数据与 `setPos` 的权威位置不被显示采样修改。
- `client/FlagEntityRenderer`：只走原版实体渲染调用。渲染前读取实体同步的绑定，要求其有效、存活、所在 `ClientLevel` 的已加载 `FlagEntity` 中具有同一核心绑定且实体 ID 最小；其余重复实体连 `super.render` 阴影也不画。保留 r16 的 `entityCutoutNoCull`、`shadowRadius=0.6F`、世界轴偏移与挂点旋转、全网格 `FlagSoftWave.fillGrid` 柔波（`tickCount + partialTicks` 驱动）、镜像只换 UV 及 alpha 裁切；没有共享远距渲染器、LOD 或额外通道。r32 在 `getRenderOffset` 返回 `(0, getRenderY(partialTicks) - 原版getPosition(partialTicks).y, 0)`，让实体调度器只把旗布偏移到连续计划位置，render 内不再二次叠加高度。调度器绘制阴影前会撤销该偏移，所以原版阴影仍跟原版坐标而非连续计划；未接管原版阴影、未削弱 canonical 检查。
- `registry/ModCreativeTabs`、`ClientSessionEvents`、`logic/FlagGuiDraft`、`logic/FlagNameTable`：r10 新增独立创造页签（`DeferredRegister` 注册）、退出会话草稿清理、无 Minecraft 依赖的 GUI 暂存状态/按 ID 轮换算法、独立可单测的名称占用表。`client/FlagControlScreen` 从草稿恢复原始输入及当前飘动档位，不把每次服务端回显写回输入；图库按钮显示选中 ID 在权威列表里的当前位置。r11 的 `client/FlagAmplitudeSlider` 继承 `AbstractWidget`，自绘四个档位的轨道/刻度/滑块并处理指针点击、拖动、释放，通过 `IntConsumer` 调用草稿；`logic/FlagWaveDetents` 固定四档、指针吸附、旧值显示映射与文案键。文档更正：r11 初版记录中的 `AbstractSliderButton`、滚轮/键盘行为并非实际实现，用户实机反馈的是鼠标拖动可用。滑块只改草稿，应用经样式包与服务端校验，不新增网络包。r12 `ModItems` 加入 `flag_control_panel`（`FlagControlPanelItem`，单件堆叠），页签陈列四段部件加控制盘；草稿增加两沿红石规则和面板名称输入，按目标保留；`FlagControlScreen` 同一屏幕切换主界面/红石页，核心与远程共用所有操作入口。
- `client/ClientImageCache`：本地候选用 `DynamicTexture` 预览；服务器规范图片按 ID 下载、注册/替换动态纹理、引用计数与释放；未加载时用动态占位/小图。网络收包切回渲染线程。r30 带回 r22 的通用健壮性修复：请求未完成时保留待处理状态供定时重试，正常图片加载路径同样受益；登录/登出清空上一会话待处理请求，不涉及远距视图缓存。
- `network/ModNetwork`、`ImageTransferManager`：定义独立协议版本；服务端处理 OpenGui、FlagAction、Style、Gallery、ImageRequest、UploadChunk；同步 `FlagSnapshot`/`Result`。图片上传只在完整接收并验证后写入，按每玩家速率/字节和全局内存预算限额。r30 沿用 r21 注册的 13 种包，不含 r22 的旗面世界视图同步、r27 的设置同步或 r28–r29 的探针输出；当时协议号为 `13`。r31 包集合仍为 13 种，因原版实体 metadata 的绑定布局改变，协议号升为 `14`，不与 r30 或更早版本握手。
- `block/SpecialFlagBlockEntity`、`logic/FlagDirectorySavedData`、`FlagRecord`、`FlagService`：r30 每个核心 BE 的 `FlagSystem` 保存自己的 `FlagRecord`（UUID、名称、维度/位置、朝向、运动、图片、姿态、对称、幅度），`RedstoneRule` 保存该核心的两沿规则；目录只保存 UUID/名称/维度/核心坐标路由，不存图片、外观或渲染状态。`FlagNameTable` 管理名称占用与单调自动编号；客户端不直接改 BE 字段。r30 的 `ensureCore` 幂等建立或恢复记录、索引与唯一绑定 `FlagEntity`；`findBoundFlag` 保留规范实体并统一清理重复项；`onCoreRemoved` 仅由核心拆除触发释放，装饰方块无系统回调。`isActivated` 由有效记录决定，旧 `activated` NBT 只作兼容读取；红石采样仅核心六邻及正下方底座的额外输入，统一由核心规则零交叉触发。
- r13 历史（已被 r23/r30 取代）：`FlagControlPanelItem` 曾覆盖 `useOn` 对塔体任意部件 Shift+右键绑定；r30 仅直接命中核心可绑定，持盘按使用键打开已绑定界面，装饰件不参与。`FlagRedstoneRule.triggeredEdge` 的零交叉判定保留；旧 `cellPower`/整塔聚合与 `FlagStructure` 已删除。物品使用标准 `generated` 模型与真实贴图。
- `FlagControlScreen` 主界面名称旁新增改名编辑态；`FlagRenamePacket` / `FlagRenameResultPacket` 与 `FlagService.renameByTarget` 仅改目标系统的目录名和核心记录，沿用 `FlagNameTable` 校验和 UUID；成功后向持有同一 UUID 控制盘的在线玩家刷新提示名，失败保留用户输入。该入口不需要 OP，但要求核心有效且目标交互已授权；命令入口保持 OP。
- r14：`logic/FlagConsoleInputs` 保存上次成功提交的移动距离、时长和方向（默认 `5`、`10`、向上），作为核心 NBT 的 `MotionInputs` 持久化。`FlagGuiDraft` 的 `adoptCommitted*` 只采纳权威值实际改动的字段，保留无关草稿；`FlagControlScreen` 以目标 UUID 为权威键、核心/远程 target 为草稿键，收包回调 `receiveStateSync` 更新打开屏幕或后台草稿；`FlagService.notifyViewers` 在成功提交和系统状态变化后推送最新快照。r14 的整塔聚合已被取代，r30 的底座输入仅指核心正下方 `flag_base`，纯算术见 r30 条。
- r15：新增纯 Java `logic/LocalImageGallery`，以规范化绝对路径 `LinkedHashSet` 保存**客户端当前会话**的本地图库并管理高亮、轮换、停用和移出；它不进入 `FlagGuiDraft`、`GALLERY_IDS` 或服务端存档。`FlagControlScreen` 用原生 `FileDialog.setMultipleMode(true)` / `getFiles()` 多选读取，经 PNG 校验后逐个加入，当前选中图按需重新从路径读取到内存并用现有动态纹理槽预览；本地列表不写磁盘副本，不隐式上传。`ImageUploadPacket` 每块新增 `FlagTransform transform`；`ImageTransferManager.Upload` 固定首次记录的变换并逐块核对其一致，`FlagService.assignUploadedImage(player,target,imageId,transform)` 一次校验并提交图片与完整姿态/幅度/镜像，成功仍走 r14 的查看者广播。
- r16：新增 `client/NativeImageChooser`：Windows 启动隐藏的 STA PowerShell 子进程调用 `System.Windows.Forms.OpenFileDialog` 的 `Multiselect`，仅将选中路径以 UTF-8→Base64 行返回，由纯 Java `logic/FlagDialogSelection.decode` 还原；WinForms 不可用则回退 Swing，其他桌面 macOS 用 AWT `FileDialog.setMultipleMode(true)`、其余用 `JFileChooser` 文件多选。`FlagControlScreen` 继续做逐文件大小/PNG/像素检查，不因换对话框而放宽服务器权威校验；本地图库未动，仍只在内存保留路径与按需预览。r16 修正 r15 文档中把 AWT 当可靠 Windows Explorer 对话框的表述：r15 的 Java `FileDialog` 在用户 Windows 上出现文件夹选择语义，不能稳定完成其设计目标。新增纯 Java `logic/FlagScreenFit`，渲染前将完整 600×384 设计画布等比缩放并居中，鼠标/拖动/滚动/悬停均按同一映射逆变换到设计坐标；未改控件和拖动档位逻辑。
- r17：`config/FlagConfig` 的 19 条 `B.comment(...)` 都改为中文实际说明；`requiredPermissionLevel` 按 r12 之后的权限边界描述为上传新图片及 `/flag` 指令所需等级，不再沿用“每次修改都需要 OP”的旧说法。只改说明和 `mod_version`，不改键名、默认值、范围、访问器、客户端或网络；Forge 自动添加的 `#Range:` 标签仍为英文。已有配置可能保留旧注释，需备份自定义值后让 Forge 重新生成才会出现新说明。
- r21：`src/main/resources/META-INF/mods.toml` 顶层新增 `issueTrackerURL="https://github.com/YutongWind/yutong-flag/issues"`，`[[mods]]` 新增 `displayURL="https://github.com/YutongWind/yutong-flag"`。前者供 Forge 的问题反馈入口使用，后者供模组列表的项目页面使用；两项都只是目标仓库的链接，不新增自动更新检查、发布文件下载、遥测或后台上传。`gradle.properties` 的 `mod_version` 升为 `0.1.0-r21`，由现有 `processResources` 展开进成品元数据。工作区已有 r18～r20 的本地版本标签，本次不复用版本号或标签。README 与发布介绍同步补齐 GitHub 地址及 r21 版本，未改任何 Java、资源行为、语言文本或依赖。
- r30：新分支 `release/1.0.0-beta-r30` 以 r21 标签为起点，不带入 r22 的 `FlagWorldRenderer`/`FlagShapeRenderer`/`FlagViewState`/`FlagViewStore`/`FlagWorldViews`/`FlagViewSyncPacket`/目录 `renderView`/登录视图全量同步，也不带入 r25–r29 的任何距离、LOD 或探针类。`FlagEntityRenderer` 保留 r21 形状实现并加唯一 canonical 所有者守卫（新增纯 `FlagEntityIdentity`），`FlagEntity.getRenderY` 用原版位置采样并删除距离恒真覆写；`ClientImageCache` 与 `ClientSessionEvents` 只取 r22 的通用重试/会话清理。核心、控制盘、语言与红石采用 r23/r24 语义；原始 `FlagRedstoneSampling` 在 r23 删除后由 r24 以纯 `basePower`/`linkedPower` 算术重建。`ModNetwork.PROTOCOL="13"`。
- r31：在 `release/1.0.0-beta-r30` 分支修复 r30 的不可见旗面。`FlagEntity` 的绑定改为 `DATA_BOUND_POS` 原版实体同步数据并移除服务端独有绑定字段；`FlagEntityRenderer` 继续用同一绑定执行 canonical 守卫，随后原版实体渲染恢复旗布与阴影。新增纯 JVM `FlagEntitySyncContractTest` 解析编译后的类字段与常量池，防止唯一渲染条件再次依赖客户端不可见的服务端字段。没有新增包、配置项、渲染通道或 NBT 类型；协议升为 `14`。r30 及之前记录保留作为历史基线。
- r32：在 `release/1.0.0-beta-r30` 分支补回移动旗面的连续渲染时钟。新纯类 `logic/FlagMotionRenderSampler` 只在新动画 revision 首次观察时锚定原版当前显示高度；运行中 moving 计划按剩余分数 tick 与单调纳秒线性采样，位置包同一 revision 的保持/跳变不再驱动布速，停止/完成/复位/新计划则以新 revision 的目标或权威高度切换。`FlagMotion.sampleY` 增加分数总时长重载，保留原整数方法行为；`FlagEntityRenderer.getRenderOffset` 只偏移布面，原版阴影保持原版坐标。没有新增包、NBT 或配置；协议仍 `14`，与 r31 线格式相同但 r31 客户端无此修复。r30 及之前记录保留作为历史基线。
- r33：`FlagRecord` 增加 `visible` 持久状态，旧 NBT 缺失或非法值默认 `false`；`FlagEntity` 增加 `DATA_VISIBLE` 同步访问器及 NBT 保存，`isInvisible()` 同时检查显隐，使原版实体调度器不单独提交阴影。`FlagEntityRenderer.render/shouldRender` 都要求可见且通过 canonical 守卫，隐藏时布面和 `super.render` 阴影均跳过；`FlagControlScreen.isPauseScreen()` 返回 `false`，单人打开主控制台时仍推进集成服务端。`FlagAction` 尾部扩展 `SHOW/HIDE`；`FlagSnapshot` 尾部增加可见性，`FlagStylePacket` 尾部增加是否应用图片的标志；`FlagService` 提供统一 `apply/show/hide` 路径，手动显隐不要求 OP，图片自动显示仅在显式非空应用成功后发生。姿态命令不复位隐藏状态；上传由授权路径完成后写入图库并自动显示。`/flag` 所有入口（含准星本地目标）统一校验 OP；名称解析走 `FlagDirectorySavedData`。新纯 `logic/FlagVisibility` 汇总隐藏/保持/显示决策，并加入可见性回归、扩展编译产物同步契约断言，总计 87 项。`ModNetwork.PROTOCOL="15"`，仍是既有的 13 种数据包，无新包、配置或依赖。完整构建的成品为 `yutong-flag-1.0.0-release-r33.jar`；r30–r32 保留为历史基线。
- r34：新增开发调试与批处理。`registry/ModItems` 注册独立创造物品 `flag_wrench`，`registry/ModCreativeTabs` 加入该页签；`item/FlagWrenchItem` 右键有效核心捕获模板，潜行右键粘贴一面新旗，其余打开 `client/WrenchScreen`（不暂停单人集成服务端）。`command/FlagBatchCommand` 注册仅 OP 的 `/flagbatch`，与扳手共用 `debug/DebugService` 的会话、校验、预览、确认与撤销。纯 Java 类型：`FlagFacing` 保留四向稳定 id；`FlagTemplate` 只含图片、变换、朝向、显隐、红石规则与已保存运动输入；`FlagBatchKind`/`FlagBatchOperation` 描述单一批量属性转换，`.transform` 改完整变换，`.animation` 只改波幅/镜像/运动输入，清图保持显隐、套模板写模板显隐；`FlagBatchRules` 限制半径 1～256（默认 64）、连线 1～64（默认 5）、撤销项 256；`FlagMotionState` 捕获/恢复服务端运动与输入；`WrenchState` 是发往客户端的会话摘要。网络新增 `WrenchActionPacket`（C2S 有界动作动词与值，不求值任意命令文本）及 `WrenchStatePacket`（S2C 状态）；`FlagActionRequestPacket` 增加调试动作与载荷，`ModNetwork.PROTOCOL="16"`。`FlagEntity.captureMotionState/restoreMotionState` 与 `SpecialFlagBlock` 的激活放置水日志、`FlagService` 调试写入支持复制/撤销；`FlagRecord.setFacingName` 接受有限水平方向。`ClientPacketHandler` 转发状态/打开界面，双语各 177 键。`DebugService` 对每条入口再验配置权限与限流，取得当前维度半径内已加载的最近最多 256 个有效核心作为目标，不加载区块、不跨维度；确认重新校验目标集合/克隆站点/令牌过期与维度，变更即失效；批处理保存逐项撤销，复制失败可安全回滚；模板与实时源独立。新 `FlagBatchRegressionTest` 覆盖模板/单属性/运动与拷贝边界，`FlagDebugContractTest` 检查注册字段类型、物品/界面入口和调试服务签名；完整套件 97 项。未新增配置键、核心/实体 NBT、渲染器、远距/探针或依赖；历史 r30–r33 记录保留。
- r35：简化调试扳手复制并修复批量换图。`debug/DebugService` 移除方向型 `previewClone*`、克隆计划/确认及会话线长，保留右键核心捕获模板、潜行右键 `pasteDirect` 单次独立粘贴与对应撤销；`WrenchActionPacket` 白名单删掉方向复制动作，新增 `public static boolean previewImage(ServerPlayer player, int radius, String requested)`：空或已存在规范哈希直接使用，否则调用 `ServerImageLibrary.importLocal(input, reason)` 校验并规范化源 PNG、写入图库并广播，再用规范哈希走正常批量预览。`previewBatch` 与 `previewImage` 都先经过共享 `gate` 再进入 `stageBatch`，不重复限流。`WrenchScreen` 移除四方向及线长控件，保留批量属性、波幅、图像输入、清图与确认/撤销；`submitImage()` 发送 `image:<输入>`，输入框聚焦按 Enter 与点击按钮一致。`WrenchState`/`WrenchStatePacket` 的同步概要去掉线长与待确认种类，保留半径、源名、模板、待确认计数、跳过数、撤销条数、反馈与 undoCount。纯逻辑 `WrenchState`/`FlagBatchRegressionTest` 更新构造；`FlagDebugContractTest` 锁定 `previewImage`、调用图库导入/广播、无方向复制服务端入口且界面不发送 `clone:*`。`FlagBatchCommand` 删除 `clone`、`cloneat`，`image` 改调 `previewImage`。`ModNetwork.PROTOCOL="17"`，注册包仍 15 种，无新配置/NBT/图库格式。
- r36：图库改为有界缩略图弹窗。新增纯 Java `logic/ImagePickerGrid` 负责两行五列（每页 10 张）、固定 104×93 格含 5/6 像素间隙、页码夹取、格子命中与整数限界等比 fit；新增 `logic/FlagGallerySelection.select` 通过 `FlagGuiDraft.setGalleryIdForPreview` 只设规范 ID 与预览标记，不提交。`LocalImageGallery.select(Path)` 可点选现有规范化路径；旧下一项/轮换方法为兼容既有测试保留但界面不再调用。`client/ImagePickerOverlay` 自绘等比缩到视口的 568×270 模态面板，固定 96×66 棋盘底、逐格边框、选中/悬停框、文件名或截断 ID 标签、上一页/下一页/关闭和页码，点击面板外或 Esc 取消，独占 parent 输入；本地与服务端共用此控件。`client/LocalThumbnailCache` 仅在客户端会话缓存路径缩略图，限 64 MiB/64M 像素及 192×144，失败不反复解码；`FlagControlScreen.previewPickedLocal` 仍走原 PNG 校验 `readLocalPng`→`stageLocalPreview`，服务端选择走 `FlagGallerySelection.select` 并只预览。`ClientImageCache` 新增路径哈希的 `local/` 纹理槽、替换纹理前释放旧同 ID 动态纹理、登出释放本地纹理；服务器缺图用队列以 250ms 间隔发送，每帧至多一条，保留 5 秒重试、规范哈希限制与分块下载。`FlagControlScreen` 两个图库按钮改开弹窗，保留应用图库/上传并应用/清空/移出逻辑；`WrenchScreen` 增加静态最新图库、`rememberGallery` 与弹窗按钮，点选只写回 `imageText/imageBox`，点“批量换图”或输入框聚焦按 Enter 仍调用 `DebugService.previewImage` 生成待确认预览；`DebugService.openWrench` 先 `FlagService.sendGallery` 再发打开状态。`ClientPacketHandler` 把图库先记到 WrenchScreen 再转交 FlagControlScreen；`ClientSessionEvents` 登出清本地缩略图/图库/待发请求。
- r37：批处理确认命令可点击填入。新增纯 Java `logic/FlagBatchPrompt` 提供预览键、确认后缀键、悬停提示键、固定前缀 `/flagbatch confirm `、`confirmCommand(token)` 与 `isPreviewNotice(key)`。`DebugService.feedback` 在预览通知且令牌非空时，把原整句拆为本地化前缀 + 带下划线、悬停提示及 `ClickEvent.Action.SUGGEST_COMMAND` 的确认命令 + 本地化后缀；不使用 `RUN_COMMAND`，不调用确认方法，不创建新令牌。`WrenchScreen.feedback` 用同一纯模型构建可点击面板文字；普通聊天 `tell` 与扳手共享同一反馈。双语从 185 增至各 187 键（净 +2，预览前缀改为不含命令的提示，后缀并入有效期待确认提示，新增点击说明）。协议保持 17、15 种包，行为/权限/确认与过期/撤销逻辑、19 项配置、NBT 和图库格式均不变。新增 `FlagBatchPromptTest` 三项并扩展 `FlagDebugContractTest`，共 108 项通过；未运行服务端冒烟。用户自行更新两张已跟踪材质：`textures/item/flag_wrench.png` 16×16、`textures/item/tab_icon.png` 32×32，源码与成品哈希见文末 r37 记录。
- r38：确认命令配色、复制当前举升高度与默认显隐配置。`DebugService.confirmationCommand` 在原点击与悬停样式上追加 `withColor(ChatFormatting.AQUA)`；只有命令文字变色，前后本地化提示保留普通聊天颜色，点击仍用 `SUGGEST_COMMAND`。`FlagConfig` 新增 `DEFAULT_FLAG_VISIBLE`（`ForgeConfigSpec.BooleanValue`，`defaultFlagVisible=false`）及 `defaultFlagVisible()`；`FlagRecord.load` 只在该 `visible` 布尔键缺失时使用配置，已有保存值优先；`FlagService.ensureCore` 新建记录时按该项设置初始显隐，模板批处理等显式写显隐规则不变。纯 `FlagMotionState` 新增 `relativeHeight(height,defaultY)`、`settledAtOffset(baseY,offset)`，有限值/溢出校验；`DebugService.Session.sourceOffsetY` 只保存取源旗当前相对自身底部高度，取源（含按名）计算、清除归零；直接粘贴把偏移作为新旗初始运动快照 `moving=false` 恢复，新旗停在新底部上方同高度，不复制速度、剩余 tick 或方向。偏移不进入 `FlagTemplate`、包或 NBT，范围批处理保持不动源实时高度。配置 19→20 项，协议 17、15 包、visible NBT 键不变。新增 `FlagMotionStateTest` 并扩展 `FlagDebugContractTest`，共 113 项通过；未冒烟/未实机。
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
- r30：新分支协议为 `13`，沿用 r21 的 13 种数据包与线格式，不注册旗面世界视图、渲染距离设置或探针包，因此不与 r21（`9`）或远距线 r22–r29（`10`–`12`）互通。核心放置/加载由 `ensureCore` 自动恢复系统，只有有效核心记录参与运行；装饰块不触发 system 回调。红石采样、规则和整个旗系统仍由核心 BE 保存并同步；没有新增 NBT 类型、配置字段或客户端远距状态。客户端旧墙钟位置采样与每帧远距补画均不存在；实体追踪、距离判断、位置插值和阴影同用原版时钟/管线。
- r31：协议为 `14`，13 种数据包及其余线格式沿用 r30。新增的同步内容是原版实体 metadata 中的 `DATA_BOUND_POS`（可选 `BlockPos`），每面绑定旗定义该访问器、绑定设置坐标、读取与保存使用它；客户端渲染者与 canonical 身份判断从它取得绑定。NBT 三键、图库、核心规则、19 项配置和包注册未变；没有新增客户端远距状态或探针。两端须同时更新到 r31，已有世界的旗和绑定实体无需重建。
- r32：协议仍为 `14`，13 种数据包、metadata 绑定与动画字段布局、NBT、图库、红石规则、19 项配置全部沿用 r31。新增的仅是客户端消费已同步的移动计划做连续显示；服务端 `FlagMotion.step`/`setPos`、完成时的权威位置、广播与追踪频率不改，也没有新增探针或遥测。r31 与 r32 线格式相同，但旧客户端不会执行新采样，实际部署请双端使用 r32。
- r33：协议升为 `15`，仍注册 13 种数据包、19 项配置和图库格式不变。`FlagSnapshot` 追加 `visible`；`FlagStylePacket` 追加 `appliesImage`；`FlagAction` 追加 `SHOW=…` 与 `HIDE` 枚举值；原版实体 metadata 新增 `DATA_VISIBLE` 布尔访问器。核心 NBT 新增可选 `visible`，缺失/旧 r32 数据默认隐藏，原绑定、图片、姿态、运动、规则保持。服务端仍按原版每 tick 移动和追踪，隐藏不改变权威位置、不停止红石或删除实体。因快照、样式、动作和同步数据布局变化，r33 不与 r32（`14`）及更早版本兼容；这 13 种包不等于 r21 的 13 种同布局，勿与其他分支混用。
- r34：协议升为 `16`，在既有 13 种包上新增 `WrenchActionPacket`（C2S）和 `WrenchStatePacket`（S2C），`FlagActionRequestPacket` 载荷扩展调试动作和参数，共 15 种注册包。`WrenchState` 仅会话内存：半径、源名、模板、连线数、最近反馈、最多一个待确认预览摘要及撤销条数；退出登录或服务器清会话时消失，不写入世界 NBT。确认以服务端保存的待确认计划、当前玩家权限和重算目标为准，不信任客户端发来的目标、数量或模板；动作动词是固定白名单。`FlagTemplate` 拷贝图片/变换/朝向/显隐/红石/保存输入，不复用 UUID、名称、坐标、实体或当前移动；克隆在服务端生成独立核心记录和绑定实体，撤销只移除本次新建且 UUID 仍匹配的旗。其余已有快照、动作、样式、实体 metadata、核心/实体持久化、19 项配置和图库格式沿用 r33。r34 与 r33（`15`）及更早版本不互通，双端必须同版；调试额外数据非持久层变更。
- r35：协议升为 `17`，仍注册 15 种数据包、19 项配置、图库、核心与实体持久化沿用。`WrenchState`/`WrenchStatePacket` 去掉 r34 的 `lineLength` 与 `pendingKind`（均只存在会话/同步包）；`WrenchActionPacket` 的调试白名单移除方向复制，保留粘贴/撤销及批量入口；请求包不再提供方向型复制动作。解码端拒绝已删除动作，旧 r34 客户端和新服务端的调试线格式不互通；请双端同用 r35。批量换图不增包：`image` 字符串先在服务端解析为已有哈希或经既有导入函数规范化入库，再生成普通批量预览；真正的改旗仍走确认并保存撤销。其余 r33 显隐同步、r32 连续显示、核心/实体/图库数据不变，不删除已有旗或存档。
- r36：协议仍为 `17`，仍注册 15 种包，网络布局、核心/实体 NBT、19 项配置与图库格式未改。图库弹窗完全在客户端复用既有 `GallerySyncPacket` 与 `ImageRequestPacket`；缩略图不上传，选图不发送样式/调试动作。核心仍由原“应用图库图片/上传并应用”提交，扳手选图仍由既有 `image:<输入>` 动作生成服务端预览并确认；网络逐包限流未放宽，缺图请求改由客户端跨帧排队。双端同时使用 r36，旧 r34（协议 16）及更早版本不可混用。
- r37：协议仍为 `17`，仍注册 15 种包，网络布局、核心/实体 NBT、19 项配置与图库格式未改。`DebugService.feedback` 与 `WrenchScreen.feedback` 仅把既有预览通知的整段文本改为可点击的聊天组件，确认命令是 `/flagbatch confirm <令牌>`；客户端使用原版 `SUGGEST_COMMAND` 仅填入聊天栏，玩家按 Enter 后走原 `/flagbatch confirm` 命令、Brigadier 权限要求和服务端 `DebugService.confirm`。不存在自动确认、放宽过期、绕过 OP 或新增网络请求；原面板确认按钮与手输命令保留。双端建议同时使用 r37；不与 r34（16）及更早混用。
- r38：协议仍为 `17`，仍注册 15 种包；包字段、布局与图库格式均未改。显隐配置新增于服务端主配置，不是同步包字段；现有 `WrenchStatePacket` 不携带 `sourceOffsetY`，它只在服务端调试会话内存中由取源更新、由直接粘贴读取，退出/清源/停服清除。直接粘贴仍创建独立核心/记录/实体，新 ID 和名由原服务建立，`restoreMotionState` 只设置新实体初始高度/停止状态并通过既有实体同步数据下发；没有新增实体 metadata 访问器。旧客户端可解同一 r37 线格式，但不会显示本次天蓝色/高度行为，发布仍要求双端 r38。20 项配置、核心 `visible` 键与实体 NBT 沿用，无迁移。

## 配置、资源与安全边界

- 主配置 20 项：8 项基础运动/权限/调试 + `defaultFlagVisible`（默认 `false`，未保存显隐状态的新建/旧记录初始值）+ `maxOffset`、`minScale`、`maxScale`、`maxRotationDegrees`、`maxImageUploadBytes`、`maxImageDimension`、`maxImagePixels`、`storedImageMaxDimension`、`maxGalleryImages`、`minWaveAmplitude`（默认 0，范围 0～4）、`maxWaveAmplitude`（默认 2，范围 0～4）（详见 README 表）。Forge 重载可能让边界小于已存记录幅度；显示安全读取不崩溃，重新提交/仅调幅度时按服务端当前范围校验，命令静默返回 0。`defaultFlagVisible` 不覆盖已保存的 `visible` 字段。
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
| r30 `compileJava` / `logicTest` | 分支移植后显式 JDK 17 离线编译退出码 0，BUILD SUCCESSFUL in 9s，仅既有弃用提示；纯逻辑 **79 tests found / 79 successful / 0 failed / 0 skipped，0 容器失败**，BUILD SUCCESSFUL in 7s。包含 r23 核心/身份与 r24 底座红石回归；不启动 Minecraft 客户端。 |
| r30 `build` | 最终离线单 worker 退出码 0，**BUILD SUCCESSFUL in 9s，79/79 tests 成功**；成品 230,107 字节 / 142 条目，SHA-256 见末尾 r30 记录。历史 r01–r29 的本地产物未被清理。 |
| r30 `runServer -PsmokeTicks=100` | 最终离线单 worker 退出码 0，**BUILD SUCCESSFUL in 26s**，Done (2.426s)，100 tick 后自动停服并保存 overworld/the_nether/the_end，latest.log 8952 字节，`Exception|ERROR` 匹配 0。无真实客户端、玩家或自动摆旗/红石测试。 |
| r31 `logicTest` / `build` | 最终离线单 worker `logicTest` 退出码 0，**BUILD SUCCESSFUL in 9s，80 tests found / 80 successful / 0 failed / 0 skipped，20 容器成功**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s，80/80 tests 成功**；成品 230,328 字节 / 142 条目，SHA-256 见末尾 r31 记录。历史 jar 保留。 |
| r31 `runServer -PsmokeTicks=100` | 最终离线单 worker 退出码 0，**BUILD SUCCESSFUL in 26s**，Done (2.485s)，100 tick 后自动停服并保存三个维度，latest.log 8394 字节，`Exception|ERROR` 匹配 0。只验证专用开发服务器加载/保存，没有真实客户端旗面验收。 |
| r32 `logicTest` / `build` | 显式 Oracle JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 7s，86 tests found / 86 successful / 0 failed**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s，10 tasks 中 5 executed、5 up-to-date，86/86 tests 成功**。成品 231,993 字节 / 143 条目，SHA-256 见末尾 r32 记录；历史 jar 保留，未 clean。 |
| r32 `runServer -PsmokeTicks=100` | 最终离线单 worker 退出码 0，**BUILD SUCCESSFUL in 26s**，Done (2.519s)，到 100 tick 自动停服保存三个维度，`run/logs/latest.log` 8,393 字节，`Exception|ERROR` 匹配 0。只验证打包环境加载与保存，未实际移动旗帜、渲染或测量多人帧率。 |
| r33 `logicTest` / `build` | 显式 Oracle JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 9s，87 tests found / 87 successful / 0 failed / 0 skipped**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 11s，10 tasks 中 6 executed、4 up-to-date，87/87 tests 成功**。成品 234,241 字节 / 144 条目，SHA-256 见末尾 r33 记录；历史 jar 保留，未 clean。 |
| r33 `runServer -PsmokeTicks=100` | 最终离线单 worker 退出码 0，**BUILD SUCCESSFUL in 29s**，Done (3.011s)，到 100 tick 自动停服并保存三个维度；`run/logs/latest.log` 8,378 字节，`Exception|ERROR` 匹配 0。只验证打包环境可加载、运行和保存，没有玩家、旗布像素、GUI 点击、上传、客户端协议往返或多人 FPS 验收。 |
| r34 `logicTest` / `build` | 显式 Oracle JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 6s，97 tests found / 97 successful / 0 failed / 0 skipped，0 containers failed**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 11s，10 tasks 中 6 executed、4 up-to-date，97/97 成功**。成品 299,221 字节 / 176 条目，SHA-256 见末尾 r34 记录；历史 jar 保留，未 clean。 |
| r34 `runServer -PsmokeTicks=100` | 离线单 worker 退出码 0，**BUILD SUCCESSFUL in 26s**，Done (2.699s)，到 100 tick 自动停服保存三个维度；`run/logs/latest.log` 8,379 字节，`Exception|ERROR` 匹配 0。只验证专用空服能加载并保存含新物品/命令/网络的成品，没有玩家连接、真实批处理、客户端 GUI、协议往返或帧率验收。 |

| r35 `logicTest` / `build` | 显式 Oracle JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 11s，98 tests found / 98 successful / 0 failed / 0 skipped，0 containers failed**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 12s，10 tasks 中 5 executed、5 up-to-date，98/98 成功**。成品 294,262 字节 / 174 条目，SHA-256 见末尾 r35 记录；历史 jar 保留，未 clean。 |
| r35 `runServer -PsmokeTicks=100` | 离线单 worker 退出码 0，**BUILD SUCCESSFUL in 33s**，Done (3.637s)，到 100 tick 自动停服保存三个维度；`run/logs/latest.log` 8,682 字节，`Exception|ERROR` 匹配 0。只验证专用服务端能加载并保存，没有玩家连接、真实扳手点击、PNG 换图执行或实机批量改旗验收。 |
| r36 `logicTest` / `build` | 显式 Oracle JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 7s，104 tests found / 104 successful / 0 failed / 0 skipped，0 containers failed**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 10s，104/104 成功，0 失败、0 跳过**。成品 315,048 字节 / 185 条目，SHA-256 见末尾 r36 记录；历史 jar 保留，未 clean。 |
| r36 `runServer -PsmokeTicks=100` | 离线单 worker 退出码 0，**BUILD SUCCESSFUL in 25s**，Done (2.286s)，到 100 tick 自动停服并保存三个维度；`run/logs/latest.log` 8,399 字节，`Exception|ERROR` 匹配 0。日志中的 `yutong_flag (version 1.0.1-alpha-r35 -> 1.0.1-alpha-r36)` 是开发存档的正常模组升级提示。只验证专用空服加载与保存，无玩家连接、客户端 OpenGL、缩略图显示、鼠标点选、上传或批量换图端到端验收。 |

| r37 `logicTest` / `build` | 显式 Oracle JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 10s，108 tests found / 108 successful / 0 failed / 0 skipped，0 containers failed**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s，108/108 成功**。成品 316,952 字节 / 186 条目，SHA-256 见末尾 r37 记录；历史 jar 保留，未 clean。 |
| r37 验收边界 | 按项目小改动规则只重新构建并运行自动回归，**未运行 `runServer` 冒烟**；WrenchScreen/DebugService 已编译打包并核对常量池、成品元数据与两张材质字节，不把纯逻辑/契约测试成功当作真实聊天点击、悬停或 Enter 已实机通过。 |
| r38 `logicTest` / `build` | 显式 Oracle JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 7s，113 tests found / 113 successful / 0 failed / 0 skipped，0 containers failed**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 10s，113/113 成功，0 失败、0 跳过**。成品 317,976 字节 / 186 条目，SHA-256 见末尾 r38 记录；历史 jar 保留，未 clean。 |
| r38 验收边界 | 未运行 `runServer` 冒烟（新配置项的实际 TOML 生成/缺键加载、模组启动未重新实跑）；已编译打包并核对 MANIFEST/mods.toml、配置布尔值与 getter、`DebugService.Session.sourceOffsetY`。未实机确认聊天与扳手命令天蓝色、复制后相对高度/停止/复位/撤销/重启保留，及已有 `visible` 记录不受默认配置覆盖；自动测试不替代真实客户端与世界验收。 |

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
- **r30 验收边界**：本分支按用户要求从 r21 分叉，保留核心/红石等独立更新，改用原版实体追踪与距离/视锥规则，不再提供自定义远距旗面通道、距离/LOD 或探针。实际只完成源码/字节码核对、79 项纯 JVM 测试、完整打包和专用服务端启动/保存冒烟；**没有真实 OpenGL 客户端、多人服务端实机、光影/Distant Horizons/Embeddium/Oculus 联测、FPS/MSPT 测量或真实世界布线验收**。不能据此宣称已经解决或复现了远距线中的多人卡顿；本分支的预期是旗面仅在原版允许的追踪/渲染范围内由实体渲染器绘制。仍需在备份后的测试世界验证：放置/加载核心自动出单旗、装饰拆装不影响、拆核心清理且新核心不继承绑定、红石核心与正下方底座合并边沿、旧记录恢复，以及原版设置下可见距离/阴影表现。
- **r31 验收边界**：用户实机报告 r30 旗面与实体不显示。r31 已用纯 JVM 同步字段契约测试、编译后字节码检查、80 项自动测试、完整打包与专用服务器启动/保存冒烟验证修复路径；**本代理没有在真实 OpenGL 客户端肉眼确认 r31 旗面恢复、多人同步或光影/阴影表现**。契约测试证明编译结果声明并使用原版可选坐标访问器且移除旧服务端字段，冒烟证明打包模组可加载；不能代替真实客户端服务端 metadata 往返。请在同一测试世界的客户端与服务端都换为 r31 后验证现有旗和新建核心可见、单旗不重影、移动/外观/图片仍可同步，并备份后再试。
- **r32 验收边界**：用户确认 r31 的旗面恢复，但反馈移动距离或时间为奇数时动画一卡一卡，要求补回匀速直线显示。r32 已核对 Forge `EntityRenderer.getRenderOffset` 的布面/阴影调度，检查编译后 `getRenderY` 的纳秒时钟与采样调用以及渲染器偏移方法，并用 86 项纯逻辑测试、完整构建、空服启动/保存验证采样数学与打包路径；**没有真实 OpenGL 客户端肉眼验收、双客户端网络往返、帧时间采样或不同光影/优化模组下的运动表现测试**。请备份后用 r32 双端验证奇数格/奇数秒的上下移动、小数距离与时长、慢速小位移、中途走近/加入、停止/完成/新目标切换，以及期望的阴影表现。原版阴影仍跟原版实体坐标，连续偏移只用于布面；这是有意的范围边界，不把测试成功写成用户实机已通过。
- **r33 验收边界**：本版按反馈将“默认显示、手动隐藏”改为**新建/加载/旧记录缺字段一律默认隐藏，手动显示或成功应用非空图片才显示**，并处理静态审查指出的暂停、OP 和状态污染问题。已通过纯逻辑/编译产物契约回归、完整构建、成品元数据与字节码核对，以及空开发服务端加载、运行、保存冒烟；**没有真实 OpenGL 客户端肉眼验收新旗默认隐藏、显示/隐藏按钮、旧世界升级默认隐藏、隐藏后旗布与阴影均无残留、隐藏旗仍随计划移动或继续红石、单人主界面不暂停、准星与名称命令 OP 校验、上传失败不污染图库或另一玩家同时修改时的一致性**。真实客户端与专用服务端均须使用 r33；升级前备份测试世界与图库。若从带旗世界升级，旧记录默认隐藏是预期行为，不应解释为旗面再次丢失。
- **r34 验收边界**：本环境未连接真实 OpenGL 客户端，也没有第二名玩家或人工鼠标键盘操作；已做纯逻辑/契约测试、源码复核、完整构建、成品元数据与类列表核对及专用空服加载/保存冒烟。**未实机验收**扳手创造页签图标与中英文字、取源、面板排版/按钮、各 GUI 尺度、潜行右键粘贴、真实多旗范围的预览数量、换图与图标解码、升降及撤销恢复、方向线段克隆/水源/不可替换/未加载跳过、令牌过期或目标变化取消、跨维/远距不处理、非 OP 的每种命令/网络入口拒绝、多人并发限流和会话内存回收。冒烟日志中的 `1.0.0-release-r33 -> 1.0.1-alpha-r34` 是开发存档升级提示，不是失败；没有真实批处理或客户端验收。升级前备份测试世界与配置，双端均用同版 r34。
- **r35 验收边界**：用户截图显示 r34 面板仍保留四方向复制，并反馈 `kaz_01` 与 `kaz_01.png` 在批量换图输入框中都不能显示图片。本版已移除方向按钮、线长、方向型服务端入口与 `clone`/`cloneat` 命令，并用纯逻辑/契约测试、完整构建、成品字节码和空服加载核对；换图沿用既有 `ServerImageLibrary.importLocal` 文件名解析与规范化入库路径，现有文件名/PNG 规范化测试一起通过，新契约确认 `DebugService.previewImage` 调用导入和广播。**没有真实 OpenGL 客户端复测按钮布局、Enter 键、实际源 PNG 导入与批处理确认应用，亦没有在真实服务器中验证完整 UI→服务端→图库→确认→旗面变化链路**；仍需双端 r35 与备份后的图库/世界做实机确认。用户自己的 TestClient 进程未被关闭或改动。
- **r36 验收边界**：用户确认 r35 可正常使用后提出图库缩略图弹窗需求。本版通过纯网格/选择/契约测试、离线完整构建与专用空服冒烟，逐格边界、整数 fit、分页、只预览不改草稿、无旧循环入口等均有检查；**没有真实 OpenGL 客户端验证弹窗在不同窗口缩放比下的排版、实际动态纹理生成/释放、本地大图缩放质量或逐帧解码节奏、服务器缺图排队与多张分页加载、缩略图/关闭/翻页/Esc/滚轮的实机输入，也没有完成真实客户端选图→应用/上传或扳手选图→批量预览→确认的端到端流程**。需双端 r36、备份测试世界与 `gallery/` 后实机确认；本地新增 PNG 仅客户端预览，批量弹窗只列服务器图库，不会把本地路径当成服务器图片。
- **r37 验收边界**：用户确认 r36 可正常使用，并反馈已自行更新扳手及创造页签图标材质，要求批处理预览中的确认命令点击后填入聊天栏但仍须玩家按 Enter。本版通过 108 项纯逻辑/契约测试、完整构建、成品清单/元数据核对与源码及 JAR 内材质 SHA-256 对照；**没有真实 OpenGL 客户端验证聊天反馈或扳手面板中文字显示、下划线、悬停提示、点击后聊天栏输入内容/光标、是否需要再次 Enter、长令牌在不同 GUI 缩放下是否截断，也没有重测图库、批量换图或撤销端到端**。测试仅证明使用原版 `SUGGEST_COMMAND` 且不引用 `RUN_COMMAND`，不替代实机点击；请双端 r37 后备份测试世界与 `gallery/` 再试用。

## 版本与发布记录

- **1.0.1-alpha-r34**：新增仅 OP 的开发调试工具。创造页签调试扳手可捕获非身份模板、打开预览面板、潜行右键粘贴独立新旗；`/flagbatch` 覆盖半径内统一显隐、升降、停止、复位、换图/清图、波幅/镜像/朝向、模板全属性/变换/动画/运动/红石及单线复制。默认半径 64（1～256）、线长 5（1～64），只处理同维已加载目标；所有编辑先预览再确认，令牌约 2 分钟，变更失效，仅可撤销该玩家最近一次内存记录。协议 `16` 新增调试状态包并扩展请求包（共 15 种包），19 项配置和原有持久化不变，无远距通道/探针。97 项测试、完整构建与 100 tick 空服冒烟通过，未真实客户端/批处理实机验收。成品与哈希见文末 r34 记录。
- **1.0.1-alpha-r35**：根据实机截图移除调试扳手的北/东/南/西方向复制、线长、复制预览及 `/flagbatch clone`/`cloneat`，只保留右键核心取源、潜行右键单面新旗粘贴；批量换图界面和纯指令改为同时接受已有图库 ID 或 `gallery/` 中 PNG 文件名（`kaz_01`、`kaz_01.png`），源图经服务端验证规范化入库与图库广播后只生成待确认预览，输入框 Enter 可提交，清图仍为独立动作。协议 `17` 仍 15 种包，19 项配置与核心/实体/图库持久化不变，无远距或探针。98 项测试、完整构建和 100 tick 空服冒烟通过，未真实客户端实测。成品与哈希见文末 r35 记录。
- **1.0.1-alpha-r36**：核心控制台本地/服务端图库与扳手图库选择改为两行五列有界缩略图弹窗，点选只预览或填入输入框，应用/上传/清图及批量预览确认逻辑保留；协议仍 17、15 种包、19 项配置。
- **1.0.1-alpha-r37**：聊天与扳手批处理预览中的 `/flagbatch confirm <令牌>` 可点击填入聊天命令栏，使用原版 `SUGGEST_COMMAND`，仍需玩家按 Enter，服务端权限、令牌、过期与目标校验不变；包含用户更新的扳手及创造页签图标。协议仍 17、15 种包、19 项配置。108 项测试与完整构建通过，小改动未运行冒烟，未真实客户端点击验收。
- **1.0.1-alpha-r38**：批处理确认命令单独设为天蓝色并保留下划线、点击填入与 Enter 确认；调试扳手取源并直接粘贴时复制源旗当前相对自身举升高度，新旗在新底部上方相同高度静止，可正常停止/复位；新增 `defaultFlagVisible=false` 配置，新旗及缺失显隐字段的旧记录按配置，已保存值优先。仍 17 协议/15 包，配置增至 20 项，NBT/图库不变。113 项测试与完整构建通过，未运行冒烟/实机验收。
- **1.0.0-release-r33**：新增持久化与同步的旗面显隐。新旗、加载旗及缺少新字段的旧记录默认隐藏；主界面按钮手动显示/隐藏，成功应用非空图片自动显示；姿态、镜像、波幅、改名、移动、红石不自动显示，隐藏不暂停模拟、不删实体但跳过布面与独立阴影。主界面不暂停集成服务端；准星本地 `/flag` 同验 OP，名称解析走权威目录；上传成功落盘后才入图库并自动显示，失败不污染状态。协议升 `15`，仍 13 种包、19 项配置，NBT 增可选 `visible`；87 项纯逻辑测试、完整构建与 100 tick 空服冒烟通过，未实机验收。详见文末 r33 记录。
- **1.0.0-beta-r32**：补回移动旗面的连续匀速显示。客户端使用已同步的起点、目标、总时长、版本与单调时钟，从当前高度按剩余分数时长逐帧采样；同一版本被量化或稀疏发送的位置不再驱动布面速度，服务端等距步进和权威落点不变。连续偏移只作用于旗布，原版阴影仍跟原版坐标。协议仍 `14`、19 项配置、NBT 与包集合沿用；新增 6 项采样回归（总计 86 项），完整构建与 100 tick 服务端冒烟通过，无真实客户端验收。详见文末 r32 记录。
- **1.0.0-beta-r31**：修复 r30 的客户端旗面与阴影完全不绘制。将核心绑定从仅服务端字段改为 `OPTIONAL_BLOCK_POS` 实体同步数据并保留唯一旗面守卫，显示不再依赖未同步的 NBT/字段；不要求重建已有旗。协议 `14`，13 种包、19 项配置及 NBT 三键沿用；新增编译产物同步契约回归，80 项纯逻辑测试、完整构建与 100 tick 服务端冒烟通过，无真实客户端实机验收。详见文末 r31 记录。
- **1.0.0-beta-r30**：从 r21 创建原版渲染分支。带回 r23 核心独立生命周期、三装饰纯装饰、单旗唯一所有者与 r24 底座联动输入，并保留 r22 图片请求重试；不带入远距世界绘制、距离权威/LOD、诊断探针。`FlagEntity` 使用原版位置/距离规则，协议 `13`，配置仍 19 项；79 项纯逻辑测试、完整构建与服务端 100 tick 冒烟通过，无真实客户端实机验收。详见文末 r30 记录。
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

## 1.0.0-beta-r30 原版渲染分支（2026-12-27）

### 需求、基线与取舍

- 用户此前反馈多人时旗布飘扬卡顿，要求审查并可加客户端/服务端探针。诊断线停在 r29；本轮用户明确停止诊断，要求在 **r21 基础上创建新分支**，把 r21 之后除“无限距离渲染”外的更新带入，并规定新分支**不做无限远距绘制，随原版渲染逻辑**，版本 `1.0.0-beta-r30`。实际从 `f38d955`（r21 的 0.1.0-r21）创建 `release/1.0.0-beta-r30`，没有重置或覆盖 main 的历史，也没有把未跟踪的用户记录加入版本控制。
- **保留的功能更新**：r23 的核心即系统、三装饰纯装饰、拆核心释放、记录恢复、重复视觉清理、唯一旗布/阴影；r24 的紧贴正下方底座联动红石输入及其纯算术。r22 的客户端图片请求定时重试是通用加载可靠性修复，不依赖远距视图，随 `ClientImageCache` 及会话清理一并保留。旧旋转、姿态、透明 PNG、图库、四档滑块、运动、控制盘与改名能力以 r21 为基线保留。
- **刻意不带入的远距线**：r22 的每帧世界绘制、跨维度公开视图状态/缓存/全量登录同步及旗面渲染器拆分；r25 的客户端远距半径、r26 默认值、r27 的服务端权威下发/重载同步与距离 LOD、网格降采样，以及 r28–r29 的探针/计时/日志工具。它们与自定义远距通道是一套展示或诊断路线，不属于这个只随原版实体管线的稳定分支。没有删改 main 或其他版本的制品、标签。

### 实现摘要

- **原版实体生命周期与距离**：`FlagEntity` 是正常追踪的 Forge 实体，服务端每 tick 的权威位置继续由原版实体数据包同步。客户端删除旧 `clientAnimation*` 墙钟采样，`getRenderY(partialTicks)` 返回 `getPosition(partialTicks).y`，布面位置与原版阴影同钟。对照 Mojmap Forge 1.20.1-47.4.20 本地映射源码，`Entity.shouldRenderAtSqrDistance` 基于实体包围盒尺寸、原版视距倍率判断，`EntityRenderer.shouldRender` 再做可见性/视锥检查；因此删除 r21 的 `shouldRenderAtSqrDistance → true`，不再越过原版距离检查。保留随 scale/offset 扩张的 `getBoundingBoxForCulling`，仅让正确的大旗面不被视锥误裁，不扩大追踪距离。`ModEntities` 的 `clientTrackingRange(10)` 等原版参数未改。没有世界绘制订阅、额外投影/雾、远处补画、旗布 LOD、渲染距离配置或强制加载区块。
- **只有一位绘制者**：`FlagEntityRenderer` 在造顶点与 `super.render` 阴影前检查绑定坐标，仅在 `ClientLevel.entitiesForRendering()` 中存活且绑定同一核心的 `FlagEntity` 里选取最小实体 ID；非 canonical 候选直接返回。纯 `FlagEntityIdentity.canonicalId` 负责稳定选取与接管逻辑。r23 的服务端 `findBoundFlag` 保留一个并清理其余绑定实体，客户端再兜底，防止重复旗面或重复阴影；普通原版调用仍由 r21 的裁切几何、柔波、Buffer 与阴影参数绘制。
- **核心、装饰、远程盘**：`SpecialFlagBlock` 放下、右键、加载均通过幂等 `FlagService.ensureCore` 建立或恢复系统；旧 `activated` 字段只兼容读取，有效性由核心记录、维度、坐标、方块与持久化路由核对决定。`FlagService.onCoreRemoved` 释放目录/UUID/规则与绑定视觉，`PoleBlock` 去掉所有结构移除耦合，底座/杆身/顶饰可独立摆放拆除。删除 `FlagStructure`、`StructureShape`。控制盘 `useOn` 只接受直接命中的有效核心，持盘使用键打开已有 UUID 绑定界面；右键核心打开控制台，名称绑定仍由服务端校验。中英语言资源各 120 键、键集一致，核心/装饰名称、离线/在线提示和交互文案已同步。
- **红石只围绕核心**：删除 r14 整塔聚合。`SpecialFlagBlockEntity.measurePower` 只合并有效核心自身六邻普通/直接信号与其正下方 `FLAG_BASE` 提供的输入；`FlagRedstoneSampling.basePower`/`linkedPower` 分别取最大值并夹到 0–15，底座输入只含自身六邻及正下方朝上的普通/直接输出，不递归其他杆件、不发射或替换周边红石网络。合并值交给核心 BE 原有单一零交叉器；持续供电、重叠输入、读档基线不重复触发。规则仍保存在核心 NBT；底座无独立规则/配置。r24 的三种纯算术测试继续在本分支运行。
- **通用图片重试**：`ClientImageCache.REQUESTED` 改为记录请求时刻，未成功加载的图片可按 5 秒节流重试，成功/移除时清理；`ClientSessionEvents` 在新登录与登出时清空上一会话待处理请求。不建立远端旗面视图状态，不改图片格式、上传校验或服务端图库。
- **协议与配置**：`gradle.properties` 的 `mod_version=1.0.0-beta-r30`；`ModNetwork.PROTOCOL="13"`，仍是 r21 的 13 个注册包，无 r22 后的视图/设置/探针包。新分支协议号有意既区别于 r21 的 `9`，也区别于远距线 `10`–`12`；不承诺与任何旧客户端/服务端混用。主配置仍 19 项中文说明，无新增距离、LOD 或探针开关。README、发布介绍与本文档同步分支范围与限制；历史 r04–r29 记录保留为各自版本的事实。

### 实际回归、构建与边界

- **测试与打包**：显式 JDK 17、离线单 worker `logicTest` 退出码 0，**79 tests found / 79 successful / 0 failed / 0 skipped，0 容器失败**，BUILD SUCCESSFUL in 7s；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s，79/79 成功**。r23 核心生命周期/控制盘/红石文案与身份测试、r24 底座输入测试通过；r22 视图缓存、r25–r29 距离/LOD/探针测试不属于本分支，未把它们计入数量。仅 JVM 纯逻辑，不启动 OpenGL 客户端。
- **成品核对**：`build/libs/yutong-flag-1.0.0-beta-r30.jar`，**230,107 字节 / 142 条目**，SHA-256 `5F96ECF7592CD9B79C6DEF42D7266459EC101B90718BA2BD643C64118B9D2630`。解包确认 `Implementation-Version: 1.0.0-beta-r30`、`modId="yutong_flag"`、`version="1.0.0-beta-r30"`、Forge `[47,)`、MC `[1.20.1,1.21)`；包含更新后的 `FlagEntityIdentity`、`FlagRedstoneSampling`、`FlagEntityRenderer`、`FlagEntity`、`FlagService`、`ClientImageCache`、`ModNetwork` 等。成品不含 `FlagWorldRenderer`、`FlagWorldViews`、`FlagShapeRenderer`、`FlagViewState/Store/SyncPacket`、`FlagRenderPolicy/Lod/Distance`、`RenderSettingsPacket`、`ConfigEvents`、`ClientPerformanceProbe`、`ServerPerformanceProbe`、`PerformanceProbeWindow`、`ProbeLogFormat`、`FlagStructure`、`StructureShape`。旧 jar 保留，未执行会清历史的 clean。
- **开发服务端冒烟**：离线单 worker `runServer -PsmokeTicks=100` 退出码 0，**BUILD SUCCESSFUL in 26s**，Done (2.426s)，100 tick 后自动停服并保存 `overworld/the_nether/the_end`，`run/logs/latest.log` 8,952 字节，`Exception|ERROR` 匹配 0。只验证专用开发环境能加载打包类并正常启停、保存，不含真实玩家、真实旗布像素、红石布线或网络往返。
- **未实机验收**：没有打开带光影或 Distant Horizons 的客户端，也没有多人专用服务端对 r30 做观感、FPS/MSPT、同步延迟或兼容性测试。本分支的设计是撤回自定义远距绘制、回到原版追踪/距离/视锥；不是对 r28–r29 卡顿根因给出新的性能修复，也不能从 79 项测试或空服冒烟推断任何实际帧率收益。后续实机应先备份测试世界，用同版 r30 双端验证核心单旗、核心/底座升降沿、位移布面/阴影和原版渲染距离下的可见范围。

## 1.0.0-beta-r31 恢复旗面显示与实体同步绑定（2026-12-27）

### 用户反馈与根因

- 用户报告：“旗帜怎么没了，实体不渲染了”。r30 目标是在保留唯一布面/阴影的同时跟随原版实体管线；r31 只修复这个回归，不恢复 r22–r29 的远距渲染、LOD 或探针，也不改变核心、红石、姿态或动画数学。
- **根因是客户端不可见的判定输入，不是实体未注册或纹理缺失。** r30 `FlagEntityRenderer.render` 在任何布料顶点和 `super.render` 阴影前读取 `entity.getBoundPos()`，空绑定或非 canonical 直接返回；canonical 检查又在客户端已加载实体中筛选 `flag.isBoundTo(bound)`。但 r30 `FlagEntity` 的 `boundX/boundY/boundZ/hasBinding` 是普通服务端字段，只在放置/加载及绑定方法中更新；客户端没有服务端 NBT，这些字段在客户端镜像始终是未绑定。于是每面旗都被当作无效候选，旗面与阴影一起消失。原版注册与事件订阅存在并不足以让这个字段跨端可见。

### 修复与兼容性

- `entity/FlagEntity` 新增静态 `DATA_BOUND_POS = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS)`，由 `defineSynchedData` 定义为 `Optional.empty()`；`bindTo` 写入 `Optional.of(polePos.immutable())`，`isBoundTo(BlockPos)` 比较同步坐标，`getBoundPos()` 返回 `Optional.orElse(null)`。删除旧 `boundX/Y/Z`、`hasBinding` 实例字段，不再保留一个会与服务端状态分叉的影子副本。可选坐标序列化器及 `defineId/define/get/set` 已对实际 Mojmap Forge 1.20.1 映射 jar 核验。
- 客户端 `FlagEntityRenderer` 的守卫与绘制顺序不变：用已同步的绑定判断存活同核心实体中的最小 ID，仅 canonical 所有者进入原版实体绘制；重复实体仍不画布也不画阴影。这样恢复显示且不重新引入 r23 以来的双旗风险。纹理、透明裁切、姿态、柔波、阴影半径、原版追踪/距离/视锥均未改。
- NBT 继续读取/写入旧 `boundX/boundY/boundZ` 三键：`readAdditionalSaveData` 三键齐全才设置同步坐标，否则视为未绑定；`addAdditionalSaveData` 仅在有绑定时写三键。已有存档的旗可沿用，无需重建旗帜或重置世界；这只是对绑定实体的恢复，不把 r30 中已经自然耗尽的临时绑定当作持久数据。`gradle.properties` 的 `mod_version=1.0.0-beta-r31`；`ModNetwork.PROTOCOL="14"`，13 种包、配置 19 项与图库格式沿用。协议升级仅因实体 metadata 布局改变，必须双端 r31，不能单边混用 r30。

### 回归、构建与验收边界

- 新增 `src/test/java/com/yutong/flag/logic/FlagEntitySyncContractTest.java`，以 JDK `DataInputStream` 解析逻辑测试 classpath 上编译后的 `FlagEntity.class` 常量池与字段表，不加载 Minecraft 运行时。断言存在描述符 `Lnet/minecraft/network/syncher/EntityDataAccessor;` 的 `DATA_BOUND_POS`、存在 `OPTIONAL_BLOCK_POS`、不存在旧 `hasBinding` 或 `boundX/Y/Z` 字段；若退回 r30 的纯服务端存储，此测试失败。
- 显式 Oracle JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 9s，80 tests found / 80 successful / 0 failed / 0 skipped，20 容器成功**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s，80/80 tests 成功**，10 tasks 中 5 executed、5 up-to-date。日志仅临时输出到 `%TEMP%/yutong-r31-logictest.log`、`yutong-r31-build.log`。
- **成品** `build/libs/yutong-flag-1.0.0-beta-r31.jar`：**230,328 字节 / 142 条目**，SHA-256 `1C0ACC79115D83D4770CAEB98868D48F80D6BB330D57D1A96605D6B7C9BAE414`。解包确认 `Implementation-Version: 1.0.0-beta-r31`、modId `yutong_flag`、`mods.toml` 版本 r31，包含更新后的 `FlagEntity`，不含未打包的测试类；r30/r31 成品均保留，未 clean。`javap -p -c` 确认 `bindTo` 调 `SynchedEntityData.set(DATA_BOUND_POS, ...)`，`isBoundTo/getBoundPos` 调 `SynchedEntityData.get(DATA_BOUND_POS)`，`defineSynchedData` 调 `define(DATA_BOUND_POS, Optional.empty())`。
- **加载冒烟** `runServer -PsmokeTicks=100` 退出码 0，**BUILD SUCCESSFUL in 26s**，Done (2.485s)，到 100 tick 自动停服并保存三个维度；`run/logs/latest.log` 8,394 字节，`Exception|ERROR` 匹配 0。仅证明开发服务端可加载/保存，不证明远端玩家的可见性、实体 metadata 实际往返、旗布/阴影像素或多人性能。未用真实 OpenGL 客户端肉测，实际恢复效果需用户以同版 r31 双端确认；尤其保留备份测试旧存档旗、新放核心、单人及多人可见性。

## 1.0.0-beta-r32 移动旗面连续匀速显示（2026-12-27）

### 用户反馈与根因

- 用户确认 r31 旗面恢复后指出，移动距离或时间存在奇数时动画仍一卡一卡，尤其多人动态制作缓慢。这里的“奇数”是表象：r32 不按奇偶分叉，而是对所有有效的有限距离、时长和帧间隔应用同一线性采样。
- **服务端按 tick 等距，旗布却只跟原版实体的离散位置显示。** 原版 `ServerEntity` 将小幅位移按固定精度量化，未达到发送阈值的慢速变化可继续暂缓发送；客户端 `getPosition(partialTicks)` 只在上一个和当前已收到的位置之间插值。因此每 tick 都走相同距离的权威位置，在远端或慢速布面上仍可能表现为走一下、停一下，距离/时长不能整除时更明显。r31 直接使用该原版高度作为布面 Y，虽与阴影同钟，却没有使用已经同步的移动计划做连续显示。

### 连续采样与阴影边界

- 新纯类 `logic/FlagMotionRenderSampler` 按动画 revision 管理显示状态。首次见到新版本时仅以客户端原版当前高度作起始锚点，不在运行中反复追随量化高度；运行中 moving 计划由 `(authorityY - planStartY) / plannedDistance` 估计已完成比例，保留 `totalTicks * (1 - progress)` 的分数剩余时长，再以 `(now - anchorNanos) / NANOS_PER_TICK` 在线性公式中采样。中途加载或进入追踪范围只走估计剩余部分，不从头播放也不把整 tick 取整造成尾差；同版本的冻结/跳变包不会暂停或抖动这条显示时间线。到达、停止、完成、复位或新计划使用新 revision 或权威高度精确切换。无效、未同步或非有限计划回退原版高度。
- `FlagMotion.sampleY` 新增分数总时长/已走时长重载，保留原整数重载与旧动画数学。`FlagEntity.getRenderY(partialTicks)` 在客户端把同步的动画版本、moving、起点、终点、总 tick、原版高度与 `System.nanoTime()` 交给实体的采样器；服务端或非客户端只返回原版高度。该采样不写实体位置、NBT、同步数据或服务端动画进度。
- `FlagEntityRenderer.getRenderOffset` 返回布面相对原版高度的 Y 偏移；原版实体调度器对布面应用偏移，绘制阴影前撤销偏移。`render` 不再额外叠加高度以避免二次偏移。阴影仍按原版离散位置绘制，不是 r31 的“同钟”，也不声称与连续布面逐帧重合；光影是否/如何绘制阴影仍由其实现决定。

### 回归、构建与验收边界

- 新增 `src/test/java/com/yutong/flag/logic/FlagMotionRenderSamplerTest.java` 6 项：奇数距离与奇数 tick 总时长的逐帧等距（含已走部分与量化起点噪声）；同版本稀疏、冻结和跳变位置包的线性输出；迟到观察的当前高度与剩余分数时间线；完成、停止、复位和新计划替换；未同步默认/无效计划回退；上下方向共 60 组奇偶/小数距离与时长的同一定律。曾只改测试中 `long` 实参编译错，并把剩余时长从整数改成保留分数，避免仅修复奇偶却引入尾段跳动。
- 显式 JDK 17、离线单 worker：`logicTest` 退出码 0，**BUILD SUCCESSFUL in 7s，86 tests found / 86 successful / 0 failed**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 9s，10 tasks 中 5 executed、5 up-to-date，86/86 tests 成功**。日志只在 `%TEMP%/yutong-r32-logictest.log`、`yutong-r32-build.log`、`yutong-r32-server.log`，不写入项目或发布包。
- **成品** `build/libs/yutong-flag-1.0.0-beta-r32.jar`：**231,993 字节 / 143 条目**，SHA-256 `828FA321216923994FD81538689698CF11E3E361EB9F1F6953E0642B5ED566BD`。解包核对 `Implementation-Version: 1.0.0-beta-r32`、modId `yutong_flag`、`mods.toml` 版本 r32、Forge/MC 范围；包含新采样器类。`javap` 核对 `FlagEntity.getRenderY` 调用 `System.nanoTime()` 与 `FlagMotionRenderSampler.sample`，渲染器声明 `getRenderOffset`；分支不含客户端探针。协议仍 `14`、13 种包、19 项配置及 NBT 不变，r31 与 r32 线格式相同，但 r31 客户端无此显示修复，请双端使用 r32；没有重建世界或核心的要求。
- **加载冒烟** `runServer -PsmokeTicks=100` 退出码 0，**BUILD SUCCESSFUL in 26s**，Done (2.519s)，到 100 tick 停服并报告所有维度已保存；`run/logs/latest.log` 8,393 字节，`Exception|ERROR` 匹配 0。这里只确认开发服务端可加载、运行和保存，没有玩家移动旗帜、客户端渲染、网络延迟或 FPS 测量，不能替代真实多人验收。

## 1.0.0-release-r33 默认隐藏、显隐控制与交互审查修复（2026-12-28）

### 需求与状态语义

- 用户在 r32 确认动画修复后提出：旗帜应默认藏起来，可以手动拿出来展示，也可以在应用图片时自动显示。实现采用**默认隐藏、显式展示**：新建记录初始不可见；保存在核心的旧数据没有 `visible` 或值不合法时也按隐藏读取；旧 r32 的绑定、图片、姿态、运动和红石数据不重建。显隐属于核心记录并随 NBT 持久化，不写进图片或客户端临时状态。
- 主控制台左下新增显示/隐藏按钮，状态来自服务端快照。同一核心的操作权限沿用现有规则，普通玩家可查看和手动切换显隐；OP 限制的是控制其他玩家旗帜与上传图片，不是要求 OP 才能展示自己的旗。按钮动作沿用控制请求的网络路径，不新增独立斜线命令。
- 自动显示只发生在**明确应用非空图片且服务端确认成功**时：主控制台选择图库图片后应用、对已授权目标执行图片应用、PNG 上传与姿态一并提交成功。仅改姿态、镜像、波幅、名称、执行移动/停止/重置/红石，不自动显示；清除当前图片不是应用图片，保持隐藏或显示原状态，不隐式展示也不隐式隐藏。隐藏期间不出现在旗面绘制通道，不提交独立实体阴影，但实体/核心和计划仍保留并继续服务端模拟；点击显示直接呈现当前进度，不重播、不删除也不重新生成世界。

### 画面与单人集成服务端

- `FlagEntity` 增加原版同步数据 `DATA_VISIBLE`，核心记录作为唯一权威；`isInvisible()` 同时检查显隐，让原版实体调度器不单独提交隐藏旗的阴影。`FlagEntityRenderer.shouldRender/render` 均检查可见性与原有唯一规范实体约束，隐藏时布面提交与 `super.render` 阴影都跳过。渲染在原有旗帜构造/姿态提交前的早退避免为隐藏旗计算或上传纹理；不改原版追踪规则、旗帜形状、飘扬公式或 r32 的连续上升下降采样。
- `FlagControlScreen.isPauseScreen()` 返回 `false`。Minecraft 单人集成服务端默认在暂停菜单类界面打开时停止 tick，导致此前控制动作看起来提交后不动；主控制台保持运行后，按钮、重命名、移动和显隐能由集成服务端处理。客户端 `Screen` 生命周期由原版管理，退出仍正常恢复游戏控制，没有另开线程或绕开服务端权威。

### 命令权限与目录一致性

- `/flag` 的本地准星入口与按名称入口现在都先执行配置的 OP 权限检查，再解析目标或执行动作；此前部分本地入口绕过了 OP 检查。普通玩家仍可在自己的核心主界面手动控制；远程控制盘绑定、上传新图、按名称控制他人旗帜和 OP 命令边界保持一致，不以客户端按钮可见性代替服务端授权。
- 带名称的命令补全与执行改用 `FlagDirectorySavedData` 的当前名称索引，不再使用旧 `FlagSavedData` 名称表。这样改名后不会因过期缓存找不到新名称或给错目标；最终目标仍由统一 `FlagService` 权限、目标有效性和规则重校验。

### 上传、失败隔离与协议

- 上传完成改为 `FlagService.completeUploadedImage`：在服务器线程先检查玩家、OP、目标与规则授权、姿态范围与限流，全部通过后才将已收齐的字节写入 `ServerImageLibrary`；写入成功才加入图库并应用姿态/显隐、广播状态和图库。解码/尺寸/图库容量/授权/限流失败不先落盘，也不留下未引用图片或把旗提前显示。
- `FlagAction` 尾部增 `SHOW/HIDE`；`FlagSnapshot` 尾部增 `visible`；`FlagStylePacket` 尾部增 `appliesImage` 意图；`DATA_VISIBLE` 是新的实体同步访问器。`ModNetwork.PROTOCOL="15"`，仍是 13 种既有的包，不新增包类型、配置键或第三方依赖。快照/样式/动作/实体同步布局均变化，双端必须同用 r33，不能与 r32 或更早版本混连。

### 回归、成品和验收边界

- 新 `FlagVisibility` 只负责“当前可见，或显式应用了非空图片才显示”的纯状态转移；新增 `FlagVisibilityTest` 并扩展 `FlagEntitySyncContractTest` 检查新同步访问器与字段，完整纯逻辑套件共 **87 项**。显式 Oracle JDK 17、离线单 worker：beta 标识阶段的 `logicTest` 退出码 0，**BUILD SUCCESSFUL in 9s，87 tests found / 87 successful / 0 failed / 0 skipped**；完整 `build` 退出码 0，**BUILD SUCCESSFUL in 11s，10 tasks 中 6 executed、4 up-to-date，87/87 tests 成功**。日志只写入 `%TEMP%`，项目不新增运行日志。
- **历史构建（beta 标识）**：同一份 r33 功能代码曾以 `1.0.0-beta-r33`（hotfix）构建并发布，成品 `build/libs/yutong-flag-1.0.0-beta-r33.jar` 为 **234,241 字节 / 144 条目**，SHA-256 `B64C71002678BB323F0B6C289E2916041246771B986C779F8B76652C6A31EF52`，提交 `dd2ea47`、标签 `v1.0.0-beta-r33`。该历史 jar 及标签保留，不改写原发布记录。
- **最终成品（release 标识）** `build/libs/yutong-flag-1.0.0-release-r33.jar`：**234,245 字节 / 144 条目**，SHA-256 `6F422D988E227AFD217E20F970472DDF8B58DC2BD0F54B3B4F70B268F5C189DF`。按用户要求将版本标识定为 `1.0.0-release-r33` 后，用显式 Oracle JDK 17、离线单 worker 重新执行完整 `build`：退出码 0，**BUILD SUCCESSFUL in 9s，10 tasks 中 5 executed、5 up-to-date，87 tests found / 87 successful / 0 failed / 0 skipped**。解包核对 `Implementation-Version: 1.0.0-release-r33`、modId `yutong_flag`、`mods.toml` 版本 `1.0.0-release-r33`、显示名与新增类入包；旧 beta jar 保留，未执行 clean。此次只改版本标识、元数据及文档，没有改动功能、协议 `15`、19 项配置或存档格式。
- **加载冒烟** `runServer -PsmokeTicks=100` 在最终改名前、相同功能代码的 beta 标识成品上退出码 0，**BUILD SUCCESSFUL in 29s**，Done (3.011s)，到 100 tick 自动停服并保存 overworld/the_nether/the_end；`run/logs/latest.log` 8,378 字节，`Exception|ERROR` 匹配 0。按项目小改动无需重复冒烟规则，release 标识定稿后未重跑服务端，仅重新执行完整构建与 87 项测试并核对新成品元数据。
- **未实机验收**：本环境没有真实 OpenGL 客户端或第二名玩家。因此不声称肉眼确认按钮布局/中文文案、新旗与旧档升级默认隐藏、隐藏后布面及阴影无残影、显示能立即看到正确姿态、主控制台不暂停移动、跨玩家同步、OP 拒绝和上传失败回退。以上由源码审查、纯逻辑/契约回归、完整构建、成品核对与空服加载证明到相应范围；真实游戏行为仍需同版双端与备份世界确认。

## 1.0.1-alpha-r34 调试扳手、模板复制与范围批处理（2026-12-29）

### 需求与边界

- 用户提出更新开发调试功能：以扳手作为综合调试物品提供批量复制；批处理可以纯指令完成，在一定范围内（示例为玩家 64 格）统一换图、升降、显隐、将指定旗帜的变换套给其它旗、统一调整动画，或套用某面旗除名称外的全部属性。实现把**范围操作与身份复制分开**：范围批处理只修改当前维度已加载并位于玩家半径内的已有有效核心；复制在工作台界面或指令中另走预览和独立新身份路径。二者共享模板、白名单动作、服务端权限、过期令牌和最近一次撤销。
- 模板是可复用快照，包含当前 `imageId`、`FlagTransform`（偏移、缩放、三轴角度、镜像、波幅）、水平 `facing`、显隐、`FlagRedstoneRule` 和已保存 `FlagConsoleInputs`。不含 UUID、系统名、世界/坐标、实体、目录路由或正在执行的 `FlagMotion.MovePlan`。复制得到新 UUID 与新自动名，保留源模板；原旗之后编辑、移动、改名或删除不传播到副本，撤销移除副本也不影响源。模板不进入 NBT，不增加世界或协议外配置文件。
- 定位纯逻辑与测试留在无 Minecraft 运行时依赖的 `logic`：采用 `FlagFacing` 的固定四向 id 代替在纯逻辑类型里直接引用游戏 `Direction`；`FlagBatchRules.validMotionInputs` 复用 `FlagMotion.planMove`。原版坐标、方向和生物/方块 API 只留在 `DebugService`、命令、物品与网络边缘。初次 `logicTest` 因新类夹带 Minecraft 类型失败后完成这次分层重构，未通过排除测试掩盖问题。

### 模板、批量动作与撤销

- 单一动作按 `FlagBatchKind` 应用：`IMAGE` 换图且真实非空时调用 r33 的自动显示规则，`clearimage` 保持原显隐；`SHOW/HIDE` 设置显隐；`template` 写入所有模板属性；`transform` 替换完整变换；`animation` 只写源波幅、镜像、保存的运动输入，保留目标位置姿态与当前执行；`wave`/`symmetry` 只改对应外观；`facing` 改水平朝向；`motion` 只写已保存升降输入；`redstone` 只写规则；`MOVE_UP/DOWN/STOP/RESET` 走运动逻辑，不重置外观或显隐。除明确的非空换图、显隐和模板外，批处理不擅自显示或隐藏目标。
- 所有 `/flagbatch` 与扳手操作都需要配置的 OP 权限（默认等级 2）；非 OP 网络动作与指令均被服务端拒绝。`DebugService` 在入口再次验证权限和请求限流；`WrenchActionPacket` 只解码固定动词和值，服务端不执行客户端传来的任意命令。面板按钮只发动作，不直接改世界。范围只取同维度、已加载、有效核心且距离平方不超过半径平方的最多最近 256 项；不强制加载区块、不跨维度或批量改未加载记录。半径默认 64、可在 1～256 调整；供复制的来源还需已经通过有效核心/名称捕获。
- 预览将目标集合/待创建站点和操作冻结为服务端待确认计划，返回短令牌，按服务端游戏时间 2 分钟过期。确认前重验令牌、权限、维度、过期、当前目标有序集合或逐站点可用状态（空气/可替换/源水、无绑定实体、已加载）；任何变化判定预览过期并取消，不拿旧计数静默部分执行。GUI 和指令均先得到“可执行/跳过”计数，再确认。确认写入时每目标再验证图片存在、姿态/数值有限且符合当前配置和运动上限；范围外和不可应用目标跳过。
- 成功修改记录该 OP 最近一次撤销：属性动作保存每目标修改前模板，运动动作保存捕获的运动状态与输入，复制仅记录本次成功创建且 UUID 匹配的坐标。撤销是覆盖式单步而非无限历史；退出登录、内存会话清理、下一次成功批处理/复制都会丢弃旧记录，故不跨客户端重启、不跨服运行、不撤销其他玩家的后续动作。若目标已删除/换系统/区块未加载则保守跳过并计入恢复数，不能误删同一位置的新系统。确认/撤销失败或部分失效明确提示，非静默破坏。
- 直接粘贴与连线复制只对可用站点 `setBlock` 后确保核心/系统/绑定实体，再写新旗模板；失败时清除本次不完整方块。目标为水源时新核心为含水状态。整条线从给定方格起沿水平方向按 `i=0..count-1` 取点，默认界面线长 5、命令允许 1～64；占用/未加载站点保留在计划中标记跳过，全部不可用则无预览。`/flagbatch clone` 起点取准星方块；`cloneat` 使用明确坐标；GUI 由 `previewCloneAhead` 从准星方向取点。确认前站点状态改变则拒执。无负坐标越位、无折返、无隐式跳跃到下一街区。

### 物品、面板、同步与测试

- `flag_wrench` 作为独立 `FlagWrenchItem` 加入创造页签与物品模型/像素贴图，不改任何原有核心/装饰方块。有效核心优先捕获，即使潜行亦不粘贴；潜行对其它位置/空气用准星相邻面直接粘贴一面，普通使用非核心打开 `WrenchScreen`。面板 `isPauseScreen=false`，与 r33 主控制台一样单人集成服务端持续 tick；未授权时不能执行操作。面板文本中英一致，键各 177 个；控制台不要求图形界面即可用纯指令完成主要工作。
- `WrenchStatePacket`/`WrenchActionPacket` 采用有界字段，动作白名单包含范围、显示、隐藏、停止、复位、动画/红石/姿态/运动、图像、波幅、复制、确认、撤销、清源与状态同步。`ModNetwork.PROTOCOL="16"`，共 **15** 个注册包（r33 的 13 加两个调试包）；已有包布局与持久化未重写。核心记录/实体保存不变；调试范围、模板、令牌、预览和目标/撤销记录不写档，重启后自然从空状态开始，不影响已建立旗帜或 r33 的显隐、移动、红石、图库数据。实测服务端日志出现 r33→r34 开发存档版本提示，无阻断。
- 新 `src/test/java/com/yutong/flag/logic/FlagBatchRegressionTest.java` 共 7 项，覆盖模板六类组件与不可变更新、单属性转换、非空图片与清图显隐、动画/运动/红石/朝向、复制往返 wire id 与边界、默认/非法状态；`src/test/java/com/yutong/flag/logic/FlagDebugContractTest.java` 共 3 项，直接核对编译器产物的 `ModItems.FLAG_WRENCH` 字段类型与 id、物品 `useOn/use`、界面 `isPauseScreen` 与 `DebugService` 入口签名，防止条件编译/注册类型错配。测试初次因手工解析描述符未走通用签名器误报，校正了测试读取逻辑，不放宽产品断言。

### 回归、成品与验收边界

- 显式 Oracle JDK 17、离线单 worker：`logicTest` **EXIT 0，BUILD SUCCESSFUL in 6s，97 tests found / 97 successful / 0 failed / 0 skipped，0 containers failed**；完整 `build` **EXIT 0，BUILD SUCCESSFUL in 11s，10 tasks 中 6 executed、4 up-to-date，97/97 成功**。日志仅写在 `%TEMP%/yutong-r34-*.log`，不在发布仓库新增临时日志。
- **成品** `build/libs/yutong-flag-1.0.1-alpha-r34.jar`：**299,221 字节 / 176 条目**，SHA-256 `147296A1192216E55482B560FF38932C198510042666D65A4479325563A018AB`。解包核对 `Implementation-Version: 1.0.1-alpha-r34`、modId `yutong_flag`、`mods.toml` 版本与 Forge/MC 依赖、双语资源、新物品模型/贴图、网络与逻辑/界面/调试类入包；旧 r33 和历史 jar 保留，不 clean。之后只更新文档，不重建或改 jar。
- **加载冒烟** `runServer -PsmokeTicks=100` 离线单 worker **EXIT 0，BUILD SUCCESSFUL in 26s，Done (2.699s)**，100 tick 后停服保存 overworld/the_nether/the_end；`run/logs/latest.log` 8,379 字节，`Exception|ERROR` 匹配 0，Java 残留 0。只证明新物品、命令、网络和资源在专用开发服务端可注册/加载/保存，**无玩家实际连接、批处理操作、客户端 OpenGL 界面点击、潜行粘贴、多人同步、非 OP 黑盒拒绝或撤销回归的端到端测试**。
- **未实机验收**：未用真实客户端确认创造页签扳手图标、中英文字或布局、右键取源/普通界面/潜行粘贴、确认与撤销按钮、源模板与图像解码、真实世界方向线复制、跨维/未加载跳过、多人会话隔离或完整权限边界；上述由编译产物契约、纯逻辑单测、源码复核、空服加载和元数据核对支撑到相应范围。使用前备份测试世界与图库，双端同时更新 r34；真实全链路仍需用户实机验证。

## 1.0.1-alpha-r35 简化复制入口并修复批量换图（2026-12-29）

### 截图反馈与原因

- 用户给出 r34 调试面板截图：红框标出“向北复制、向东复制、向南复制、向西复制”，批注“复制逻辑有点绕，方向复制不要了”；另一个红箭头指向“批量换图”，反馈“显示不是正确的PNG图片，输了kaz_01和kaz_01.png都没用”。需求是图上两点都处理，并检查换图，同时简化方向复制。
- r34 的方向复制把“取源模板”和“从准星沿方向新建一整排旗”绑在一起，还牵涉线长、方向预览、等待确认、连线专用撤销和多处文案，用户难以理解。r35 直接删除这一整套方向复制；保留的右键粘贴含义单一，一次潜行右键只新建一面新旗，仍不继承名称/UUID/坐标，原旗与副本独立。
- 换图失败不是 PNG 解码或图库不存在，而是输入路径错配：r34 的输入框提示“已入库图片 ID”，`/flagbatch image` 与面板都把字符串直接交给批处理，仅接受服务器规范哈希；用户照常规填 PNG 源名 `kaz_01` 或 `kaz_01.png`，服务端不调用已有的文件名解析/导入函数，因而找不到目标。`ServerImageLibrary` 原本支持受控源名导入，缺口是批量换图入口没有把源名解析为规范 ID。

### 简化复制与状态调整

- `DebugService` 删除 `CloneRequest`、`CloneCandidate`、方向型预览/确认、线长和待确认计划的方向分支；`Session` 和 `WrenchState` 去掉线长/待确认种类，`WrenchStatePacket` 同步布局相应调整。`/flagbatch` 删除 `clone` 与 `cloneat`，Brigadier 补全不再提供方向与数量。面板移除四方向按钮及“复制按钮从准星目标沿对应方向排布当前连线数量”的说明，`PANEL_H` 缩回 290；批量操作按钮、图像输入、清图、确认、撤销、清源与关闭保留。
- 复制唯一操作是调试扳手（`flag_wrench`）对已加载有效核心右键取源，潜行并对可放置表面右键单次粘贴；直接粘贴和批量操作仍有仅该玩家最近一次的会话内撤销。复制不继承名称或身份；模板范围不变。取消方向排线不等于取消模板捕获或单面粘贴，原有的独立新旗路径与用水放置行为未改。

### 批量换图文件名解析与确认边界

- 新增 `DebugService.previewImage(ServerPlayer, int radius, String requested)`，扳手 `"image"` 动作和 `/flagbatch image` 共用。入口先过共享 OP 权限/限流 `gate`，然后只调用内部的 `stageBatch`，避免 `previewBatch`/`previewImage` 双重计费。空输入或已是规范哈希时作为清图/现有图片；非规范输入经 `ServerImageLibrary.importLocal` 按文件名导入（自动补一次 `.png`，不区分大小写扩展名），验证、规范化、写规范哈希图库并广播图库更新，再用返回的 64 位哈希创建普通待确认批量预览。
- `kaz_01` 与 `kaz_01.png` 都指向管理员/用户放进 `config/yutong_flag/gallery/` 的源文件；已通过 `/flag gallery` 入库的规范哈希仍可直接粘贴。导入不会跳过确认直接改世界：新图入库成功时仅产生预览，仍需点确认或输入确认令牌才应用到目标；若目标、范围、权限或输入随后失效，旧预览正常拒绝。只接受受控 basename，不接受任意路径或 URL；不存在、非法 PNG、过大或图库满按结果拒绝，不改旗帜，也不覆盖已有规范图片。已存在相同规范化哈希时复用图库条目。
- 输入框提示改为“输入 PNG 文件名或图库 ID”，轮换示例 `kaz_01`、`kaz_01.png`；输入框聚焦按 Enter/小键盘 Enter 等同点击“批量换图”。清空输入框不等于清图：“清图”独立按钮保留。非空图片实际应用成功时仍旧自动显示目标，`clearimage`、纯运动和其他属性不改变显隐，完整模板仍按源模板写显隐。
- `ModNetwork.PROTOCOL="17"`，仍注册 15 种包，未增加配置、持久化 NBT、图库格式或命令网络功能。r34 与 r35 状态/动作不互通，请双端同版；世界和已有旗帜不重建。

### 回归、构建与边界

- `FlagBatchRegressionTest` 把 `WrenchState` 构造与断言改为当前 12 字段，更新默认值检查。`FlagDebugContractTest` 检查编译后的 `DebugService.previewImage` 签名、常量池调用 `importLocal` 与 `broadcastGallery`、不存在 `previewClone`/`previewCloneAhead`；新增界面契约检查无 `clone:`、无方向复制翻译键、无线长引用，有图像提示和 `keyPressed`。既有 `StructureAndGalleryTest` 对 `kaz_01`、`kaz_01.png`、大写扩展名及大小写规范化的测试一起通过；双语 JSON 各 `ConvertFrom-Json` 校验成功。
- 显式 Oracle JDK 17、离线单 worker：`logicTest` **EXIT 0，BUILD SUCCESSFUL in 11s，98 tests found / 98 successful / 0 failed / 0 skipped，0 containers failed**；完整 `build` **EXIT 0，BUILD SUCCESSFUL in 12s，10 tasks 中 5 executed、5 up-to-date，98/98 成功**。日志只在 `%TEMP%/yutong-r35-*.log`。
- **成品** `build/libs/yutong-flag-1.0.1-alpha-r35.jar`：**294,262 字节 / 174 条目**，SHA-256 `2C602D21D05DACC61114EC942E58D2ED33668FCF3997C2A3B6061210A9971637`。解包确认 `Implementation-Version: 1.0.1-alpha-r35`、modId `yutong_flag`、`mods.toml` 版本 r35、双语言文件各 1 份、无 r34 方向复制计划类；`javap` 确认 `WrenchScreen.submitImage/keyPressed`、`DebugService.previewImage`，状态包与状态记录不再有旧方向字段。旧 r34 及更早 jar 保留，不 clean。
- **加载冒烟** `runServer -PsmokeTicks=100` 离线单 worker **EXIT 0，BUILD SUCCESSFUL in 33s，Done (3.637s)**，到 100 tick 停服并保存 overworld/the_nether/the_end；`run/logs/latest.log` 8,682 字节，`Exception|ERROR` 匹配 0。只证明成品能在专用开发服加载、运行与保存，没有玩家点击扳手、真实 `kaz_01` 导入后确认改旗、图库广播到客户端或多人范围测试。构建前已存在用户自己的图形 TestClient（PID 44408），全程未操作它；构建/冒烟后仅该用户客户端仍在运行，无 Gradle 残留。
- **未实机验收**：没有真实 OpenGL 客户端重开面板核对裁剪/按钮/Enter 交互，也没有用实际服务器图库做新文件名导入→预览→确认→显示完整链路。需要双端 r35 并备份世界与 `gallery/` 后实测；若源文件非测试用，确认磁盘上的名称和位置，不要把真实任意路径填进受控文件名输入。

## 1.0.1-alpha-r36 图库缩略图弹窗（2026-12-29）

### 需求与设计取舍

- 用户确认 r35 稳定后提出：本地图库与服务器图库不再点击轮换条目，而是打开新窗口，以两行五列缩略图预览，点谁选谁；选中结果显示在核心 GUI 的旗帜预览，批量换图同样通过弹窗预览选取；上传与应用按钮的逻辑不改；每张缩略图必须有明确边界，不能由大图撑满界面。
- 使用客户端模态覆盖层 `ImagePickerOverlay`，不改 Screen 父对象，不增加网络包。核心 UI 点选仅改变本地草稿的预览选择，保留“应用图库图片/上传并应用”的显式提交；上传和提交仍按原逻辑走服务端。批量换图是 OP 服务端预览与确认，因此扳手弹窗只展示服务器图库并写回规范 ID，不自动请求改动，不把本地文件面板当作服务器批量源。

### 纯逻辑与客户端缓存

- `logic/ImagePickerGrid` 固定 `COLUMNS=5`、`ROWS=2`、`PAGE_SIZE=10`、格 `104×93`、间距 `5/6`，`pageCount/clampPage/itemIndex/cellAt/fit` 均为纯 Java。图片按统一比例缩到框内且居中，恰好等比时保留整像素；越界/间隙不命中格子。`logic/FlagGallerySelection.select` 仅对有效草稿与既有规范 ID 设 `previewGallery` 选择，不写服务端；`FlagGuiDraft` 的旧循环方法和 `LocalImageGallery.next` 仅为兼容旧测试保留，界面没有调用。
- `LocalThumbnailCache` 按规范化绝对路径键缓存缩略图，限 64 MiB/64M 像素及最大 192×144，解码/缩放后生成小动态纹理；每帧最多允许一次新解码，坏文件标记后不无限重试。`ClientImageCache` 新增 `local/<sha256(路径)>` 缓存键，不把本地路径伪装成服务器图库 ID；替换同 ID 纹理前释放旧纹理，登出释放本地槽与缓存并清待发队列。服务器缩略图沿用内容寻址校验、分块下载和 5 秒失败重试；新增 250ms 间隔请求队列，每帧最多一条，避免打开十张页面瞬间超过默认服务端读取速率。
- `ImagePickerOverlay` 以固定 568×270 设计面板等比缩放到当前视口，背景独立遮罩，格子含固定 96×66 预览区、逐格背景/边框、悬停蓝框与选中金框。文件名/哈希标签超宽省略，避免图文越出格子。页码、上一页/下一页、关闭与关闭回调均保留；滚轮、左右方向键、Esc/点击外部取消、点击格子按逆变换命中，打开时独占父界面输入和绘制。客户端重新登录/退出清理会话纹理和列表。

### 接入与兼容

- `FlagControlScreen` 本地/服务器图库按钮改开弹窗并显示数量；选本地路径先规范化并仅在会员本地图库中 `select`，再走原有 `readLocalPng`/大小与像素校验/`stageLocalPreview`，坏文件报原错误；选服务器 ID 后只切换预览并丢弃暂存本地预览。`applyGallery` 给已打开的服务器弹窗刷新列表；原“应用图库图片、上传并应用、清除图片/外观、移出本地图库”未改。
- `WrenchScreen` 记住最新 `GallerySyncPacket` 列表，在图像框旁提供弹窗按钮；选择只把规范 ID 填入输入框并聚焦，不提交。点击批量换图或聚焦输入框按 Enter 仍走 `DebugService.previewImage`，文件名/ID 可解析入库但须确认才应用。打开扳手先发图库再发调试状态，避免列表为空；登出清输入态图库。
- 协议保持 `17`、15 种包，19 项配置、图库/核心/实体持久化不变。双端同时更新 r36，不兼容 r34（16）及更早协议；r35 与 r36 线协议相同，但新界面需客户端更新才可见。未改上传、应用、服务端图库权限或批量确认规则。

### 验证、成品与未实机边界

- 新增 `ImagePickerGridTest`、`FlagGallerySelectionTest` 并扩展 `FlagDebugContractTest`，检查两行五列页覆盖、命中/间隙、等比限界与极大极小图尺寸、选择只预览不改名不改草稿、弹窗/图库接线。首次 fit 单测出现浮点缩放少 1 像素，已改整数限制边计算；最终 `logicTest` EXIT 0，**BUILD SUCCESSFUL in 7s，104 tests found / 104 successful / 0 failed / 0 skipped，0 containers failed**。语言 JSON 可解析，新增键用于弹窗标题/空态/翻页/关闭/加载中/不可预览与扳手图库按钮。
- 完整 `build` EXIT 0，**BUILD SUCCESSFUL in 10s，104/104 成功**。成品 `build/libs/yutong-flag-1.0.1-alpha-r36.jar`：**315,048 字节 / 185 条目**，SHA-256 `FC4A61434A9CA407245CEBF09553CFA7E04A28BE2B94DCF154FB00C99649F74D`；JAR 包含 ImagePickerGrid、FlagGallerySelection、ImagePickerOverlay、LocalThumbnailCache 及双语资源，无旧 CloneRequest/CloneCandidate 类。旧 r35 及更早 jar 保留，不 clean。日志位于 `%TEMP%/yutong-r36-*.log`，不写入项目。
- 专用空服 `runServer -PsmokeTicks=100` EXIT 0，**BUILD SUCCESSFUL in 25s，Done (2.286s)**，100 tick 自动停服并保存三个维度；`run/logs/latest.log` 8,399 字节，`Exception|ERROR` 0。只证明打包后的模组能在专用空服加载/运行/保存，无真实 OpenGL 客户端、鼠标点选、缩略图像素、上传或批量改旗端到端验收；请双端 r36 后先备份测试世界与图库再复测。

## 1.0.1-alpha-r37 批处理确认命令点击填入（2026-12-30）

### 需求与边界

- 用户反馈 r36 测试无误，已在 `src` 更新两张物品材质：`flag_wrench.png` 与 `tab_icon.png`，并要求批处理弹出的确认命令可点击自动填入命令栏，但仍由玩家按 Enter 确认，类似原版结构定位结果的坐标点击行为。源码中的两张 PNG 已读取解码与哈希核对，提交时一并保留，不改模型引用或原始文件。
- 目标是降低手动输入容易出错的令牌成本，不增加自动执行、新确认路径或服务端信任。点击只是原版聊天命令建议填入；只有玩家按 Enter 才发送，仍由服务端 OP 检查、最新令牌与有效期、范围/目标集合及状态检查决定是否执行。

### 纯模型与客户端/服务端反馈

- `logic/FlagBatchPrompt` 固定 `PREVIEW_KEY=debug.yutong_flag.preview_batch`、`SUFFIX_KEY=debug.yutong_flag.preview_suffix`、`CLICK_HINT_KEY=debug.yutong_flag.preview_click_hint`、`COMMAND_PREFIX="/flagbatch confirm "`，`confirmCommand` 去空白并在空令牌时返回空串，`isPreviewNotice` 只识别预览通知键。GUI 仍可显示完整 `/flagbatch confirm <令牌>`，令牌由服务端现成待确认记录提供。
- `DebugService.feedback` 在预览通知且有令牌时使用 `Component.literal(confirmCommand(token))`，样式为 `Style.EMPTY.withClickEvent(new ClickEvent(Action.SUGGEST_COMMAND, command)).withHoverEvent(new HoverEvent(SHOW_TEXT, 点击填入说明)).withUnderlined(true)`；前后中文/英文本地化文本分别使用 `preview_batch` 与 `preview_suffix`。`tell` 发同一组件；确认按钮调用原确认逻辑，没有将客户端事件连接确认方法。
- `WrenchScreen.feedback` 对预览通知同样组合本地化前后缀与 `FlagBatchPrompt.confirmCommand(state.pendingToken())`；不改变布局、按钮、输入框或确认流程。悬停提示中文“点击填入命令栏，按 Enter 确认”，英文“Click to fill the command bar, then press Enter to confirm”。语言包各 187 键，原有手动命令与其他通知保留。

### 兼容、材质与验证

- 无新增网络包、字段或配置；`PROTOCOL="17"`、15 种包、19 项配置、图库与 NBT/实体持久化延续 r36。仍建议双端 r37，不与 r34（16）或更早协议混用。
- 用户材质：`textures/item/flag_wrench.png` 为 16×16 RGBA、233 字节，SHA-256 `4FFF5C0276EE511F3319EE87150A0C80B208CF9C9ECA995B96EF7FF7ECFF40B7`；`textures/item/tab_icon.png` 为 32×32 RGBA、1,035 字节，SHA-256 `D20BAAB08B997AD600D8C5099B7CA1692797AC62B0705E6A029A1D9BD9F529A0`。JAR 内字节与源码最终文件逐一相同，模型仍指向这两张 item 纹理；旧 r36 及更早成品保留，不 clean。
- `FlagBatchPromptTest` 三项覆盖精确确认命令、空串/修剪、预览键识别；`FlagDebugContractTest` 增补检查 `confirmationCommand`、原版 `SUGGEST_COMMAND`/点击与悬停调用/提示键，明确没有 `RUN_COMMAND`，并核对扳手界面引用共用提示模型。显式 JDK 17、离线单 worker 的 `logicTest` 与完整 `build` 退出 0，**108 found / 108 successful / 0 failed / 0 skipped**，构建耗时分别约 10s 与 9s；日志在 `%TEMP%/yutong-r37-*.log`。按小改动规则未运行服务端冒烟。
- 成品 `build/libs/yutong-flag-1.0.1-alpha-r37.jar`：**316,952 字节 / 186 条目**，SHA-256 `8DFE0F3906DAE7C4C36058A4CB0A4D4289C8ED4A2A0D27E50840FD9D167B4392`；MANIFEST 与 `mods.toml` 标识 `1.0.1-alpha-r37`，modId `yutong_flag`。**未实机验收**点击填入后的输入框内容、下划线/悬停文字、实际按 Enter 与确认成功、过期或错误令牌、不同 GUI 尺度与多人交互；自动测试不能替代真实客户端点击，请双端 r37 并备份后复测。

## 1.0.1-alpha-r38 确认命令配色、复制举升高度与默认显隐配置（2026-12-30）

### 需求

- 用户确认 r37 可测试无误后提出三项调整：批处理预览中可点击的确认命令部分染成截图标示的天蓝色；调试扳手取源并粘贴旗帜时复制旗帜实体当前高度，例如已上升 10 格的源旗，新复制的旗也应停在其自身底部上方 10 格，而不是回到底部；新增配置选项决定旗帜初始显示/隐藏，默认隐藏。

### 天蓝色确认命令

- `DebugService.confirmationCommand` 继续用原版 `ClickEvent.Action.SUGGEST_COMMAND` 与悬停提示；样式末尾增加 `withColor(ChatFormatting.AQUA)`，只有 `/flagbatch confirm <令牌>` 文字为天蓝色，仍带下划线和点击填命令栏行为，不引用 `RUN_COMMAND`，不调用确认方法。
- `DebugService.feedback` 的聊天预览和 `WrenchScreen.feedback` 的面板预览共用这一构建路径；前后中英文提示仍保持普通颜色。发到聊天栏后仍必须由玩家按 Enter 发送，原确认按钮、OP 校验、最新令牌、两分钟有效期与目标校验保持。

### 复制当前相对举升高度

- `FlagMotionState.relativeHeight(double height, double defaultY)` 计算源实体当前 `getY() - getDefaultY()`；默认高度是每面旗创建时的核心底上方 2 格，不会因移动作业写回。因此已上升 10 格的旗当前相对举升为 10；移动中使用当时实体位置，不依赖尚未完成的剩余时长。
- `DebugService.Session.sourceOffsetY` 是服务端当前登录内存中的取源数据：`pickSource` 和按名取源从已加载有效核心的当前绑定实体捕捉偏移；清除源/预览归零，退出登录或停服清会话。它不是新增 NBT、包字段、`WrenchState` 字段或模板组件；`/flagbatch` 的模板批处理与范围动作不改变目标当前高度。
- `FlagMotionState.settledAtOffset(double baseY, double offset)` 返回有限、静止的运动快照：`y=baseY+offset`、`targetY=y`、`speed=0`、`ticksRemaining=0`、`moving=false`、`defaultY=baseY`；辅助函数拒绝非有限输入和双重溢出，负偏移也按相对位置处理。
- `DebugService.pasteDirect` 在创建新核心、目录与独立实体后，用 `restoreMotionState(settledAtOffset(newEntityY, sourceOffsetY))` 恢复静止快照。目标方块为新底部高度，新旗停在新底部上方源旗当前相对高度。新旗保持独立 UUID/自动名称/模板属性，不启动旧速度或剩余时长，原运动输入（`FlagConsoleInputs`）可沿用但当前未运行；手动停止保持，复位会回到新旗自身 `defaultY`。撤销直接粘贴仍只移除这次新记录匹配的旗及其绑定实体。没有新增同步字段或包。

### 默认显隐配置

- `FlagConfig` 新增 `DEFAULT_FLAG_VISIBLE = B.comment(中文说明).define("defaultFlagVisible", false)`，字段类型为 `ForgeConfigSpec.BooleanValue`，getter 为 `defaultFlagVisible()`；服务端配置权威。配置总数由 19 增至 20，说明为中文。
- `FlagRecord.load` 读取 `visible` 布尔键：有键就保留保存值（包含显式 `true`/`false`），缺失才以 `FlagConfig.defaultFlagVisible()` 初始化；缺字段的旧 r32 数据与完全不存在的旧档因此按配置默认，默认仍隐藏。`FlagService.ensureCore` 新建记录的初始 `visible` 也取该项；已有记录继续保存原始值，修改配置不会强制翻转已有旗。显式应用非空图片自动显示、手动显示/隐藏及其它批处理写显隐的规则不变。

### 回归、构建与边界

- 新增 `FlagMotionStateTest` 覆盖默认高度/举升/下降/浮点细节、静止快照各字段、负偏移、非法数值/溢出拒绝、`FlagDebugContractTest` 扩展至 AQUA、`withColor`、`sourceOffsetY`、`relativeHeight`/`settledAtOffset`/`restoreMotionState`、配置字段与两处读取接线。`logicTest` 与完整 `build` 均退出 0，共 **113 tests found / 113 successful / 0 failed / 0 skipped**；构建 10s。日志在 `%TEMP%/yutong-r38-logictest.log` 与 `%TEMP%/yutong-r38-build.log`。
- 成品 `build/libs/yutong-flag-1.0.1-alpha-r38.jar`：**317,976 字节 / 186 条目**，SHA-256 `47AABF3F2764F185DB8D2C4093C1115BBC03DF242499D20C2217D7041E59AA2C`；MANIFEST 与 `mods.toml` 均为 `1.0.1-alpha-r38`，modId `yutong_flag`；`javap` 核对 `DEFAULT_FLAG_VISIBLE` 为 `ForgeConfigSpec$BooleanValue`、getter 与 `Session.sourceOffsetY` 入包。旧 r37 与更早 jar 保留，未 clean。
- **未运行真实客户端或服务端实机验收**：天蓝色、悬停、点击填入与 Enter、复制后实际渲染高度/复位/撤销/保存重载、配置生成与旧档缺字段行为、不同配置下新旧旗显隐边界均需游戏内复测。本次也未重新执行 `runServer` 冒烟；自动测试和静态成品核对不代表这些端到端路径已通过。双端建议同时使用 r38，升级前备份世界与 `config/yutong_flag/`。
