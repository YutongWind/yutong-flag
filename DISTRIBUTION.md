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
| 当前版本 | `1.0.0-release-r33` |

## 简介

一个新颖的旗帜功能扩展模组，快丢掉原版的旗帜吧~

## 详细介绍

雨桐的旗帜把只能静态装饰的旗帜，变成一面真正能升起、能展开、能用自己的图片表达风格的旗。

**1.0.0-beta-r30 的原版渲染分支从 r21 分出。** 它保留 r23 的核心独立系统与单面旗布修复，以及 r24 的底座联动红石输入；不包含 r22 引入并延续至 r29 的自定义远距旗面绘制、跨维度补画、渲染距离与 LOD，也不加入性能诊断探针。旗面只通过原版实体追踪交给实体渲染器，接受原版距离和视锥判断，不重写相机投影或雾，也不为远处旗面强制加载区块。

**1.0.0-beta-r31 修复 r30 旗面不显示的问题。** r30 为避免重复旗面，在渲染前检查客户端可见的绑定坐标，但当时坐标只保存在服务端字段和存档 NBT 中，客户端读到空绑定后跳过了旗布和阴影。r31 改用原版实体的 `OPTIONAL_BLOCK_POS` 同步数据下发核心坐标，保留唯一旗面去重；不删除现有的旗、不要求重新放置核心，也不需要重建世界。请同时更新客户端与服务端到 r31。

**1.0.0-beta-r32 补回移动旗面的连续匀速显示。** 多人游戏的位置包按固定精度量化，慢速时原版还会暂缓发送尚未达到阈值的微小位移；即使服务端每 tick 走的是相同距离，只跟随这些位置包的布面也会走一下、停一下，距离和时长不能整除时更明显。r32 使用实体已经同步的动画版本、起点、终点与总时长，在客户端以当前高度和单调时钟逐帧等速采样，直到到达、停止、复位或新目标到来；中途加入会扣除已走过的时长。服务端权威位置与落点、原版实体追踪、单旗唯一所有者、柔波、外观和红石均不变，没有额外逐帧发包。连续采样只作用于布面，原版阴影仍按原版实体位置绘制。请把客户端和服务端都更新到 r32；协议号仍为 `14`，但 r31 客户端没有新的采样显示，不会自动获得这次修复。

**1.0.0-release-r33 新增旗帜显示控制，并收紧核心操作边界。** 旗帜放下、从旧档恢复或读取到未保存显示状态的旧 r32 数据时默认隐藏：绑定实体仍保留，位置、移动、红石和图片处理继续运行，但客户端直接跳过布面绘制和阴影调度，不留下只有影子没有旗面的残影。主控制台显示“显示中”或“已隐藏”，普通玩家可点“显示旗帜 / 隐藏旗帜”；姿态、镜像、波幅、移动、重置、改名、红石和清图不会擅自改变显隐。只有手动显示，或显式应用非空图片并成功后，才自动显示旗帜。主界面打开时单人游戏不再暂停集成服务端。此版还统一了准星本地操作的 OP 校验，修正按名称操作查错目录的问题，并确保上传图片在校验、授权、姿态写入及最终落盘成功后才进入图库并显示；失败的姿态或上传不留下半成品。网络协议升为 `15`，客户端与服务端必须同时更新到 r33，不与 r32（`14`）或更早版本混用；19 项配置及其默认值不变，仍不包含自定义远距通道、渲染距离/LOD 或性能探针。

最终官方发布标识为 `1.0.0-release-r33`，成品文件名 `yutong-flag-1.0.0-release-r33.jar`。同内容的早期交付标识 `1.0.0-beta-r33`（hotfix）已由 release 标识定稿；历史 beta 包与标签只保留用于追溯，新安装请使用 release 包。这次改名不改变功能、协议 `15`、19 项配置或存档格式。

现在放下“旗帜核心”就会自动建立系统并生成旗面，不再需要下界之星或激活仪式。底座、普通杆身和顶饰都是纯装饰，可以随意摆放、缺省或拆除，不参与激活、维持、红石或清理；系统只认核心及其独立绑定的旗面。放下或加载核心时自动恢复已有记录并确保只保留一面旗布和一套阴影，重复的绑定视觉会被清理。拆掉核心会结束系统、停止并移除旗面、释放名称和路由并清理规则，装饰块的拆装不会影响系统。

每面旗都有自己的控制台。右键核心本身，就能设置透明 PNG 图片、位置、等比缩放、旋转、镜像和四档飘扬幅度，也可以让旗面沿旗杆匀速升降、停止或复位。旗布一侧固定在杆上，柔波从杆侧向自由端展开；透明区域采用 alpha 裁切实体绘制，并保留普通实体投影，具体阴影表现仍由客户端与光影实现决定。

你还可以一次选择多张本地 PNG，加入本次客户端会话的本地图库并在游戏内预览、轮换或移出条目；本地列表不复制文件或擅自上传。只有点击“上传并应用”才会把图片分块发给服务端，并同时提交当时草稿里的姿态、镜像与飘扬幅度。服务端共享图库有自己的列表，管理员也可以把图片放入服务端目录导入。若图片请求暂时未完成，客户端会保留重试机会；重新登录会清除上一会话待处理的请求。远程控制盘需直接对着核心 Shift＋右键绑定，或按有效名称绑定，再持盘使用即可打开同一套控制台。核心改名后绑定仍跟随，旧核心被拆后不会误控同坐标的新系统。

