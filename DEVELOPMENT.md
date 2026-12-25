# 雨桐的旗帜 · 实现说明与测试记录

当前交付版本 **0.1.0-r03** · mod id `yutong_flag` · Minecraft **1.20.1** · **Forge** · Java **17**。

[README](README.md) 面向安装和使用；本文记录实现结构、需求约束如何落地、实际验证了什么以及哪些部分仍需要人工验收。需求依据为 [开发要求文档](开发要求文档.md)。

## 技术基线

| 项 | 取值 |
| --- | --- |
| 平台 / 版本 | Forge 1.20.1；`mods.toml` 要求 Forge `[47,)`、Minecraft `[1.20.1,1.21)`、Java 17 |
| 实测 Forge | 47.4.0（开发服务器日志确认加载本模组） |
| 构建 | ForgeGradle 6.0.54，Gradle Wrapper 8.8，Mojmap 官方映射 |
| 构建 JDK | JDK 17；`gradle.properties` 中 `org.gradle.java.home=C:/Program Files/Java/jdk-17` |
| 测试 | JUnit Jupiter 5.10.2；JUnit Platform Console Standalone 1.10.2 随工程放在 `libs/test/`，可离线运行 |
| 内存 | `org.gradle.jvmargs=-Xmx2G` |
| 产物 | `build/libs/yutong-flag-0.1.0-r03.jar`，77,752 字节；内嵌 `mods.toml` 与清单均为 `0.1.0-r03` |

说明：计划阶段参考的是已缓存的 Forge 47.4.x 签名，实际构建/运行使用可用的 47.4.0；没有把未缓存的 47.3.0 作为交付基线。

## 实现说明

### 入口、注册与资源

- `com.yutong.flag.YutongFlag` 是 `@Mod("yutong_flag")` 主类。四个 DeferredRegister 分别登记方块、物品、方块实体、实体类型；客户端 Screen 与实体渲染器在客户端事件阶段登记，网络包在主类构造时登记。
- 四个注册名：`flag_base`、`flag_top`、`flag_pole`、`flag_pole_special`。对应 BlockItem、创造模式标签、方块状态/模型、物品模型、16×16 纹理、方块掉落表和 `minecraft:mineable/axe` 标签均在 jar 内。
- `SpecialFlagBlockEntity` 是唯一有状态方块的方块实体；普通杆身 `PoleBlock` 仅承载形态。特殊杆身状态 `activated=false/true`，并提供含水状态。
- `FlagEntity` 与渲染器构成一个独立、可保存的悬挂旗面；注册为 `yutong_flag:flag`。旗面纯红、固定朝向北/南向平面、宽 1 格、高 1.5 格，锚点/生成位置为旗杆坐标 `(x + 0.5, y + 2, z + 0.5)`。无碰撞、无重力、不可推、不可伤害。
- 资源是程序生成的简洁占位美术，生成脚本为 [generate_assets.py](tools/generate_assets.py)。中文/英文语言文件覆盖方块、实体和 GUI 文案。

### 方块与方块实体

- `SpecialFlagBlock` 处理右键、激活和破坏。
  - **未激活 + 玩家手持下界之星 + 服务端**：生存模式消耗 1 个，创造模式不消耗；经统一服务入口激活并生成旗帜，不打开 GUI。
  - **未激活 + 非下界之星**：尝试打开只读 GUI；不改变状态。
  - **已激活**：持何物都只尝试打开 GUI，不消耗物品、不重复生成实体；即使绑定实体已被 `/kill` 删除，也不会通过再次右键复活。
  - 右键逻辑在网络同步前以服务端为准，避免客户端本地预测和状态分歧。
- `SpecialFlagBlockEntity#setActivated` 同时写入方块状态、方块实体 NBT、“已更改”标记并同步客户端；激活后外观通过 blockstate/model 切换。
- `onRemove` 区分真正拆除与其他移除原因；拆除时移除绑定旗帜。区块卸载/保存读取不应当作拆除。
- NBT 持久化：方块状态、旗帜实体自身状态和方块实体绑定坐标分开保存；加载后实体按绑定关系恢复，不依赖每 tick 扫描世界。

