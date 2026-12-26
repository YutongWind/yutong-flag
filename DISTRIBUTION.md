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
| GitHub 地址 | |
| 许可 | [个人使用许可 1.0](LICENSE)（仅限个人、非商业使用；修改与服务器部署须获授权） |
| 适用环境 | Minecraft Java Edition 1.20.1 · Forge 47.4.0 及以上 |
| 当前版本 | `0.1.0-r13` |

## 简介

一个新颖的旗帜功能扩展模组，快丢掉原版的旗帜吧~

## 详细介绍

雨桐的旗帜把原版只能贴墙、做装饰的旗帜，变成了一面真正能升起、能展开、能用自己的图片表达风格的旗。

它提供四段独立的旗杆部件：底座、带绞盘的特殊杆身、可自由叠加的加高杆和顶饰。把它们按顺序搭成一座完整的旗塔，再用手里的下界之星点亮绞盘，旗面就会从杆上展开并自动绑定到这座旗杆。旗杆还可以加高，让同一面旗在更高的天空下飘起来。

每面旗都有自己的控制台。右键已激活的绞盘，就能在界面里设置图片、位置、缩放、方向和翻转，也可以让旗面沿旗杆匀速升起、停在任意高度或一键回到默认位置。旗面不只是换一张画：它像一片真正悬挂在风中的布，紧贴杆的一侧被牢牢固定，柔和起伏从杆边一路传向自由端。飘扬的强弱有四档可选，从完全静止到迎风起伏，让画面保留安静或动感。

你还可以从本地选择一张 PNG，在游戏里直接上传并应用到旗面。最高端的保存会保留透明通道，用柔和或镂空的图案装饰你的基地；管理员也能把图片放进服务端图库，供服务器里的其他旗帜选用。控制台会记住你还未提交的输入和选图位置；拆掉旗杆时，对应的旗面与名称也会被妥善清理。

每一座旗塔都有自己独立的旗帜数据和红石规则。你可以在控制台里配置红石上升沿、下降沿分别触发向上、向下、停止或无动作，移动距离与时长也可各自设置；底座、核心、加高杆和顶饰任一处接入信号都有效。新增的远程控制盘可以绑定一座旗塔：对已激活塔体的任意部件 Shift+右键，或在界面里填写名称即可绑定，之后拿着它右键就能打开同一套控制台、查看图库与控制红石。想给旗塔换个名字，也不必离开主界面：点击系统名旁的“改名”即可。

从安静的单人宅邸到有同伴共享的服务器，希望这面会呼吸的旗帜，让你的建筑多一阵自己的风。

## English listing

**Name:** Yutong's Flag<br>
**Mod ID / namespace:** `yutong_flag`<br>
**Author:** YuTong_wind<br>
**Tagline:** A fresh, animated take on Minecraft banners. Put down the vanilla banners!

**About:** Yutong's Flag turns decoration into a living centerpiece. Build a flagpole from a base, a winch section, stackable shaft extensions and a finial, then activate the winch with a Nether Star to raise a flag of your own. Open the in-game console to apply a PNG, tune its offset, rotation, scale, mirroring and flutter strength, and move the flag smoothly up or down the pole. The fabric billows in a soft wave from its fixed hoist edge to the free edge, with four selectable flutter levels. Transparent PNG artwork is supported, and each core keeps its own flag data and redstone rules. Configure rising- and falling-edge actions for redstone power at any tower section, carry the bound remote control panel for the same console at any distance, and rename a system without leaving its main screen.

## 游戏内与元数据

- Forge 模组显示名：`Yutong's Flag`（Forge 1.20.1 的 `mods.toml` 显示名字段不随客户端语言切换；中文客户端中，模组控制台标题、独立创造物品栏名称与相关界面显示“雨桐的旗帜”，英文客户端显示 `Yutong's Flag`）。
- 控制台标题：中文“雨桐的旗帜 · 控制台”，英文 `Yutong's Flag · Control Console`。
- 独立创造物品栏：中文“雨桐的旗帜”，英文 `Yutong's Flag`。
- `modId` 与全部资源命名空间保持 `yutong_flag`；发布文件名 `yutong-flag-0.1.0-r13.jar` 是归档名，不是模组 ID。
- 作者署名、邮箱与简介用于发布资料；Forge 元数据包含作者 `YuTong_wind` 与英文简介。GitHub 地址暂未填写，补充后再更新发布页及元数据。
- 授权以 [LICENSE](LICENSE) 全文为准，不使用 MIT 或其它开源许可。
