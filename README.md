<a id="top-zh"></a>

# Yutong's Flag · 雨桐的旗帜

A Minecraft Forge mod for building, customizing, and automating flags.

一个用于搭建、定制和自动化控制旗帜的 Minecraft Forge 模组。

**中文** · [English](#english)

## 主要功能

- **放下核心就是一面旗**：只需放下“旗帜核心”（`flag_pole_special`）就会生成旗面，不需要下界之星、激活仪式或配套装饰。底座、普通杆身和顶饰是纯装饰，可自由摆放或拆除。
- **PNG 旗面**：支持透明背景，保留原图宽高比；可调整三轴偏移、缩放、绕杆旋转、左右/上下镜像和迎风飘扬幅度。
- **默认显示状态可配置**：服务端配置 `defaultFlagVisible=false` 默认隐藏，新旗和未保存显隐状态的旧记录按配置决定；读取到已保存的“显示中”记录时仍保留其显示状态，修改默认值不会强制隐藏已有旗。旧的 `config.toml` 缺少该项时按隐藏处理，补入默认项后可选择让新建或未记录状态的旗默认显示；在控制台仍可手动“显示旗帜 / 隐藏旗帜”。隐藏不停止核心运行、移动、红石或图片处理，也不删除系统。
- **两套控制入口**：核心控制台与可绑定的远程控制盘共享权威状态，已提交的更改实时同步；未提交的输入保留为各自草稿。
- **平滑升降和红石自动化**：旗面按距离和时间匀速移动，可为上升沿、下降沿分别设定向上、向下或停止。
- **图库改为缩略图点选**：本地会话图库和服务端图库都通过两行五列的有界预览弹窗点选（每页 10 张，支持翻页），固定格框内的缩略图等比居中，不再点击轮换或让大图撑开界面。仍可在 Windows / macOS 通过原生文件对话框一次选择多张 PNG；本地图库与服务端图库分开，本地选图仍可预览和暂存，显式上传或应用后才提交。
- **调试扳手与批量操作（仅 OP）**：创造页签新增“调试扳手”（`flag_wrench`），右键核心取源、潜行右键地面粘贴一面独立新旗；不提供方向复制或连线长度。纯指令 `/flagbatch` 仍可在玩家周围默认 64 格内预览、确认、撤销统一换图、显隐、升降、停止、复位、应用姿态/动画/红石或来源旗的非身份属性。
- **可点击填写的天蓝色确认命令**：批处理的聊天预览中，只有可点击的 `/flagbatch confirm <令牌>` 命令以天蓝色、带下划线显示，提示文字仍为普通颜色。点击只会把它填入聊天命令栏，仍需玩家按 Enter 发送才确认；不会自动执行指令。调试面板中的同一条确认命令也使用相同配色与交互，确认按钮仍有独立点击路径。

## 版本要求

| 项目 | 要求 |
| --- | --- |
| Minecraft | **1.20.1** |
| Forge | **47.4.0**（模组声明支持 `[47,)`） |
| Java | **17** |
| 安装位置 | 客户端与服务端都要安装同一版本 |

当前版本：`1.0.1-alpha-r38`，模组 ID `yutong_flag`，网络协议 `17`。本版包含三项调整。其一，批处理预览中只有可点击的 `/flagbatch confirm <令牌>` 显示为**天蓝色并带下划线**，前后的提示文字保持普通颜色；点击仍只填入命令栏，必须按 Enter 才发送。其二，调试扳手从核心取源后还会记住该旗**当前相对自身底部的举升高度**：潜行右键粘贴的新旗停在同一相对高度，不再回到新旗底部；例如源旗已上升 10 格，新旗也停在新旗初始位置上方 10 格。复制的是当前高度，不复制升降速度、进度或红石；模板的其它属性仍独立，新旗可正常手动复位。其三，服务端配置新增 `defaultFlagVisible`（默认 `false`），决定完全没有显隐记录的旧旗及新建旗的初始显隐；已保存的显隐状态不受该项变更影响。调试扳手及批量确认仍先用预览后确认，原有取源模板和范围批处理不变。网络协议仍为 `17`，仍注册 15 种包；配置增至 20 项，图库与 NBT 字段布局不变。客户端与服务端均应使用 r38，升级前请备份世界和 `config/yutong_flag/`；已有旗帜无需重建。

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

开发细节、测试范围和逐版记录见 [DEVELOPMENT.md](DEVELOPMENT.md)。本 README 描述 `1.0.1-alpha-r38` 源码；如本地构建历史版本，请以对应版本标签的文档为准。

## 快速上手

直接把**旗帜核心**放在地上即可。旗面默认宽 1 格、高 1.5 格，从核心挂点向下悬挂；核心的放置朝向决定旗面展开方向。方块和物品均可从“雨桐的旗帜”创造页签取得。

- **装饰不是系统零件**：旗杆基底（`flag_base`）、普通旗杆杆身（`flag_pole`）和旗杆顶饰（`flag_top`）可以拼成一座塔，也可以任意省略、摆放或拆除；它们不负责激活、维持、红石或清理系统。只有“旗帜核心”及其独立绑定的旗面属于系统。
- **放下即生效**：核心放置、加载或由旧记录恢复时，会自动建立/恢复自己的系统标识和唯一旗面；重复的绑定视觉会被清理，一座核心只绘制一面布和一套阴影。
- **拆除核心**：会结束该核心的系统，停止并移除其绑定旗面，释放名称和路由并清理该核心的规则。之后在同一坐标重新放置的是新系统，不会继承被拆核心的外观或绑定；旧控制盘也不会转而控制新系统。装饰块的拆装不会触发这些操作。
- **先确认显示状态**：服务端配置 `defaultFlagVisible` 默认 `false`。新旗以及没有保存显隐状态的旧 r32 记录按该配置初始化，默认隐藏；在核心控制台点“显示旗帜”（远程控制盘同样可用）可显示布面与阴影，点“隐藏旗帜”可立即隐藏。一旦记录保存了显隐状态，后续修改配置默认值不会把它强制改回；要单独调整已有旗，仍使用控制台的显示/隐藏按钮。

## 指令

所有 `/flag` 指令都需要 OP（默认权限等级 `2`，由 `requiredPermissionLevel` 配置），准星本地目标与按名称操作执行同一权限检查。目标可用准星指向对应旗杆，或用唯一的名称指定；名称不区分英文大小写，允许中文、英文、数字、`_`、`-`，最长 32 个字符。远程名称操作不要求同维度或附近，但目标区块必须已加载，不强制加载区块。移动和多数控制失败时静默返回，不向聊天栏发送模组提示。显示 / 隐藏不依赖 `/flag`，由有普通控制权限的玩家在控制台操作。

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
- **显示状态**：普通 GUI 的显示 / 隐藏是显式操作。移动、停止、重置、姿态、镜像、波幅、改名和红石都不会自动显示或改变隐藏状态；`/flag style`、`/flag wave`、`/flag symmetry` 只改各自的外观字段，不显示旗面。`/flag image <名称> <图片ID\|源名称>` 与 `/flag gallery <源名称> [名称]` 成功应用非空图片后会自动显示；`/flag image <名称> clear` 只清图，不会把隐藏的旗自动显示，已显示且清图的旗仍保持显示中。

## 图形界面与控制盘

右键**旗帜核心本身**打开核心控制台；手持远程控制盘右键（按使用键）打开该盘绑定的控制台。只有直接点中核心时才能绑定或执行核心操作，底座、普通杆身和顶饰不充当控制入口。GUI 中的普通控制不需要 OP，**只有上传新 PNG 到服务端和 `/flag` 指令需要 OP**。非 OP 可选择并预览本地图片，但上传按钮不可用；显示 / 隐藏、应用服务端已有图片、清图、姿态、运动和红石控制不受影响。

- **移动与姿态**：填写距离、时间与方向后提交；姿态、镜像和滑块值先保存在当前客户端草稿里，点相应应用按钮才提交，成功后同步到核心、控制盘和其他查看者。关闭再打开或刷新只读状态不会用服务端旧值覆盖未提交的草稿。
- **添加本地 PNG**：点击右侧“添加本地 PNG…”，在系统文件对话框多选图片。只选择不会上传；点“上传并应用”才以 16 KiB 分块上传并显示进度。服务端校验权限、图片、姿态范围等全部通过，姿态成功写入且最终图片落盘后，才自动显示并应用点击上传时捕获的姿态。失败保留候选供重试，不替换当前生效的旗面，也不会留下未完成的图库条目。PNG 要求真实有效、源文件默认不超过 8 MiB、宽高及总像素符合配置限制。若图片请求暂时未完成，客户端会保留重试机会，并在重新登录时清理上一会话的待处理请求。
- **两个图库不要混淆**：本地图库只在当前客户端会话保存所选文件的路径与小图缓存，不复制文件、不上传，也不写入服务端目录；重启客户端或下线后清空。“服务端图库”只列出经校验、规范化后按内容 SHA-256 命名的图片，应用时连同当前草稿姿态一起提交。核心界面的“本地图库”与“服务端图库”按钮都会打开两行五列（每页 10 张）的弹窗：每张缩略图在带独立边框的固定格子中居中显示，大图不会撑开单元格；可点“上一页/下一页”、滚轮或左右键翻页，点关闭、按 Esc 或点击弹窗外部取消。点服务器缩略图只更新核心的旗帜预览，点本地缩略图只暂存该本地预览；两者均不直接改动世界或提交上传，仍分别使用“应用图库图片”和“上传并应用”。本地图片的缩略图仅在新会话内按需解码一次，坏图只在对应格子显示不可预览，不会上传或覆盖原文件。
- **清除图片**：丢弃本地暂存预览并退出本地预览，但保留本地图库中的路径，不删除电脑上的文件；如果当前旗面已有服务端图片，会同时清除服务端图片并保留外观变换与当前显示状态。清图本身不会隐藏或显示旗帜。
- **显示与隐藏**：主界面显示“显示状态：显示中 / 已隐藏”，并提供“显示旗帜”或“隐藏旗帜”按钮，状态由服务端保存并同步到其他查看者和控制盘。新放置、旧档升级或恢复的隐藏旗仍保留核心、名称、外观、运动和红石规则，但不提交布面顶点，不绘制阴影；隐藏不删除绑定实体，不停止服务端 tick、移动或红石。主界面打开时单人游戏不会暂停集成服务端，按钮操作不依赖世界继续运行。
- **远程控制盘**：在创造页签取得，每件可独立绑定一座系统。手持控制盘 Shift＋右键**旗帜核心本身**即可绑定，或在界面底部填写已有系统名称。控制盘绑定的是系统 UUID，改名后仍然跟随；核心被拆后不会转而控制同坐标的新系统。
- **红石规则页**：每座核心的上升沿、下降沿可独立设为无动作、向上、向下或停止，移动动作可设置距离和时间。核心读取自身六邻的普通/直接信号；只有紧贴核心正下方的是旗杆基底时，底座才额外贡献输入：底座自身六邻以及底座正下方方块朝上的普通/直接信号。两处各取最大值，再合并为一份信号，只经过一次零/非零边沿判定，不会因重复读取触发两次。持续供电不会重复触发，读档或区块重载只记录基线。普通杆身和顶饰即使通电也不参与；底座不在核心正下方时只是装饰。规则保存到核心 NBT，不依赖主界面的“应用”按钮。改变输入（包括拆下有信号的底座）可能改变电平并产生相应边沿。

## 调试扳手与批处理（仅 OP）

调试扳手（`flag_wrench`）是独立的创造物品，可从“雨桐的旗帜”页签取得；操作均由服务端按 `requiredPermissionLevel`（默认 2）再次校验，非 OP 不能执行。它不替代普通对话框，也不改变核心、装饰、红石、外观或协议的基本行为。

- **取源与直接粘贴**：用扳手右键一个已加载的有效旗帜核心，会捕获它的模板，并记住源旗**当前相对自身底部的举升高度**。模板包含当前图片、变换（偏移、缩放、旋转、镜像、波幅）、水平朝向、显示状态、红石规则与已保存的升降输入；**不包含 UUID、名称、坐标、世界/维度、实体或正在执行的升降速度与进度**。普通右键其它位置或空气打开调试扳手面板；**潜行 + 右键**把模板粘贴为点击位置旁的一面新旗，其初始高度为“新旗的底部高度 + 源旗当前相对举升高度”，因此源旗升了多少，新旗就停在新底上方同样的高度。新旗是静止的，不继承升降速度、剩余时长、运动方向或红石状态，可用停止/复位正常控制。目标须为同一维度已加载的空气、可替换方块或水源，且没有占用绑定；水会被含水放置。新旗取得全新身份和自动名称，不复制旧目录。若右键目标本身是有效核心，优先取源而不是粘贴。
- **范围预览**：范围以当前 OP 玩家为中心、只统计**当前维度中已加载且在半径内**的旗帜，最多取最近 256 面；不会加载区块或跨维度。默认半径 64 格，可用 `/flagbatch radius <1..256>` 修改，仅影响自己。每个预览列出可执行与跳过数量，确认令牌约 2 分钟内有效；目标集合、范围、权限、输入或目标状态变化会使旧预览失效，需要重新预览。GUI 的半径只在当前登录会话保留；复制不再有连线数量。
- **确认与撤销**：GUI 中批处理按钮只生成预览，核对后点“确认执行”或在聊天栏输入 `/flagbatch confirm <令牌>` 才修改世界。成功后 `/flagbatch undo` 或面板“撤销最近一次”只撤销**该玩家最近一次**成功的批处理或单次直接粘贴，按记录恢复受影响目标的属性或运动状态，或移除该次粘贴新建的旗。撤销以内存保存，退出登录、服务端重启或下一次成功修改会覆盖它；不会回滚其他玩家之后的操作。面板的“清除源与预览”只清除自己会话中的模板与待确认预览。
- **点击预览里的确认命令**：产生待确认预览后，聊天反馈或扳手面板中只有 `/flagbatch confirm <令牌>` 这段命令呈天蓝色（`AQUA`）并带下划线，可点击填入聊天命令栏；命令前后的中文/英文提示仍是普通聊天颜色。悬停提示为“点击填入命令栏，按 Enter 确认”。点击不会发送指令、不会生成新令牌或修改世界；仍须玩家按 Enter，由服务端重新校验权限、最新令牌、有效期、目标范围与状态。带空格的聊天输入方式与手动输入相同，令牌失效或目标改变时仍须重新预览。
- **调试面板**：扳手面板提供批量显示、隐藏、停止、复位，套用源的全部非身份属性、仅姿态、动画（波幅/镜像/已保存运动输入，不覆盖位置姿态）或红石规则，循环波幅，以及按图片输入框或图库弹窗批量换图、清图。点击“图库 (数量)…”打开服务端图库的 2×5 缩略图弹窗；点选图片只把其规范图库 ID 回填到输入框，不会直接改旗或生成预览，仍需点击“批量换图”生成待确认预览并确认。也可直接在输入框填图库 ID 或服务器 `gallery/` 中的 PNG 文件名。面板不包含方向复制或线长控件。非 OP 无法使用这些入口。

`/flagbatch` 全部需要 OP；在聊天栏输入 `/flagbatch` 可查看 Brigadier 补全。主要语法如下，所有会修改旗帜的命令都只先生成预览：

| 指令 | 用途 |
| --- | --- |
| `/flagbatch radius <1..256>` | 设置自己的批处理半径（默认 64） |
| `/flagbatch source <名称>` | 按系统名捕获模板源（支持未加引号的名称文本） |
| `/flagbatch status` / `clear` | 查看当前模板、范围与撤销条数 / 清除模板和预览 |
| `/flagbatch show` / `hide` | 范围内统一显示 / 隐藏 |
| `/flagbatch stop` / `reset` | 范围内统一停在当前高度 / 复位到默认高度并停止 |
| `/flagbatch move up\|down <距离> <时长>` | 范围内统一按同一距离和时长移动 |
| `/flagbatch image <文件名或图库ID>` / `clearimage` | 统一换成指定 PNG（按文件名导入或使用已有图库 ID）/ 清除图片（不按模板套用） |
| `/flagbatch wave <幅度>` / `symmetry <none\|horizontal\|vertical\|both>` | 统一调整波幅 / 镜像 |
| `/flagbatch facing <north\|east\|south\|west>` | 统一设置水平朝向 |
| `/flagbatch template` | 对半径范围内所有目标套用源模板的全部非身份属性，含显隐、图片、变换、朝向、红石与已保存运动输入 |
| `/flagbatch transform` | 只套用源的完整变换（含偏移、缩放、旋转、镜像与波幅），不改显隐、图片、朝向、红石或运动输入 |
| `/flagbatch animation` | 只套用源的波幅、镜像与已保存升降输入，不改姿态、图片、显隐或红石，也不改变旗帜当前高度 |
| `/flagbatch motion` / `redstone` | 只套用源的已保存运动输入 / 红石规则，不改当前显隐、外观与当前高度 |
| `/flagbatch confirm <令牌>` / `undo` | 确认自己最新且仍有效的预览 / 撤销自己最近一次成功的修改 |

**批量换图的填写方式**：扳手面板底部输入框、“图库…”弹窗与 `/flagbatch image` 使用同一组规范图库 ID。可填 64 位小写十六进制图库 ID，或把合法命名的 PNG 源文件放进 `config/yutong_flag/gallery/` 后只填文件名，例如 `kaz_01`、`kaz_01.png`（也可通过 `/flag gallery` 先入库）。图库弹窗直接列出服务端已有图片的 2×5 缩略图，点选后回填规范 ID；它不读取客户端任意本地路径作为批量源图。面板输入框聚焦时按 Enter 等同点击“批量换图”。若输入不是当前规范图片 ID，服务端会按受控文件名导入、校验 PNG、规范化并入库，成功后拿新规范哈希生成批处理的待确认预览；不需要重启或重新登录。“清图”是独立按钮，清空输入框并不会清图。输入不存在的文件、目录路径或非法 PNG 会被拒绝并显示结果，不修改任何旗帜；图库已满也不会覆盖已有图片。`/flagbatch` 是纯指令入口，不依赖客户端打开面板。

批量换图只有在非空图片应用成功时才把隐藏旗自动显示；`clearimage`、直接粘贴的复制和其它纯属性/运动动作不自动改变隐藏状态，`template` 则按源模板设置显示状态。批处理的普通修改不会重建核心、改名或改变系统 UUID；模板与原旗独立，原旗后续改变不会自动传播。

## 配置与图库位置

配置与图片目录位于 `config/yutong_flag/`；服务端配置为准。从 r17 起，Forge 生成的配置说明为中文（自动生成的 `#Range` 范围标签仍为英文）；r38 起共 **20 项**，新增 `defaultFlagVisible`，默认 `false`。该项只提供未记录显隐状态时的默认值，旗面保存的显示/隐藏结果优先；已有 `config.toml` 缺少该项时按 `false` 处理，运行 Forge 后会补充默认配置项。本分支没有渲染距离、远景开关、LOD 或性能探针配置项。已有 `config.toml` 可保留旧英文注释；如需中文，先备份自定义值、删除旧文件重新生成，再恢复自定义值。完整配置表见 [DEVELOPMENT.md](DEVELOPMENT.md)。

```text
config/yutong_flag/
  config.toml            主配置；含 OP 等级、交互距离、移动限制、PNG 限制、图库容量和默认显隐 defaultFlagVisible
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
- **隐藏不跳过模拟**：r33 的显示状态是实体同步数据的一部分，也是核心记录和状态快照字段。布面提交和原版实体阴影调度都检查它，因此隐藏后不会残留“影子的旗”；隐藏不删除绑定实体，也不停止服务端 tick、移动或红石。不同版本的状态快照布局已改变，旧客户端不能安全解码 r33 服务端包。
- **调试与批处理只改变现有旗帜系统**：r35 不新增核心、实体、配置键、渲染器或远距能力。调试状态包仅携带取源模板、范围、待确认摘要和撤销计数；模板不含身份信息。保留的单次直接粘贴使用普通旗帜核心及其原版追踪、渲染与持久化，范围之外的旗帜不受影响；r35 已移除 r34 的四方向按钮与 `clone`/`cloneat` 纯指令。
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
- **Configurable initial visibility**: server config `defaultFlagVisible=false` hides new flags and legacy records without a stored visibility value by default. A record that already saved “shown” stays shown when this default changes. The console still offers “Show flag” / “Hide flag”; hiding never stops the core, movement, redstone, or image processing and never deletes the system.
- **Two synchronized consoles**: the core console and a bindable remote control panel edit the same committed state. Unsubmitted edits remain local to each open console.
- **Smooth movement and redstone automation**: move uniformly by distance and time; configure separate rising-edge and falling-edge actions.
- **Safer image picking**: select multiple PNG files with native file dialogs on Windows and macOS. The local session gallery and the server gallery are separate.
- **Debug wrench and batch operations (OP only)**: right-click a core with the Debug Wrench (`flag_wrench`) to capture its template and **current relative lift above its own bottom**; sneak-right-click a surface to paste one independent new flag settled at that same relative height. There are no direction-copy buttons or line-length setting. Pure `/flagbatch` commands still preview, confirm, and undo bulk artwork replacement, visibility, movement, stopping, resetting, pose/animation/redstone application, and application of a source flag's non-identity properties around the player, within a default 64-block radius.

### Requirements and installation

| Component | Requirement |
| --- | --- |
| Minecraft | **1.20.1** |
| Forge | **47.4.0** (mod declares `[47,)`) |
| Java | **17** |
| Installation | Install the **same version on both client and server** |

Current version: `1.0.1-alpha-r38`, mod ID `yutong_flag`, network protocol `17`. First, batch previews now show only the click-to-fill `/flagbatch confirm <token>` command in **aqua with an underline**; the surrounding notice keeps its normal color. Clicking still only fills the chat command bar, and the player must press Enter to send the command and confirm. Second, capturing with the Debug Wrench remembers the source flag's **current lift relative to its own bottom**. A flag pasted with sneak + right-click is stopped at that same offset from its new bottom: if the source rose 10 blocks, the new flag settles 10 blocks above its own starting position. The snapshot copies the current height, not movement speed, remaining time, direction, or redstone state; templates remain independent and the new flag can be stopped or reset normally. Third, server config adds `defaultFlagVisible` (default `false`) for new flags and legacy records with no stored visibility value. Changing this default never overrides an already saved shown/hidden state. Existing gallery picking, upload/apply behavior, updated artwork, range batching, preview/confirm/undo, per-frame cloth sampling, vanilla entity tracking, single-owner deduplication, and linked base redstone input remain available. The network protocol remains `17` with 15 registered packets and unchanged NBT layout; configuration grows from 19 to 20 entries. Use r38 on both client and server. Back up your world and `config/yutong_flag/` before upgrading; existing flags do not need to be rebuilt.

Place the mod JAR in the `mods/` directory on both sides and remove other `yutong-flag` versions. Dedicated servers must accept the Minecraft EULA. Binary artifacts are not committed to this repository. Build locally with JDK 17 using `./gradlew build` (macOS/Linux) or `.\gradlew.bat build` (Windows); the artifact is written to `build/libs/`. This README describes the `1.0.1-alpha-r38` source. See [DEVELOPMENT.md](DEVELOPMENT.md) for development records; when building a historical version, use documentation from that version's tag.

### Quick start

Place a **Flag Core** in the world. The default cloth is 1 block wide and 1.5 blocks tall, hanging downward from the core's attachment point; the core's placement direction determines which way it unfolds. Parts are available in the “Yutong's Flag” creative tab.

- **Decorations are not system parts**: the flagpole base (`flag_base`), ordinary pole extensions (`flag_pole`), and finial (`flag_top`) may form a tower or be omitted, placed, or removed independently. They never activate, sustain, power, or clean up a system. Only the Flag Core and its independently bound cloth belong to the system.
- **Placing the core enables it**: placement, loading, or recovery from an existing record automatically establishes or restores its system identity and unique cloth. Duplicate bound visuals are cleaned up; one core draws only one cloth and one shadow.
- **Breaking the core**: ends that core's system, stops and removes its bound cloth, releases its name and directory route, and clears that core's rules. A new core placed at the same position is a new system and does not inherit the old appearance or bindings; an old control panel will not switch to it. Breaking or placing decorations does not perform these actions.
- **Check visibility first**: the cloth starts hidden. Open the core console and click “Show flag” (the remote panel works too) to reveal the cloth and its shadow; “Hide flag” hides it again. Legacy r32 data has no visibility field and also loads hidden; all other core data is retained.

### Commands

All `/flag` commands require OP (default permission level `2`, configurable via `requiredPermissionLevel`); local crosshair targets and named targets go through the same permission check. Targets are selected by crosshair or by a unique name. Names are case-insensitive for English letters, allow Unicode letters, digits, `_` and `-`, and are at most 32 characters long. Named controls work remotely across dimensions without proximity checks, but the target chunk must be loaded; chunks are never force-loaded. Most failures return silently without a chat message. Visibility does not use `/flag`: players with ordinary control permission toggle it in the console.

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

**Visibility:** Show and Hide in the ordinary console are explicit actions. Moving, stopping, resetting, styling, mirroring, changing wave strength, renaming, and redstone never reveal the flag or change its hidden state. `/flag style`, `/flag wave`, and `/flag symmetry` change only their own appearance fields and do not show the flag. Successful `/flag image <name> <imageId\|sourceName>` and `/flag gallery <sourceName> [name]` commands that apply non-empty artwork reveal the flag automatically. `/flag image <name> clear` only removes artwork: it does not reveal a hidden flag, and a shown flag stays shown after clearing.

### GUI and remote control panel

Right-click the **Flag Core itself** to open its console, or use a remote control panel to open the console bound to that item. Only a direct hit on a core can bind or perform core actions; the base, ordinary pole extensions, and finial are not control points. Ordinary GUI controls do not require OP. **Only uploading new PNGs to the server and `/flag` commands require OP.** Non-OP players may choose and preview local images, but cannot upload; showing or hiding, applying existing server images, clearing artwork, editing pose or motion, and configuring redstone remain available.

- **Pose and movement**: draft values stay on the client until the corresponding apply button commits them. Successful changes synchronize to the core, bound panel, and other viewers. Reopening or receiving a read-only refresh does not overwrite unsubmitted drafts with older server values.
- **Adding local PNGs**: click “Add local PNGs…” and select one or more files with the native dialog. Selecting a file sends nothing. Clicking “Upload and apply” sends it in 16 KiB chunks with progress. Only after permission, image, and full pose validation pass, the pose is written successfully, and the final image is persisted does the server reveal the flag and apply the image with the pose captured at click time. Failure keeps the candidate for retry, does not replace the active flag, and leaves no unfinished gallery entry. Images must be valid PNGs; defaults limit the source to 8 MiB and enforce dimension and pixel limits. If an image request temporarily cannot complete, the client keeps a retry opportunity; logging in again clears pending requests from the previous session.
- **Two separate galleries**: the local gallery stores only paths and in-memory previews for the current client session, in selection order. It does not copy files, upload them, or write into the server directory, and clears after a client restart or disconnect. The server gallery exposes only validated, normalized images named by content SHA-256. Clicking either gallery button opens a **2 × 5 thumbnail window** rather than cycling the selection: click a cell to select that exact item, use the on-screen Previous/Next buttons, mouse wheel, or Left/Right keys to change pages, and press Esc/Close (or click outside) to cancel. Local thumbnails are decoded once into small bounded textures and never uploaded; server thumbnails are queued and downloaded at a spaced rate. Picking a server thumbnail updates only the core's flag preview, not the live flag; “Apply gallery image” submits that pick with the current pose draft. Picking a local thumbnail stages only that local preview for the unchanged “Upload and apply” button.
- **Clearing artwork**: discards the local staged preview and leaves the local gallery list, original files, and server gallery files untouched. If a server image is active, it also clears that image while preserving pose transforms and the current visibility. Clearing artwork does not itself hide or show the flag.
- **Showing and hiding**: the main console displays “Visibility: Shown / Hidden” and a “Show flag” or “Hide flag” button. The server saves the state and synchronizes it to other viewers and bound panels. A newly placed, upgraded, or restored hidden flag keeps its core, name, appearance, movement, and redstone rules, but submits no cloth vertices and draws no shadow. Hiding does not remove the bound entity or stop server ticks, movement, or redstone. Opening the main console does not pause an integrated server in single-player, so the controls do not depend on the world ticking underneath the screen.
- **Remote panel**: obtain it from the creative tab; each item can bind independently to one system. Shift-right-click the **Flag Core itself**, or enter an existing system name at the bottom of its console. Binding stores the system UUID, so renaming keeps the link; if the old core is broken, the panel will not control a new system at the same coordinates.
- **Redstone Rules page**: each core has independent rising-edge and falling-edge actions: none, up, down, or stop. Movement actions have distance and time settings. The core reads ordinary/direct signals on its own six neighboring faces. Only when the block directly below the core is the flagpole base does that base contribute additional input: its own six neighbors and the upward-facing ordinary/direct signal from the block directly below the base. Each source is reduced to its maximum; both are then merged into one signal and pass through one zero/nonzero edge detector, so overlapping inputs cannot retrigger an edge. Sustained power does not retrigger, and loading/reloading records only a baseline. Ordinary pole extensions and the finial never participate, even when powered; a base not directly underneath the core is only a decoration. Rules persist in core NBT immediately. Changing an input, including breaking a powered base, can change the level and cause the corresponding edge.

### Debug wrench and batch operations (OP only)

The Debug Wrench (`flag_wrench`) is a separate creative-tab item under “Yutong's Flag”, retaining the updated artwork from r37. Every action is checked again on the server against `requiredPermissionLevel` (default 2); non-OP players cannot execute these tools. It does not replace the ordinary consoles or change the basic behavior of cores, decorations, redstone, appearance, or protocols.

- **Capture and direct paste**: right-click a loaded, valid flag core with the wrench to capture its template and its **current lift above its own bottom**. The template contains the current artwork, transform (offsets, scale, rotations, mirroring, and wave amplitude), horizontal facing, visibility, redstone rule, and saved movement inputs. It contains **no UUID, name, coordinates, world/dimension, entity, or in-progress live movement**. Right-clicking elsewhere or air opens the wrench panel. **Sneak + right-click** pastes the template as one new flag beside the clicked surface, settled at that same relative height above its own new bottom: a source lifted 10 blocks produces a new flag resting at plus 10 blocks. The pasted flag is stationary and copies neither the speed, progress, nor direction of the source's motion; normal Stop and Reset still work. The destination must be a loaded air, replaceable, or source-water block in the same dimension and must not already have a bound flag; water is handled by waterlogged placement. The clone receives a fresh identity and automatic name, does not copy the old directory binding, and does not continue old movement. A valid core under the cursor is always captured, even while sneaking, rather than used as a paste surface.
- **Range and previews**: the range is centered on the current operator and includes only **loaded flags in the current dimension within the radius**, choosing up to the nearest 256. No chunk is loaded and no other dimension is included. The default radius is 64 blocks; `/flagbatch radius <1..256>` changes only your own setting. Each preview reports how many targets would be changed or skipped. Its confirmation token is valid for about two minutes; a changed target set, scope, permission, input, or target state invalidates the old preview and requires another preview. The radius is session-only memory state. There is no clone line length.
- **Confirm and undo**: wrench-panel batch buttons only create previews. Click “Confirm” or enter `/flagbatch confirm <token>` in chat to apply. `/flagbatch undo` or “Undo latest” reverts only **that player's most recent** successful batch or direct paste: it restores the affected mod properties item by item, or removes the flag created by that one paste. Undo history is in memory; logout, a server restart, or the next successful mutation replaces it. Undo does not roll back later changes by other players. “Clear source” clears only your own session template and pending preview.
- **Aqua click-to-fill confirmation**: after a batch preview is created, only the underlined `/flagbatch confirm <token>` command in chat feedback or in the wrench panel is colored aqua and can be clicked to fill the chat command bar; the surrounding notice stays in its normal chat color. Hovering shows “Click to fill the command bar, then press Enter to confirm”. Clicking never sends the command or applies the batch. Pressing Enter is still required, and the server revalidates OP permission, the latest token, expiry, target set, and state. The normal Confirm button and manually typed command remain available; an expired or stale preview must be generated again.
- **Wrench panel**: buttons preview bulk show, hide, stop, reset; applying all non-identity source properties, pose only, animation only (wave amplitude, mirroring, and saved movement inputs without overriding position or pose), or redstone only; cycling wave strength; and replacing artwork from the image field, the **2 × 5 server-gallery picker**, or clearing images. A picker click fills the chosen gallery ID into the image field and does not send an edit; click “Replace art” (or press Enter in the field) to create the pending batch preview and then confirm it. PNG filenames from the server gallery directory and explicit IDs remain valid inputs. The panel has no direction-copy or line-length controls. All these entries are unavailable to non-OP players.

Every `/flagbatch` command requires OP; Brigadier completion in chat lists the arguments. Commands that edit flags only create a preview first:

| Command | Purpose |
| --- | --- |
| `/flagbatch radius <1..256>` | Set your own batch radius (default 64) |
| `/flagbatch source <name>` | Capture a template source by system name (accepts unquoted name text) |
| `/flagbatch status` / `clear` | Show template, scope, and undo count / clear your template and pending preview |
| `/flagbatch show` / `hide` | Show / hide every target in range |
| `/flagbatch stop` / `reset` | Stop at current height / reset to default height and stop |
| `/flagbatch move up\|down <distance> <duration>` | Start the same up/down move on every target |
| `/flagbatch image <filename-or-gallery-ID>` / `clearimage` | Replace artwork with a named PNG (imported by filename) or an existing gallery ID / clear images (not a template operation) |
| `/flagbatch wave <amplitude>` / `symmetry <none\|horizontal\|vertical\|both>` | Set wave strength / mirroring |
| `/flagbatch facing <north\|east\|south\|west>` | Set horizontal facing |
| `/flagbatch template` | Apply all non-identity properties of the captured template, including visibility, artwork, transform, facing, redstone, and saved movement inputs |
| `/flagbatch transform` | Apply only the source's full transform (offsets, scale, rotations, mirroring, and amplitude), without changing visibility, artwork, facing, redstone, or movement inputs |
| `/flagbatch animation` | Apply only the source's wave amplitude, mirroring, and saved movement inputs; do not change pose, artwork, visibility, redstone, or current height |
| `/flagbatch motion` / `redstone` | Apply only the source's saved movement inputs / redstone rule, without changing visibility, appearance, or current height |
| `/flagbatch confirm <token>` / `undo` | Confirm your latest still-valid preview / undo your latest successful mutation |

**How batch artwork input works.** The wrench field uses the same resolution rules as `/flagbatch image`. Enter a 64-character lowercase hexadecimal gallery ID, or put a valid source PNG in `config/yutong_flag/gallery/` and enter only its filename, for example `kaz_01` or `kaz_01.png` (it may also have been imported earlier with `/flag gallery`). Pressing Enter while the field is focused submits the artwork preview, just like clicking the batch artwork button. When the input is not an existing canonical ID, the server imports that controlled filename, validates and normalizes the PNG, stores it in the gallery, and then builds the pending preview with the new canonical hash. No restart or relogin is needed. Clicking “Clear” is the separate clear action; emptying the text field does not clear flag artwork. Missing files, paths, and invalid PNGs are rejected without changing any flag, and a full gallery does not overwrite existing entries. `/flagbatch` remains a pure-command path and does not require the client panel to be open.

Applying a non-empty image through the batch image operation reveals a hidden target when the image succeeds. `clearimage`, direct-paste copies, other property-only operations, and movement do not auto-reveal; `template` writes the source's visibility. Ordinary batch edits preserve every target's core, UUID, and name. A captured template is a snapshot independent of its source: later changes to the source are not propagated automatically.

### Rendering, configuration, galleries, and compatibility

**Follow vanilla entity rendering.** The cloth is a normally tracked `FlagEntity`; its shape, alpha-cutout material, soft wave, and shadow are drawn by the entity renderer when the game calls it. r31 sends the bound position with the entity's `OPTIONAL_BLOCK_POS` synchronized data, which the client uses to select that core's single cloth; visibility no longer depends on server-only fields or NBT. Server entity tracking, client entity distance checks, and frustum culling follow Minecraft/Forge; the mod does not rewrite projection or fog, draw untracked flags, or force-load distant chunks. A conservative culling box still follows the flag's appearance so large or offset cloths are not incorrectly rejected at the edge of the view. Shader packs and other rendering mods decide how they handle the cutout mesh and its shadow. This branch has no dedicated distant channel for Distant Horizons, Embeddium, Oculus, or similar mods; visibility remains governed by vanilla tracking, client settings, and those mods' own behavior.

**Frame-smooth movement.** r32 anchors each newly observed move revision to the cloth's current height and samples the synchronized start, target, and duration against a monotonic clock until arrival, stop, reset, or a new plan. A late observer keeps only the estimated remaining fractional duration. Frozen or jumping position packets do not drive the cloth's velocity while that revision runs; the server still advances the real position every tick at an equal share and owns the final landing point, with no new per-frame packets. This continuous sampling applies to cloth display only. Vanilla shadow dispatch still follows the vanilla entity position, and appearance transforms, wind, and the single-owner guard are unchanged.

**Hidden does not mean stopped.** r33 carries visibility in synchronized entity data, the persisted core record, and state snapshots. Both cloth submission and vanilla entity-shadow dispatch check it, so hiding leaves no residual flag-shaped shadow. Hiding does not remove the bound entity or stop server ticks, movement, or redstone. The snapshot layout changed; older clients cannot safely decode packets from an r33 server.

**Debug tools mutate existing flag systems only.** r38 adds no core, entity, packet, renderer, or distant feature. Its only new configuration is the server-side initial-visibility default `defaultFlagVisible`; the debug state packet still carries no copied-height field. The current relative lift used by direct paste stays in the server-side session and is not part of the reusable template or batch operations. The retained direct paste uses an ordinary flag core with vanilla tracking, rendering, and persistence; flags outside the selected range are untouched. Direction-copy buttons and the `clone`/`cloneat` commands from r34 have been removed.

Files live under `config/yutong_flag/`; the server configuration is authoritative. As of r38 there are **20** generated entries with Chinese comments; automatically generated `#Range` labels remain English. The new `defaultFlagVisible` entry defaults to `false` and controls the initial visibility of new flags and legacy records without a stored visibility value; saved shown/hidden state takes precedence. Existing `config.toml` files that lack it use `false`, and Forge adds the default entry on launch. This branch adds no render-distance, distant-render switch, LOD, or performance-probe options. To regenerate comments, back up custom values, delete the old `config.toml`, let Forge regenerate it, then restore your values. `gallery/` holds optional administrator-provided `<source>.png` files and normalized `<sha256>.png` server cache files. An OP player imports a source in-game with `/flag gallery <source> [name]`; a dedicated server console cannot perform this local import. The source is retained while a normalized copy is separately stored, so seeing both files is expected. The local client gallery never copies into this directory. Default server cache capacity is 256 images; clearing flags or removing local entries never deletes server files.

The mod targets **Forge 1.20.1** only, not Fabric, NeoForge, or other Minecraft versions. Persistent system state belongs to the core block entity and survives chunk unloads without force-loading. On load, a core with an existing record restores it; an old core without a record is established as a new system. Breaking a core deliberately ends it, so decorations cannot be relied on to preserve the flag. Back up worlds before upgrades or tests. Whether a shader pack handles the cutout mesh correctly in its shadow pass depends on the pack; the mod retains non-translucent alpha-cutout rendering and normal entity shadows. See [DEVELOPMENT.md](DEVELOPMENT.md) for test coverage and per-release verification boundaries. This is **not** an open-source license: see below.

### Feedback

Report issues via **[GitHub Issues](https://github.com/YutongWind/yutong-flag/issues)**. The project page and issue-reporting button in the in-game Forge mod list also open this GitHub repository; they only open web pages and do not upload data in the background. Please include the mod version and JAR name, Minecraft/Forge/Java versions, single-player or dedicated-server setup, reproduction steps, expected versus actual behavior, screenshots if relevant, and client/server `latest.log` or crash reports. Never post access tokens, private information, or large unredacted worlds.

### License

[Yutong's Flag Proprietary Personal Use License 1.0](LICENSE) — the Chinese text and its English translation are included. This is a **limited, revocable proprietary license, not an open-source license**. It permits only installation and use of officially released, unmodified builds for personal study, entertainment, and testing in a personal single-player environment. Commercial use, modification, derivative works, and multiplayer, rented, hosted, or network provision to others require prior express authorization from the author. The work is provided “as is”; read the full bilingual text before use or distribution.
