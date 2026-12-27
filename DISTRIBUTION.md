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
| 当前版本 | `0.1.0-r29` |

## 简介

一个新颖的旗帜功能扩展模组，快丢掉原版的旗帜吧~

## 详细介绍

雨桐的旗帜把原版只能贴墙、做装饰的旗帜，变成了一面真正能升起、能展开、能用自己的图片表达风格的旗。

从 r23 起，旗帜系统只属于**旗帜核心**（物品注册名沿用 `flag_pole_special`）。只需放下核心，系统就立即建立并生成旗面，不再需要四段结构、下界之星或激活步骤。底座、普通杆身和顶饰不再决定系统存亡，可作装饰摆放、更换或拆除；r24 为紧贴核心正下方的底座恢复可选红石输入，不影响其他装饰的独立性。右键核心即可打开控制台，手持远程控制盘对核心 Shift+右键即可绑定。只有拆除核心本身才会清理绑定、旗面、红石规则和图库引用；已保存在核心中的数据连同外观自动恢复，旧存档里只有核心而没有完整塔体的系统也不再因结构被拆而失效。

每面旗都有自己的控制台。右键核心，就能在界面里设置图片、位置、缩放、方向和翻转，也可以让旗面沿旗杆匀速升起、停在任意高度或一键回到默认位置。旗面不只是换一张画：它像一片真正悬挂在风中的布，紧贴杆的一侧被牢牢固定，柔和起伏从杆边一路传向自由端。飘扬的强弱有四档可选，从完全静止到迎风起伏，让画面保留安静或动感。

你还可以像使用系统文件管理器一样，一次选择多张本地 PNG，加入本次客户端会话的本地图库并在游戏里预览、轮换或移出条目；本地列表不会复制文件或擅自上传。只有点击“上传并应用”才会把选中的原图分块发送给服务端，并同时提交当时草稿里的完整姿态、镜像与飘扬幅度，成功后在核心控制台和绑定的控制盘上一起生效。规范化保存会保留透明通道，用柔和或镂空的图案装饰你的基地；服务端共享图库有自己的列表，供服务器里的其他旗帜选用，管理员也可以把图片放入服务端目录导入。控制台会记住你还未提交的输入，拆掉核心时对应的旗面与名称也会被妥善清理。Windows 上使用资源管理器式多文件选择器，其他平台使用相应的原生或备用多选窗口；控制台会随较小的显示逻辑分辨率整体适配，透明镂空的旗面以非透明裁切实体参与渲染和投影，让它在光影中也像一面真正悬在空中的布。

从 r22 开始，旗帜支持独立世界空间远距绘制：所在区块已加载且未被普通实体跟踪时，独立远景通道可在配置的半径内补画旗布、当前姿态、运动与随风起伏，越过默认雾距或 Vanilla 远裁剪面。服务器只同步很小的公开显示描述，不强制加载远处区块；核心与装饰仍是普通方块，受方块视距影响。**r23 修复了升旗时近距实体和远距通道各画一面、看起来有两面旗的问题**：服务端在创建、加载、控制和保存时统一清理同一核心的重复旗面；客户端每个核心只选一个实体作为唯一绘制者，并以同一条原版位置插值驱动旗布和阴影，远距通道只补画没有被追踪的旗面。升起、停止和重置时不再出现上下两面旗。

r26 把独立远景绘制的可配置距离上限 `maxRenderDistance` 默认值从 32 格提高到 **72 格**，当时该值只读取各客户端自己的本地配置。超距旗帜不生成和提交旗布、不为其估算远投影、也不触发其纹理请求；半径外的旗帜不会增加远景布面绘制，只有半径内的旗帜才参与补画，近处被原版跟踪的实体继续走正常渲染和阴影。

**r27 修复了联机时服务端设置的距离不生效，并降低了飘扬动画的网格开销。** 现在 `maxRenderDistance` 在联机时以服务端的 `config/yutong_flag/config.toml` 为准：玩家登录时和在线时服务端重载配置后，会把自己的值下发给客户端并覆盖其本地值。服务端设 128、客户端本地仍是 32，实际就按 128 渲染；客户端本地值只在单人游戏或尚未收到服务端设置时回退使用。距离仍按相机到旗面挂点的直线距离计算，包含边界，可设 0～1024，0 关闭独立远景通道。旗帜布面离相机越远，波浪网格越简：20 格内全细节，20～48 格约 1/4 顶点，48～96 格约 1/16，96 格及以上约 1/64；近处规范实体也使用同一距离分级，保留同一旗面贴图、UV、姿态、运动和阴影。重复识别近距旗面时不再为每个候选创建坐标，近处实体也只选一次规范绘制者。服务端仍不逐帧绘制旗网或发送动画包；本次优化没有真实客户端帧率基准，不能保证消除所有光影或显卡造成的卡顿。