### 旗帜运动与限流（纯 Java）

`com.yutong.flag.logic` 下的数学与限流不引用 Minecraft/Bukkit 类，可直接 JUnit 测试或以后移植。

- `FlagMotion.planMove`：接收当前 Y、有符号位移、秒数；校验有限数、服务端配置范围和距离/时间换算；至少 1 tick，记录方向、每 tick 位移/速度、剩余 tick 和目标 Y。向上/向下、时间长短均使用同一路径，零距离仍保持到计时结束。
- `FlagMotion.step`：服务端每 tick 推进，保持 X/Z 不变；通常每 tick 移动 `abs(speed) / 20` 格并按方向取符号；最后一个 tick 或到达边界时精确吸附目标并停止，不越过目标。对极小剩余量、超大速度或不一致的存档剩余 tick 均有安全处理。
- `RequestRateLimiter`：按玩家 UUID 保存最近 1 秒滑动窗口；达到 `maxRequestsPerSecond` 时拒绝新请求；拒绝的请求不计入窗口；恰好满 1 秒的旧记录过期。玩家登出时清理状态，防止长期积累。

### 服务端统一执行器与动作合约

`FlagAction`（`MOVE_UP`、`MOVE_DOWN`、`STOP`、`RESET`）、`RequestResult`（结果码）、`FlagSnapshot`（状态快照）、`FlagService` 是命令、GUI、网络、激活共用的边界。运动数学没有散落在 Screen、实体或指令里。

一次 GUI 操作或命令动作依次经过：玩家/动作参数检查 → 请求限流（GUI 动作）→ 交互距离 → 所看方块确为特殊旗杆 → 方块实体存在 → 已激活 → 权限等级 → 绑定实体存在 → 动作参数合法 → 执行并生成新快照/结果。

- 只读快照不会泄露或允许远端操作；GUI 是否可操作由服务端返回的 `allowed` 决定并附原因，客户端禁用按钮只是体验，**不是安全边界**。
- `MOVE_UP/DOWN` 从实体当前 Y 加/减请求距离得到新目标，由当前值到新目标计算运动计划；新请求覆盖旧目标、速度与剩余 tick。`STOP` 保留当前 Y，清零速度与剩余时间；`RESET` 将位置恢复到绑定旗杆的默认 Y 并停止。
- 目标高度仅受单次距离、当前高度、数字有限性和时间配置约束，没有凭空增加文档未要求的世界高度夹取。游戏是否会限制实体 Y 属于 Minecraft 自身行为，未做专门越界实测。
- 命令与 GUI 的权限、激活、距离、目标校验使用同一服务逻辑；仅限流入口不同：GUI Action 请求经过限流，命令按文档单独权限校验，激活是右键消耗路径。

### 命令、网络与界面

- `/flag` 使用 Brigadier 注册；`move` 的两个数字参数采用字符串再解析，因此输入非数字不会在命令树阶段产生额外模组提示。`stop`、`reset` 无多余参数。
- 目标选择由服务端 `ServerPlayer#pick` 完成，最大 20 格；要求准星命中特殊旗杆。任何失败或参数不合法都返回 0 且不发送模组聊天提示，满足“失败静默”。命令需要配置的操作权限（默认等级 2），并照常受交互距离约束。
- `ModNetwork` 注册三个包：`OpenFlagGuiPacket`（S2C，打开界面）、`FlagActionPacket`（C2S，携带动作和数值）、`FlagStatePacket`（S2C，携带快照和本次结果）。不传输任意 NBT、物品、客户端位置或指令字符串；不新增自定义数据包以外的复杂协议。
- C2S Action 只在服务端进入 `FlagService`，回发权威快照；客户端处理器只做显示层同步，不直接写实体。实体状态由服务端每 tick 逻辑驱动，不做每 tick 网络推送。
- `FlagControlScreen`：显示激活/暂停状态、当前 Y、目标 Y、剩余 tick、最近结果或拒绝原因；默认距离 `5`、时间 `10`；输入框仅允许数字与小数点。未激活/无权限/超出距离时只读，操作按钮禁用并显示原因；刷新只读取最新快照。不保存未提交输入，不将客户端计算当作真实结果。`enableControlGui=false` 时不打开该界面。

