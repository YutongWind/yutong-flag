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
| 当前版本 | `0.1.0-r22` |

## 简介

一个新颖的旗帜功能扩展模组，快丢掉原版的旗帜吧~

## 详细介绍

雨桐的旗帜把原版只能贴墙、做装饰的旗帜，变成了一面真正能升起、能展开、能用自己的图片表达风格的旗。

它提供四段独立的旗杆部件：底座、带绞盘的特殊杆身、可自由叠加的加高杆和顶饰。把它们按顺序搭成一座完整的旗塔，再用手里的下界之星点亮绞盘，旗面就会从杆上展开并自动绑定到这座旗杆。旗杆还可以加高，让同一面旗在更高的天空下飘起来。

每面旗都有自己的控制台。右键已激活的绞盘，就能在界面里设置图片、位置、缩放、方向和翻转，也可以让旗面沿旗杆匀速升起、停在任意高度或一键回到默认位置。旗面不只是换一张画：它像一片真正悬挂在风中的布，紧贴杆的一侧被牢牢固定，柔和起伏从杆边一路传向自由端。飘扬的强弱有四档可选，从完全静止到迎风起伏，让画面保留安静或动感。

你还可以像使用系统文件管理器一样，一次选择多张本地 PNG，加入本次客户端会话的本地图库并在游戏里预览、轮换或移出条目；本地列表不会复制文件或擅自上传。只有点击“上传并应用”才会把选中的原图分块发送给服务端，并同时提交当时草稿里的完整姿态、镜像与飘扬幅度，成功后在核心控制台和绑定的控制盘上一起生效。规范化保存会保留透明通道，用柔和或镂空的图案装饰你的基地；服务端共享图库有自己的列表，供服务器里的其他旗帜选用，管理员也可以把图片放入服务端目录导入。控制台会记住你还未提交的输入，拆掉旗杆时对应的旗面与名称也会被妥善清理。Windows 上使用资源管理器式多文件选择器，其他平台使用相应的原生或备用多选窗口；控制台会随较小的显示逻辑分辨率整体适配，透明镂空的旗面以非透明裁切实体参与渲染和投影，让它在光影中也像一面真正悬在空中的布。

从 r22 开始，旗帜的远距离可见性也更进一步：除了近处原本的实体渲染，旗面还有一条像铁路轨道实体那样的独立世界空间绘制通道。只要所在区块已加载，即使距离已经超出普通实体的追踪范围、默认雾距或 Vanilla 的远裁剪面，依然能远远望见旗布、它当前的姿态和随风起伏。服务器只同步很小的公开显示描述，不逐帧传输模型，也不强迫加载远处区块；旗杆和底座仍是普通方块，未加载的地方不会凭空生成旗塔。走近后由实体通道接管渲染，不重复画出两层旗面，也不会改变原有的升起、红石、上传与权限规则。

每一座旗塔都有自己独立的旗帜数据和红石规则。你可以在控制台里配置红石上升沿、下降沿分别触发向上、向下、停止或无动作，移动距离与时长也可各自设置；底座、核心、加高杆和顶饰任一处接入信号都有效，底座正下方紧贴的红石线或电源也能单独驱动。远程控制盘可以绑定一座旗塔：对已激活塔体的任意部件 Shift+右键，或在界面里填写名称即可绑定，之后拿着它右键就能打开同一套控制台、查看图库与控制红石。核心与绑定控制盘显示同一系统的已提交数据，任一边成功提交后会同步到另一边及其他查看者。想给旗塔换个名字，也不必离开主界面：点击系统名旁的“改名”即可。服务端配置文件的 19 项说明也已中文化，方便按说明调整移动、权限、图片和飘扬幅度等限制。

从安静的单人宅邸到有同伴共享的服务器，希望这面会呼吸的旗帜，让你的建筑多一阵自己的风。

## English listing

**Name:** Yutong's Flag<br>
**Mod ID / namespace:** `yutong_flag`<br>
**Author:** YuTong_wind<br>
**Tagline:** A fresh, animated take on Minecraft banners. Put down the vanilla banners!

**About:** Yutong's Flag turns decoration into a living centerpiece. Build a flagpole from a base, a winch section, stackable shaft extensions and a finial, then activate the winch with a Nether Star to raise a flag of your own. Open the in-game console to choose multiple local PNG files through a standard multi-select file dialog, preview and cycle them in a separate session-only local gallery, and upload only when you press Upload & Apply. Tune the image's offset, rotation, scale, mirroring and flutter strength, and move the flag smoothly up or down the pole. The fabric billows in a soft wave from its fixed hoist edge to the free edge, with four selectable flutter levels. A successful upload commits the captured appearance together with the image, and the core console and a bound control panel show the same committed state. The console scales to fit smaller logical resolutions, and the alpha-cutout flag surface renders as a non-translucent entity so supported shaders can cast its shadow. Each core keeps its own flag data and redstone rules, and administrators can keep a separate shared server gallery. Configure rising- and falling-edge actions for redstone power at any tower section, including directly below the base, and rename a system without leaving its main screen. In r22, flags in loaded chunks also gain a dedicated world-space cloth pass inspired by MTR's rail rendering: their fabric, pose, motion and wind animation can be seen far beyond normal entity tracking distance, default fog, or the vanilla far clip plane. Nearby tracked flags keep their original entity rendering, and distant cloth rendering never force-loads chunks.

## 游戏内与元数据

- Forge 模组显示名：`Yutong's Flag`（Forge 1.20.1 的 `mods.toml` 显示名字段不随客户端语言切换；中文客户端中，模组控制台标题、独立创造物品栏名称与相关界面显示“雨桐的旗帜”，英文客户端显示 `Yutong's Flag`）。
- 控制台标题：中文“雨桐的旗帜 · 控制台”，英文 `Yutong's Flag · Control Console`。
- 独立创造物品栏：中文“雨桐的旗帜”，英文 `Yutong's Flag`。
- `modId` 与全部资源命名空间保持 `yutong_flag`；发布文件名 `yutong-flag-0.1.0-r22.jar` 是归档名，不是模组 ID。r22 网络协议升为 `10`，客户端与服务端必须同时使用 r22 或同协议版本；配置键、默认值与操作权限不变。远距通道显示的是已加载区块中的旗布，杆体与底座仍受方块视距影响，不强制加载区块。
- 作者署名、邮箱与简介用于发布资料；Forge 元数据包含作者 `YuTong_wind`、英文简介，以及 `displayURL="https://github.com/YutongWind/yutong-flag"` 和 `issueTrackerURL="https://github.com/YutongWind/yutong-flag/issues"`。游戏内模组列表的项目页面与问题反馈入口分别打开仓库主页和 Issues 页面，不包含自动更新检查或后台上传。
- 授权以 [LICENSE](LICENSE) 全文为准，不使用 MIT 或其它开源许可。