**r28 新增默认关闭的联机性能探针，用来分清卡顿发生在哪里。** 在客户端和服务端各自的 `config/yutong_flag/config.toml` 中把 `enablePerformanceProbe` 设为 `true` 并重启，复现卡顿 15～30 秒后恢复 `false`；双方都在本地 `logs/latest.log` 输出记录器标签为 `[yutong-flag-probe/]` 的每约 5 秒摘要。客户端分别记录总帧时与慢帧、本模组远景/近景旗布提交耗时、实际补画/缺图/超距/被普通实体接管的旗数、LOD 档位、图片解码上传及视图包计数；服务端记录 tick 间隔与落后、tick 耗时区间、公开视图发送及图片响应。服务端正常 tick 是 50 ms，因此慢 tick 阈值单列为 60/100/250 ms，不沿用客户端帧阈值。探针只统计并写日志，不改变渲染、动画或同步，不记录玩家名/UUID/坐标。本次完成了服务端冒烟并实际看到摘要；尚未取得装有地平线/Oculus 等模组的真实客户端探针日志，因此仍不把这类卡顿断定为某一方的原因，也不宣称已消除它。

**r29 修复 r28 客户端开启探针后约 5 秒崩溃的问题。** r28 客户端第一行日志能输出，但第二行摘要的 `lod1/2/4/8` 只写了三个 `%d`，四个档位计数与后续参数因此错位，浮点转换最终收到 `Long`，抛出 `IllegalFormatConversionException` 并终止渲染线程。r29 为四个档位保留四个占位符，把两行客户端摘要和服务端摘要的完整格式提取到纯 Java 格式化器，新增三项回归测试逐字段校验实际输出，不再只测试耗时统计。此修复不改变渲染、动画、LOD、距离、同步或命令，协议仍为 `12`，r29 客户端可与 r28 服务端通信；但取证时不要再用 r28 客户端开启探针，建议两端统一 r29。r29 已通过 106 项自动测试和离线完整构建；修复后的真实联机客户端画面与卡顿诊断结果仍待实机复测，不能把“不再因探针日志崩溃”当作“飘扬卡顿已修复”。

每个核心都有自己独立的旗帜数据和红石规则。控制台可分别配置上升沿、下降沿触发向上、向下、停止或无动作，移动距离与时长各自设置。**r24 让核心和直接紧贴其正下方的旗帜底座都能接收红石**：核心采样自身六面的普通/直接信号，底座采样自身六面并额外读取正下方方块朝上的信号，底座下方铺红石线也能供电。两处取最大强度并合并为同一路输入，共用一次零交叉边沿检测：底座先供电能触发规则，随后核心再供电不会重复触发上升沿；两处均无电才回零并允许下一次上升沿。移走正在供电的联动底座会撤销其输入贡献，若核心自身也无电则形成下降沿。杆身、顶饰及其他位置的底座不参与。规则、基线只属于核心，持续通电及非零间强度变化不重复触发，首次放置、读档或重载只记录基线，避免误动作。远程控制盘可对核心 Shift+右键绑定，或在界面填写名称，之后拿着它右键打开同一套控制台。核心与绑定控制盘显示同一系统的已提交数据，任一边成功提交后会同步到另一边及其他查看者；改名仍不改变 UUID 绑定。Forge 生成的配置文件现有 21 项中文说明（自 r17 起保持中文，r25 新增 `maxRenderDistance`，r28 新增 `enablePerformanceProbe`），方便调整移动、权限、图片、飘扬幅度和诊断等选项。

从安静的单人宅邸到有同伴共享的服务器，希望这面会呼吸的旗帜，让你的建筑多一阵自己的风。

## English listing

**Name:** Yutong's Flag<br>
**Mod ID / namespace:** `yutong_flag`<br>
**Author:** YuTong_wind<br>
**Tagline:** A fresh, animated take on Minecraft banners. Put down the vanilla banners!