红石自动化也按核心管理。核心读取自身六邻的普通/直接信号；当且仅当底座紧贴核心正下方时，底座还贡献自身六邻及正下方朝上的信号。两处各取最大后合并为一份，只做一次边沿判定；杆身和顶饰即使通电也不会参与。上升沿与下降沿可分别设为无动作、向上、向下或停止，并设置移动距离与时长；持续供电不会反复触发。服务端配置仍为 19 项中文说明，本分支没有新增渲染距离、性能探针或其他配置项。

## English listing

**Name:** Yutong's Flag<br>
**Mod ID / namespace:** `yutong_flag`<br>
**Author:** YuTong_wind<br>
**Tagline:** A fresh, animated take on Minecraft banners. Put down the vanilla banners!

**About:** Yutong's Flag turns decoration into a living centerpiece. Version 1.0.0-release-r33 adds flag visibility control on the vanilla-rendering branch forked from r21, retaining r32's continuous movement display. The cloth and shadow of every new flag and every existing r32 flag start hidden after upgrading, while the bound entity, server ticks, movement, redstone, and artwork processing remain active. The main console reports Shown or Hidden; ordinary players can press Show flag or Hide flag. Pose, mirroring, wind, movement, reset, rename, redstone, and clearing artwork never change visibility by themselves. A flag is revealed only by an explicit Show or by an explicit successful application of non-empty artwork. The main console no longer pauses an integrated server in single-player. This release also applies the OP check consistently to local crosshair commands, fixes named operations that consulted the wrong directory, and commits uploaded artwork to the gallery only after validation, authorization, pose persistence, and final storage succeed, so failed uploads or pose changes leave no partial gallery entry. Existing flags do not need to be rebuilt. Update both client and server to r33: protocol 15 changes the snapshot, style flag, action ids, and synchronized entity visibility, and is incompatible with r32 (protocol 14), r31, older releases, and the distant-rendering branch. Placing a Flag Core creates its flag system immediately with the cloth hidden by default:  no Nether Star, activation ritual, or surrounding tower is needed. The base, ordinary pole extensions, and finial are optional decorations that never activate, sustain, power, or clean up the system. Loading a core restores its existing record and keeps one cloth and shadow; breaking the core ends its system, stops and removes its bound cloth, releases its name and route, and clears its rules. Customize each flag with transparent PNG artwork, offsets, uniform scale, rotation, mirroring, and four wind strengths, then move it smoothly up or down. The console scales to fit smaller logical resolutions; the alpha-cutout cloth uses normal entity rendering and shadowing, with shader-pack appearance determined by the pack. Pick multiple local PNGs for a separate session-only gallery, preview and cycle them, and upload only when you press Upload & Apply. Only a fully validated, authorized, persisted upload reveals the flag and commits the image together with the captured pose; a failed upload leaves the gallery and active flag unchanged. A remote panel binds directly to a core by Shift-right-click or by an existing name and opens the same committed state. Each core has independent rising- and falling-edge redstone rules. It reads its own six neighboring faces; only a base directly underneath contributes its six neighbors and the upward signal from below itself. The two sources are reduced to their maxima and merged into one signal with one edge detector. Ordinary pole extensions and the finial never participate, even when powered. The 19 configuration keys and defaults, gallery format, and existing core NBT fields are retained; the optional visibility value written to core records defaults to hidden when absent, without discarding appearance, motion, or rules. This branch excludes the custom distant-render pass, distance/LOD features, and diagnostic probes from the later rendering line. The server still exposes the same 19 Chinese-commented configuration entries.

## 游戏内与元数据

- Forge 模组显示名：`Yutong's Flag`（Forge 1.20.1 的 `mods.toml` 显示名字段不随客户端语言切换；中文客户端中，模组控制台标题、独立创造物品栏名称与相关界面显示“雨桐的旗帜”，英文客户端显示 `Yutong's Flag`）。
- 控制台标题：中文“雨桐的旗帜 · 控制台”，英文 `Yutong's Flag · Control Console`。
- 独立创造物品栏：中文“雨桐的旗帜”，英文 `Yutong's Flag`。
- `modId` 与全部资源命名空间保持 `yutong_flag`；当前发布文件名 `yutong-flag-1.0.0-release-r33.jar`，不是模组 ID。r33 网络协议为 `15`（沿用 r31 的 13 种数据包，不注册远距或渲染设置包）；状态快照增加显示状态，样式包增加是否应用图片的标志，动作枚举增加显示/隐藏，实体同步数据增加显示状态，因此须双端同时更新到 r33，不能与 r32（`14`）、r31 或更早版本混用。19 项配置键及默认值、图库格式和原有核心 NBT 字段沿用；核心记录新增可选显示状态，缺失或旧 r32 记录默认为隐藏，不丢失原有外观、运动和规则。仍不包含渲染配置、探针或自动上传遥测。
- 作者署名、邮箱与简介用于发布资料；Forge 元数据包含作者 `YuTong_wind`、英文简介，以及 `displayURL="https://github.com/YutongWind/yutong-flag"` 和 `issueTrackerURL="https://github.com/YutongWind/yutong-flag/issues"`。游戏内模组列表的项目页面与问题反馈入口分别打开仓库主页和 Issues 页面，不包含自动更新检查或后台上传。
- 授权以 [LICENSE](LICENSE) 全文为准，不使用 MIT 或其它开源许可。