### 配置与日志

COMMON 配置 `FlagConfig` 共八项，详见 [README 配置表](README.md#配置)。服务端从当前 COMMON 配置读取范围与开关，支持 Forge 重载；客户端不得用本地值替代服务端决策。`/reload` 等重载不重建实体，不会使已有旗帜失效。

`debugLogging` 默认关闭。开启后输出激活/失败、绑定冲突或缺失、限流、破坏清理的诊断；日志字段限于动作、方块坐标、数量/结果与异常类别，不输出玩家名或 UUID。

### 构建配置注意点

- `processResources` 已声明 `inputs.properties(replaceProperties)`。r02 曾出现仅修改版本号时任务被判 UP-TO-DATE，导致清单是 r02 而 `mods.toml` 仍是 r01；r03 修复并实际解包核对两个位置均为 `0.1.0-r03`。
- `build` 保留 `build/libs` 历史 jar，不清理旧产物。**r01 是早期骨架，r02 是元数据错误的中间构建，请只分发 r03。**
- PATH 默认 JDK 25 无法驱动 Gradle 8.8，因此工程固定 `org.gradle.java.home`。在其他机器开发时须改成该机器 JDK 17 的合法路径。
- 本机 ForgeGradle/依赖已缓存。离线可用 `.\gradlew.bat build --offline --no-daemon --console=plain`；首次新环境构建需联网下载 ForgeGradle 元数据及依赖。

## 测试记录

记录日期：2026-12-25，Windows，本轮真实工具输出摘要。以下仅为已验证范围，不等同于游戏内容全量验收。

| 编号 | 验证 | 命令 / 方法 | 结果 |
| --- | --- | --- | --- |
| T1 | 纯逻辑单测 | `.\gradlew.bat logicTest --offline --no-daemon --console=plain` | **通过**：BUILD SUCCESSFUL，12s；10 tests found / 10 successful / 0 failed / 0 skipped / 0 aborted |
| T2 | 完整构建 + 重新打包 | `.\gradlew.bat build --offline --no-daemon --console=plain` | **通过**：BUILD SUCCESSFUL，19s，退出码 0；编译、资源处理、重混淆、打包均完成 |
| T3 | jar 内容与版本自检 | `jar xf` 后读取清单与 `mods.toml`；列 jar 条目 | **通过**：r03 jar 存在，77,752 字节；清单 `Implementation-Version: 0.1.0-r03`；`mods.toml version="0.1.0-r03"`、`modId="yutong_flag"`、Forge `[47,)`；主类、特殊旗杆、Screen、旗面纹理、中文语言均在包内 |
| T4 | 开发专用服务器加载冒烟 | `.\gradlew.bat runServer --offline --no-daemon --console=plain -PsmokeTicks=200` | **通过**：退出码 0；日志 `yutong_flag (version 0.1.0-r01 -> 0.1.0-r03)`；2.275s 达到 `Done`；安排 200 tick 停止并实际完成，保存 Overworld/Nether/End 后 BUILD SUCCESSFUL，33s |
| T5 | 源码静态审查 | 逐项阅读激活、绑定、方块实体、运动、网络与 GUI 源码 | 通过人工审查；发现并修复“已激活但实体缺失时右键复活”缺陷及 r02 版本元数据陈旧问题。不是自动安全证明 |

T1 的 10 个 JUnit 用例：

- `FlagMotionTest`（7）：范围端点允许；正/负方向计划和从当前高度计算；最后 tick 精确抵达并停止；零距离保持到完成；极小/极大位移不越界且安全吸附；不一致的存档剩余 tick 安全停止；越界/非有限数拒绝。
- `RequestRateLimiterTest`（3）：1 秒窗口滑动及边界过期；限流按玩家隔离且不记录被拒请求；清理与非法参数处理。

T4 的完整输出保存在本地忽略文件 `final-smoke.log`，可看到 Forge 加载模组 r03、开发冒烟计划/停止标记以及正常停服流程。`run/`、日志是开发运行产物，不属于发行包。

### 未执行的手工/集成验收

没有启动真实可控玩家客户端逐项操作，因此下列项目**尚未实机确认**，不得把上面的编译/纯逻辑/专用服务器加载结果视为它们已通过：

- `/flag` 在真实玩家准星、聊天命令树中的 Tab 补全、权限等级变化、静默失败和 20 格射线体验。
- 生存/创造右键下界之星的实际消耗、未激活只读 GUI、已激活不消耗、权限/距离变化对按钮和伪造请求的实际界面流程。
- GUI 布局在常见分辨率/高 GUI 缩放下的可读性、输入法/小数输入、关闭重开、刷新与动作结果提示效果。
- 旗面渲染的朝向、位置、1×1.5 尺寸、纯红纹理、固定平面样式、阴影/遮挡/透明度、与玩家动作的可见同步效果。
- 特殊旗杆含水/碰撞/活塞/爆炸、`/kill` 后保存重载、区块卸载重载、服务器重启恢复、多旗绑定和极端高度等完整场景。纯逻辑虽覆盖步进边界，不代表对所有这些世界操作都做过集成测试。
- 客户端网络连接真实远程服务器、多人并发/延迟/丢包下的一致性和限流行为。专用服务器冒烟只证明模组在服务端能加载并运行到正常停服。
- 自动 GameTest：工程保留开发命名空间等便捷配置，但没有编写或运行完整 GameTest 场景。

建议发布前按以下最小清单实机验收：创造/生存两种模式激活与扣物；非激活只读/已激活重开；无权限伪造动作被拒；上/下/停止/重置/覆盖运动；`/kill` 后保持缺失且重载不复活；拆杆清理旗帜；两玩家同时绑定和刷新；重启恢复；最后验证专用服务器已有世界存档可加载。

## 已知边界与后续

- 运行与构建验证不等于行为全量认证；本交付对文档未要求的功能保持克制，没有图片上传、图式库、红布动画、红石、多旗选择或 Menu 容器。GUI 通过 Screen + 服务端动作包实现。
- 单个旗杆理论上只应绑定一个旗面。若外部命令/存档使多个实体同时携带同一绑定，服务端选取遍历到的第一个用于操作，调试日志在发现多个时报告冲突数量；没有自动删除其余实体的破坏性修复。
- `/kill` 的已有要求是“不自动恢复”，这已实现；若管理员希望完全清理同绑定的额外意外实体，需要手动处理。
- 美术为可替换占位资源；不承诺原版客户端之外的渲染模组视觉兼容性。
- 源码提供 MIT [LICENSE](LICENSE)。发行文件为最终 jar；运行目录、旧 r01/r02 jar 与日志均不应打进用户安装包。

## 版本变更

- **0.1.0-r03（当前）**：修复已激活缺失实体的自动重建；代码与测试文档完善；声明 ProcessResources 输入，修正版本元数据；最终 10 单测、离线构建、r03 服务端 200 tick 冒烟通过。
- **0.1.0-r02（勿安装）**：中间构建，行为已含修复但内嵌模组版本错误为 r01；只保留作历史产物。
- **0.1.0-r01（勿安装）**：初始脚手架/编译骨架产物，功能不完整。

版本遵循 `a.b.c-rNN`；每次调修递增迭代号并同步 [gradle.properties](gradle.properties)、[README](README.md) 与本文。