**About:** Yutong's Flag turns decoration into a living centerpiece. In r23 the Flag Core (`flag_pole_special`) became the entire system: place it alone and the flag appears immediately, with no Nether Star, complete tower or activation step. Bases, shafts and finials no longer create or keep a system alive; only breaking the core clears its binding, cloth, redstone rules and gallery references. r24 lets a flag base directly beneath the core receive redstone as a second input. The base reads its own six faces and the upward signal from below, including redstone dust under the base; the core still reads its own six faces. Their strongest signal is one OR input with one edge detector, so powering the other location while already powered does not retrigger. Shafts, finials and bases elsewhere contribute nothing. Right-click the core for its console, choose multiple local PNG files through a standard multi-select dialog, preview them in a session-only local gallery, and upload only when you press Upload & Apply. Tune offset, rotation, scale, mirroring and flutter strength, and raise or lower the flag smoothly. The fabric billows in a soft wave from its fixed hoist edge, with four selectable flutter levels. The core console and a bound remote control panel share committed state. The r23 renderer has one canonical cloth per core and fixes the two simultaneous flags seen while lifting. The dedicated world-space pass can draw beyond ordinary entity tracking, default fog and the vanilla far plane without force-loading chunks. Its `maxRenderDistance` setting bounds that pass: default 72 blocks, range 0–1024, with 0 disabling the pass. In r27, multiplayer uses the server's value: it is sent on login and broadcast when the server reloads its config, replacing the client's local fallback; local values still apply offline. Wave meshes are also simplified with distance: full detail within 20 blocks, about 1/4 of the vertices at 20–48 blocks, about 1/16 at 48–96, and about 1/64 from 96 onward. Out-of-range flags are not meshed and their textures are not requested; nearby vanilla-tracked flags keep their normal renderer and shadows. No real-client frame-rate benchmark is claimed. Redstone rules have distinct rising and falling edges. Administrators can keep a separate shared server gallery. Client and server must both use protocol 12. r28 adds opt-in client and server performance probes (`enablePerformanceProbe`, default false) that log about every five seconds to the local `logs/latest.log`; they measure rather than alter rendering or synchronization. Client and server r28 are recommended for collecting both sides, with no protocol change from r27. **r29 fixes the r28 client probe:** its second summary omitted the fourth LOD conversion and crashed the render thread with `IllegalFormatConversionException: f != java.lang.Long`. r29 formats all four LOD counters, regression-tests the complete client/server log records, leaves protocol 12 and rendering unchanged, and recommends r29 on both sides. Do not enable the r28 client probe; r29 fixes the logger crash, not the underlying stutter, which still requires real-client measurements.

## 游戏内与元数据

- Forge 模组显示名：`Yutong's Flag`（Forge 1.20.1 的 `mods.toml` 显示名字段不随客户端语言切换；中文客户端中，模组控制台标题、独立创造物品栏名称与相关界面显示“雨桐的旗帜”，英文客户端显示 `Yutong's Flag`）。
- 控制台标题：中文“雨桐的旗帜 · 控制台”，英文 `Yutong's Flag · Control Console`。
- 独立创造物品栏：中文“雨桐的旗帜”，英文 `Yutong's Flag`。
- `modId` 与全部资源命名空间保持 `yutong_flag`；发布文件名 `yutong-flag-0.1.0-r29.jar` 是归档名，不是模组 ID。r27 将网络协议升为 `12`，新增登录与配置重载时的距离设置下发；r28 与 r29 **仍为协议 `12`**，没有新增或修改网络包、NBT、命令、权限、距离或渲染决策。r29 仅修正客户端探针的日志格式并新增格式化回归测试，推荐客户端与服务端统一 r29：r28 客户端开启探针会崩溃，r28/r29 其他线格式相同但不要与协议 11 或更早版本混用。`maxRenderDistance` 默认 72、范围 0～1024、0 关闭独立远景通道，已有文件各自保留原值；联机以服务端值为准，重载会广播新值，离线使用本地值。`enablePerformanceProbe=false` 于 r28 新增，已有配置文件可继续使用，Forge 补入默认项；需要取证时分别修改对应端的本地配置并重启。红石联动只读取世界方块信号，不为底座新增独立存档或配置；旗面及规则仍保存在核心。独立远距通道只绘制生效半径内已加载的有效旗布，核心与装饰仍受方块视距影响，不强制加载区块。
- 作者署名、邮箱与简介用于发布资料；Forge 元数据包含作者 `YuTong_wind`、英文简介，以及 `displayURL="https://github.com/YutongWind/yutong-flag"` 和 `issueTrackerURL="https://github.com/YutongWind/yutong-flag/issues"`。游戏内模组列表的项目页面与问题反馈入口分别打开仓库主页和 Issues 页面，不包含自动更新检查或后台上传。
- 授权以 [LICENSE](LICENSE) 全文为准，不使用 MIT 或其它开源许可。
