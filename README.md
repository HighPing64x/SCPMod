# SCPMod

（MD也是AI写的。之后做完整了会自己写）

> 一个 SCP 题材的 Minecraft **Fabric** 模组（版本 **Minecraft 26.2** / **Java 25**）

**自制vibe作品**。目前无主线剧情。

> **当前状态**：异常体系、休谟系统、SCP-3001 维度、站点生成与取样已实现。

---

## 目录

- [SCPMod](#scpmod)
  - [目录](#目录)
  - [基础要素](#基础要素)
  - [已实现内容](#已实现内容)
    - [异常](#异常)
    - [方块](#方块)
    - [物品](#物品)
    - [结构](#结构)
    - [反馈与氛围](#反馈与氛围)
  - [玩法](#玩法)
  - [安装](#安装)
  - [开发与构建](#开发与构建)
  - [命令](#命令)
  - [配置](#配置)
    - [`scpmod.json`（框架开关）](#scpmodjson框架开关)
    - [`scpmod-events.json`（事件时序）](#scpmod-eventsjson事件时序)
    - [`scpmod-anomalies.json`（异常行为，173 仍生效）](#scpmod-anomaliesjson异常行为173-仍生效)
    - [`scpmod-hume.json`（休谟系统）](#scpmod-humejson休谟系统)
    - [`scpmod_stats.json`](#scpmod_statsjson)
  - [内容 ID 速查](#内容-id-速查)
  - [模组兼容](#模组兼容)
  - [项目结构](#项目结构)
  - [文档与工具](#文档与工具)
  - [已知限制 / 路线图](#已知限制--路线图)
  - [许可与致谢](#许可与致谢)

---

## 基础要素

- **异常体系**：SCP-173（注视冻结/断颈）、SCP-131（跟随、看守 173）、SCP-006（不老泉液体）、SCP-005（开锁与传送门）、SCP-500（万能药与抗药性）、SCP-3001（自定义维度「红实体现实」）。
- **休谟（Hume）系统**：按 SCP 设定实现的「现实强度」标度。区域（环境）与玩家（自身）双层；环境是自身趋近的渐近线；驱动血量上限削减与崩断死亡判定。环境由维度基础值＋群系/平滑随机底噪构成，可被管理员自定义异常区域覆盖，再由现实锚修正；环境偏离所在维度的自然基准时雾色向红（稀薄）/蓝（浓稠）平滑偏移。
- **SCP-3001 红现实**：自定义维度、可行走的隐形地面、三个可步行抵达的回程虫洞、随停留时间加剧的腐坏与低休谟反应、LSS 控制面板日志。
- **模块化异常框架**：每个 SCP 一个 `ScpModule` 声明（定义/事件/tick/战利品），新增异常只改三处（见 `docs/ADDING_AN_SCP.md`）。
- **站点与图鉴**：Jigsaw 站点结构、潜行右键取样、SCP 档案 GUI（索引 + 详情 + 173 3D 预览 + 使命宣言）、休谟 HUD、康德计数器。
- **26.2 渲染管线**：自定义 `EntityRenderer` + `EntityRenderState`（submit / SubmitNodeCollector）。

## 已实现内容

### 异常

| 编号 | 等级 | 行为 |
|---|---|---|
| **SCP-173** | Euclid | 被任何玩家直接注视时**完全静止**（视场角判定 + 遮挡检测 + 包围盒多点采样）；无人注视时高速逼近（碰撞移动 + 局部寻路，可跨 1 格台阶、不会穿墙）；接触后折断玩家颈部（自定义伤害类型与死亡消息）。未观察时会以稀疏间隔传来石头脚步声（字幕「SCP173：刮石」）。支持重生保护、创造/旁观免疫、退出重进世界后自动接管旧实体；**每个维度独立维护一份控制器与雕像**。目前通过生成器物品单独放置，不再由收容突破生成。 |
| **SCP-500** | Safe | 塑料小罐里的红色药片（堆叠 59）。服用后清除全部负面效果、回血、灭火/解冻；连续服用累积 **I~V 级抗药性**（效果递减）。 |
| **SCP-005** | Safe | 装饰华丽的黄铜钥匙。右键可开启门/活板门/栅栏门/铁门、结构完整的**下界传送门**与**末地传送门**（自动补末影之眼）、原版末地折跃门，并支持数据包标签与公开事件扩展。收容单元与操作终端交互已停用。 |
| **SCP-006** | Safe | 「不老泉」——可流动的自定义液体，与岩浆池同算法在地表极低概率生成。水桶可舀可倒；玻璃瓶可装成水瓶。接触获得再生 I（5 秒刷新），饮用获得再生 II（60 秒）+ 清除负面。结构 `scpmod:scp_006_lake` 可用 `/locate structure` 定位。 |
| **SCP-131** | Safe | 一对「眼豆」（燃橙 A / 芥末黄 B）。右键抚摸建立亲近关系后会跟随玩家；**可主动看守 SCP-173**——只要眼豆看着 173，173 就无法移动。发现 173 时会尖叫警告。需要用生成器物品放置；站点不再自动生成眼豆。 |
| **SCP-3001** | Euclid | 「红实体现实」——自定义维度：超平坦生成器只有一层屏障（Y=0），玩家在 Y=1 的**隐形地面上行走**；使用自定义群系 `scpmod:scp_3001_void`（天空全黑；原版 `the_void` 群系自带蓝色 sky_color，会把雾色混成粉红，已弃用）；环境光极弱，红雾为深红（雾色参考基准固定 100）。进入后环境休谟为 **0.032**，自身休谟缓慢向它同化，随身物品每约 200 tick 随机腐坏，**无法放置/破坏方块**。原点旁有 LSS 控制面板（只读斯克兰顿博士的 7 条日志，不是出口）。进入时生成 **3 个彼此间隔 ≥40 格、距原点 60～120 格的回程虫洞**；**走进/站上/右键点击虫洞，或在虫洞正上方悬停贴近**都会返回主世界（每 20 tick 的位置检查兜底，创造模式飞行悬停也能触发）。每 20 tick 自动维护玩家周围 6 格的隐形地面（补屏障、清理旧存档遗留的泥土/石头等非本模组方块，虫洞与 LSS 面板保留）；掉到 Y<0 会被拉回原点地面。**自身休谟过低（回到现实会立刻崩断，即自身 ≤ 2.5 时）**虫洞会拒绝传送并提示：留在虫洞附近（环境休谟 30）可缓慢回升，恢复后再离开。进入/离开有专属小标题。 |

### 方块

| 方块 | 说明 |
|---|---|
| `scpmod:containment_unit` 收容单元 | 查看内容；**潜行 + 右键**取出一次样本（Safe 级战利品）。破坏时不再触发突破事件。 |
| `scpmod:terminal` 操作终端 | 已停用：右键仅提示收容突破功能暂时停用，不布防、不再收容。 |
| `scpmod:lss_device` 朗-斯克兰顿稳定器（LSS） | 右键启动 → 3 秒过载（音效预警）→ 6 格内所有玩家被吸入 SCP-3001。不自然生成，只能从创造栏/命令取得。 |
| `scpmod:broken_entry` C 类破碎入口 | 站上去即被拉进 SCP-3001（调试/备用入口）。 |
| `scpmod:wormhole` 新虫洞 | SCP-3001 的回程出口：无材质、光照 15、持续粒子；附近 8 格为安全区并把环境休谟抬高到 30。 |
| `scpmod:scranton_anchor` 斯克兰顿现实锚 | 铍青铜外壳 + 终端屏幕外观（单方块）。**右键打开面板**：显示设备处环境休谟、自身休谟、激活状态；面板上的「切换开关」按钮真正开关。激活时把周围**环境**休谟往基准 100 拉：核心 6 格恒为 100，6 格到作用半径（默认 32）线性过渡；多个锚重叠处取最强（max）。不需要能源，全维度生效；激活状态保存在方块实体中，重启/重载后仍生效，破坏或关闭后失效。生存可合成：5 铍青铜 + 1 钻石 + 1 红石块（见下）。 |
| `scpmod:hume_detector` 休谟探测器 | 固定式独立探测方块（与现实锚分开）。持续测量所在位置的环境休谟：每 20 tick 记录一次，保留最近 60 条（重启后仍在）；**右键打开面板**查看当前读数、红石输出强度、近 60 秒曲线与最低/最高/平均值，面板打开期间每秒自动刷新。曲线按 60 秒固定窗口从左到右绘制（旧→新，不足 60 条时右侧留空，不横向拉伸/平均插值），相邻采样用直线段连成线。红石/比较器输出按 **0~1000 → 0~15** 线性映射，超过 1000 固定 15。不导出到物品。当前没有合成配方，创造栏/命令取得。 |
| `scpmod:lss_panel` LSS 控制面板 | SCP-3001 原点旁那盏闪烁的小红灯；右键按顺序读斯克兰顿日志。 |
| `scpmod:scp_006` 不老泉液体 | 可流动液体，与岩浆池同算法生成。 |

### 物品

| 物品 | 说明 |
|---|---|
| `scpmod:scp_173_spawner` SCP-173 生成器 | 右键在面前生成一尊独立的 173（调试/创造用）。 |
| `scpmod:scp_131_spawner` SCP-131 生成器 | 右键生成一对眼豆（调试用）。 |
| `scpmod:scp_500` SCP-500 万能药 | 红色药片图标，右键服用，堆叠 59。 |
| `scpmod:scp_005` SCP-005 万能钥匙 | 右键开锁/开启传送门。 |
| `scpmod:scp_006_bucket` / `_bottle` | 盛装不老泉的水桶 / 水瓶。 |
| `scpmod:scp_document` SCP 档案 | 右键打开图鉴界面（索引 + 详情 + 使命宣言）。 |
| `scpmod:kant_counter` 康德计数器 | 右键读取服务端环境/自身休谟与差值判定。 |
| `scpmod:beryllium_bronze` 铍青铜 | 通用材料。无序合成：**4 铜锭 + 4 绿宝石 → 1 铍青铜**；现实锚的合成材料。 |
| `scpmod:lss_device` / `scpmod:broken_entry` / `scpmod:wormhole` | 对应方块的物品形式。 |

> **合成**：铍青铜 = 4 铜锭 + 4 绿宝石（无序）；现实锚 = 5 铍青铜 + 1 钻石 + 1 红石块（形状 ` D / BBB / BRB`，B=铍青铜、D=钻石、R=红石块）。探测器配方以后另定。

### 结构

- 收容站点：`scpmod:scp_jigsaw_station`，`template_pool` + `.nbt`（起始厅 / 收容室 / 牢房 / 走廊）随机拼接；站内含收容单元与终端。
- 不老泉湖：`scpmod:scp_006_lake`。
- `/scp station build`：在脚下现场生成一个调试站点。
- 收容失效事件链（预警 → 突破 → 脱逃 → 再收容 → 统计）**当前已停用**，代码保留兼容接口，不再产生任何事件、Boss 条或统计变化。

### 反馈与氛围

- 进入/离开 173 范围时的小标题（默认 32 格，可配置）；进入 SCP-3001 时的标题「你觉得你在消散 / 你需要迅速找到周围的 C 类虫洞」。
- 休谟 HUD（左上角，显示「休谟指数 / 自身 / 环境」；数值由服务端同步，和计数器、`/scp hume` 一致）。`showHud=true` 时**常驻显示**，不再随偏离阈值时隐现；`hudRequiresKantCounter=true`（默认）时**只有玩家身上带着康德计数器才显示**——HUD 就是计数器读数。
- 雾色随环境休谟偏离**所在维度自然基准**平滑变化：主世界 100、下界 75、末地主岛 50；低于基准偏红、高于基准偏蓝；只改雾色，不改雾距或地形结构；所有维度通用（创造/旁观也会同步并生效）。SCP-3001 是红实体现实，参考基准固定按 100，保持满强度红雾；颜色按强度直接向目标色覆盖（强度 1 时完全覆盖原色），因此红现实是深红而不是与天空底色混出的粉色。
- 自定义伤害类型 `scpmod:neck_snap` 与死亡消息「XX 被 SCP-173 折断了颈部」。
- 使用砂轮摩擦的脚步声（SCP-173 未观察时）、轻度石头敲击声（击杀时）。

## 玩法

1. 在**创造模式物品栏**的三个 SCPMod 页签里取用内容（实体 / 方块&杂项 / 装备）。
2. 用 `/scp station build` 或自然生成找到收容站点；右键收容单元查看内容，**潜行 + 右键**取样（500 药片 / 005 钥匙 / 006 水瓶 / 131 生成器，每单元一次）。
3. 用 `scp_173_spawner` 单独放一尊 173，用**注视**让它静止；被击杀后有 5 秒重生保护；创造/旁观不会被追击。
4. 需要治疗时服用 **SCP-500**（注意连续服用会累积抗药性）。
5. 用**康德计数器**查看自身与环境休谟；合成并放置**斯克兰顿现实锚**（右键面板里开关）可把局部环境拉回 100（核心 6 格完全固定）；放置**休谟探测器**并接红石/比较器，可按 0~1000→0~15 的输出驱动红石装置，右键面板可看近期曲线。
6. 体验 SCP-3001：放置「朗-斯克兰顿稳定器」右键启动（或站上「C 类破碎入口」）进入红现实。你会站在隐形地面上，等待标题提示后按方向寻找**远处的发光虫洞**（距原点 60～120 格，行走可达），走进去返回主世界并恢复 60 秒安全缓冲。原点旁的面板可以读斯克兰顿日志。
7. 红现实中无法放置/破坏方块；自身休谟逐渐向 0.032 靠近，物品缓慢腐坏；自身休谟 ≤50 时才开始出现反胃。

## 安装

> 目前处于开发阶段，尚未发布正式版本。

1. 安装 **Fabric Loader 0.20.1+**（Minecraft **26.2**）。
2. 将 [Fabric API](https://modrinth.com/mod/fabric-api)（`0.161.0+26.2` 或更新）放入 `mods/`。
3. 将构建产物 `build/libs/scpmod-0.1.0.jar` 放入 `mods/`。

## 开发与构建

构建脚本通过环境变量定位工具链（不写死本机路径）：

```powershell
$env:JAVA_HOME        = '<JDK 25 路径>'
$env:GRADLE_USER_HOME = '<Gradle 缓存路径>'
$env:SCPMOD_GRADLE    = '<Gradle 9.8.2 安装目录>'
```

首次下载依赖如需代理，自行设置 `JAVA_TOOL_OPTIONS`（例如 SOCKS5 / HTTP 代理）。

```powershell
# 构建
powershell -ExecutionPolicy Bypass -File scripts\build.ps1

# 启动开发服务器
powershell -ExecutionPolicy Bypass -File scripts\run-server.ps1

# 无头自检（离线；默认超时 720 秒）
powershell -ExecutionPolicy Bypass -File scripts\selftest.ps1
# 需要联网拉依赖时：
powershell -ExecutionPolicy Bypass -File scripts\selftest-online.ps1
```

**无头自检说明**：脚本用唯一运行 ID 在隔离目录 `build/selftest/<runId>` 启动开发服务器（仅监听 `127.0.0.1` 随机端口），复制已有的 `run/eula.txt`（不创建、不修改），只结束本次拉起的子进程，不会清理你的 `run/`、日志或其他 Java 进程。Java 侧逐项输出检查结果并以唯一的 `RESULT PASS` / `RESULT FAIL` 收尾后主动停服。检查项包括：模块框架接线、休谟常量与维度基础值、红现实维度注册、红现实地形与虫洞可达、断颈伤害类型、配置读写隔离与旧值迁移、站点结构与蓝图、收容功能已停用，以及本轮新增的休谟信号映射、自然底噪（确定性/有界/平滑/群系表）、异常区域计算与存档往返、新方块/物品注册、两份配方已加载、探测器真实放置采样与红石/比较器输出、管理员区域覆盖采样与重叠拦截、雾色参考基准与偏离规则、SCP-3001 视觉属性（维度雾/天空色 + 原点群系天空色为黑）、离开红现实的自身休谟阈值（检查 19 项）。

技术栈：Fabric Loader 0.20.1 / Fabric API 0.161.0+26.2 / Loom 1.19-SNAPSHOT（`gradle.properties`）/ Gradle 9.8.2 / JDK 25。

## 命令

| 命令 | 说明 |
|---|---|
| `/scp status` | 事件阶段（当前恒为空闲 `IDLE`，兼容保留）/ SCP 数量 / 收容功能 `disabled` |
| `/scp stats` | 历史统计（触发 / 再收容 / 强制终止 / 脱逃秒数；当前停用后不再增长） |
| `/scp event start` / `stop` | 已停用，提示收容功能暂时停用 |
| `/scp anomaly clear` | 清除当前维度的活动 173 雕像 |
| `/scp station build` | 在玩家脚下生成一个收容站点（调试） |
| `/scp unit set <scp>` / `empty` | 设置视线所指收容单元的内容（调试） |
| `/scp give <物品>` | 给予物品：`scp_500`（可接数量 1~59）/ `scp_005` / `scp_006_bucket` / `scp_006_bottle` / `scp_document` / `kant_counter` / `lss_panel` / `scranton_anchor` / `hume_detector` / `beryllium_bronze` / `broken_entry` / `lss_device` / `wormhole` |
| `/scp look` | 查看视线所指方块坐标 |
| `/scp document` | 收录全部 SCP 到档案 |
| `/scp scps` | 列出已注册的 SCP |
| `/scp reload` | 热重载全部配置；任一项失败会提示失败并保留原配置 |
| `/scp hume` | 查看服务端权威的环境 / 自身休谟 |
| `/scp hume set <值>` | 设置自身休谟（0~2000） |
| `/scp hume reset` | 自身休谟重置为 100 |
| `/scp hume ambient <值>` | 临时覆盖当前维度环境休谟（0~2000） |
| `/scp hume health <玩家> <基准值>` | **旧存档修复**：把目标玩家的 `MAX_HEALTH` 基础值改回指定值并清除休谟修饰符（1~1024） |
| `/scp humes_region add <目标值> <最小半径> <最大半径> [坐标]` | 创建自定义异常区域（管理员）。中心省略时取执行者所在方块；坐标可用 `x y z` 或 `~ ~ ~`。半径单位为方块格，球面距离；最小半径内恒为目标绝对休谟值，最小~最大半径之间线性渐变回自然值；与同维度现有区域重叠时报错且不创建。永久写入存档（`data/scpmod_hume_regions.dat`），手动删除。 |
| `/scp humes_region list` | 列出全部自定义异常区域（编号 / 维度 / 中心 / 目标值 / 半径）。 |
| `/scp humes_region remove <编号>` | 按列表编号删除一个区域。 |
| `/scp humes_region clear` / `clear all` | 清除当前维度 / 全部维度的自定义区域。 |
| `/scp enter3001` / `leave3001` | 进入 / 离开 SCP-3001（`leave` 回到主世界出生点并给 60 秒缓冲；不在红现实时无效） |

> 需要管理员权限（权限等级 2）；`/scp hume` 系列与 `give` 也可控制台使用（需要玩家上下文的除外）。

## 配置

配置文件位于 `config/`。写入采用「临时文件 + 原子替换」；解析或校验失败时保留当前运行实例与原文件，不会覆盖坏文件；`/scp reload` 返回失败结果。

### `scpmod.json`（框架开关）

| 字段 | 默认 | 说明 |
|---|---|---|
| `breachEventsEnabled` | `true` | **兼容保留，当前不生效**（收容突破已停用） |
| `environmentalTriggerChance` | `0.02` | **兼容保留，当前不生效** |
| `debugLogging` | `false` | 调试日志 |

### `scpmod-events.json`（事件时序）

| 字段 | 默认 | 说明 |
|---|---|---|
| `breachWarningSeconds` | `30` | 预警秒数（当前不生效） |
| `containedDisplaySeconds` | `5` | 再收容提示停留时长（当前不生效） |
| `eventsEnabled` | `true` | **兼容保留，当前不生效** |

### `scpmod-anomalies.json`（异常行为，173 仍生效）

| 字段 | 默认 | 说明 |
|---|---|---|
| `observationFovDegrees` | `100` | 判定“在屏幕上”的视场角 |
| `viewDistance` | `40` | 观察/追踪距离 |
| `closeRangeObserved` | `3` | 该距离内视为被观察 |
| `maxStep` | `12` | 每 tick 最大移动距离 |
| `killRange` | `2.5` | 攻击距离 |
| `neckSnapDamage` | `1000` | 断颈伤害 |
| `ignoreCreativePlayers` | `true` | 是否忽略创造模式玩家 |
| `respawnProtectionSeconds` | `5` | 重生保护秒数 |
| `attackCooldownTicks` | `20` | 攻击冷却 |
| `ambientWarningRange` | `32` | 氛围提示范围（格） |
| `ambientWarningHysteresis` | `4` | 氛围提示迟滞 |
| `ambientMessagesEnabled` | `true` | 是否显示氛围小标题 |

### `scpmod-hume.json`（休谟系统）

| 字段 | 默认 | 说明 |
|---|---|---|
| `configVersion` | `1` | 配置版本；旧文件无版本且 `scp3001Hume = 3.2` 时自动迁移为 `0.032` 并写出 `.bak` 备份 |
| `assimilateRate` | `0.012` | 自身休谟趋近环境的基础速率 |
| `maxRate` | `0.35` | 单次趋近上限（防止瞬移） |
| `harmThreshold` | `40` | 自身休谟低于此值开始削减血量上限 |
| `minHealthRatio` | `0.15` | 血量上限最低比例（15%，不会归零） |
| `collapseRatio` | `40` | 崩断死亡：`环境 / 自身 ≥ 此比值` 即死亡 |
| `lowZoneThreshold` | `50` | 环境休谟低于此值视为低休谟区：不削血量上限 |
| `scp3001Hume` | `0.032` | SCP-3001 的环境休谟（生效） |
| `anchorRadius` | `32` | 现实锚作用半径（核心 6 格固定 100，向外线性过渡） |
| `showHud` | `true` | 是否显示休谟 HUD |
| `hudRequiresKantCounter` | `true` | HUD 是否要求玩家身上带有康德计数器才显示（`false` 则只看 `showHud`） |

> **休谟说明**
>
> - 设定基准：普通人自身 / 环境 = **100**；低级现实扭曲者约 75-80 / 130-150；4 级约 500；5 级 860-900。
> - 各维度基础环境：主世界 **100**、下界 **75**、末地 **50**（距原点 1000 格内；1000～3000 格线性衰减到 **12**）、SCP-3001 **0.032**。
> - **自然底噪**：维度基础值 × 群系乘数 × 空间波动因子。群系多数只有微幅差异（海洋/河流约 ×0.96、常见陆地约 ×1.02），少数明显偏低（蘑菇岛 ×0.82、深暗之域 ×0.78），另有苔藓洞穴 ×1.08 等；空间波动是确定性的平滑噪声（约 ±6%，偶发尖峰可到约 ±24%），平时接近基准、偶有起伏，不会出现硬边。
> - **优先级**：维度基础值 → 自然底噪 → 管理员区域（区域内覆盖自然值，区域外才用自然值）→ SCP-3001 虫洞安全区（不低于 30）→ 现实锚（往 100 拉）。
> - **雾色参考基准**：取维度的自然基础值（主世界 100 / 下界 75 / 末地主岛 50），不受 `/scp hume ambient` 临时覆盖影响；SCP-3001 固定按 100 参考以保持红雾。偏离在 ±4% 内不染色；低于基准最多 80% 偏离达到满红，高于基准约 254% 偏离达到满蓝。末地主岛（约 50）属于该维度自然值，不再被染红；末地外岛（约 12）低于末地基准，会明显偏红。服务端把该参考值与读数一起同步给客户端。
> - 虫洞周围 8 格：环境休谟抬高到 **30**（且是崩断安全区）；现实锚：核心 6 格恒 **100**，向外线性过渡到 `anchorRadius`。
> - **现实锚**：多个锚的作用范围重叠时取最强（max）；锚不消耗能源。
> - **探测器**：环境休谟 0~1000 线性映射到红石/比较器 0~15（四舍五入），超过 1000 固定 15。
> - **同化**：`差值 = 环境 - 自身`；`速率 = min(maxRate, assimilateRate × (1 + |差值| / 40))`；`自身 += 差值 × 速率`（每 20 tick 一次）。自身只是无限贴近环境，永不真正到达。
> - **死亡**：同化前判定。自身休谟 **≤ 0** → 被同化死亡；**环境 / 自身 ≥ collapseRatio（40）** → 崩断死亡。虫洞安全区、现实锚核心、归返/重生后的 60 秒缓冲期内**豁免崩断**。死亡后自身休谟重置为 **100**。
> - **血量上限**：自身休谟 ≥ 40 不削减；低于 40 时按 `15% + 85% × 休谟 / 40` 线性下降，最低 15%。用**临时属性修饰符**实现，不写入存档，不污染 `MAX_HEALTH` 基础值；低休谟区（环境 < 50）与归返缓冲期内不削。创造/旁观/死亡状态不参与同化并保持完整上限。
> - 旧版本曾直接改基础值，若你的旧存档血量已被削，请管理员执行 `/scp hume health <玩家> <基准值>` 修复（例如 20）。
> - 休谟数值由服务端计算并同步给客户端（含雾色参考基准）；HUD、康德计数器与 `/scp hume` 读数一致。HUD 在 `showHud=true` 时常驻，方便随时对比自身与环境。
> - **离开红现实的阈值**：回到主世界后环境休谟约为 100；若 `100 / 自身休谟 ≥ collapseRatio（40）`（即自身 ≤ 2.5），此时传送回现实会立刻崩断死亡。因此虫洞/`/scp leave3001` 会拒绝传送并提示：留在虫洞附近（环境 30）缓慢提升自身休谟，恢复后再离开。自身休谟过低时每 8 秒也会在红现实内给出一次同样的提示。

### `scpmod_stats.json`

历史事件统计：触发 / 再收容 / 强制终止 / 脱逃秒数。读取失败时不会覆盖原文件。收容事件停用期间不再增长。

## 内容 ID 速查

| 类型 | ID |
|---|---|
| 方块 | `scpmod:containment_unit`、`scpmod:terminal`、`scpmod:lss_device`、`scpmod:broken_entry`、`scpmod:wormhole`、`scpmod:scranton_anchor`、`scpmod:hume_detector`、`scpmod:lss_panel`、`scpmod:scp_006` |
| 物品 | `scpmod:containment_unit`、`scpmod:terminal`、`scpmod:lss_panel`、`scpmod:scranton_anchor`、`scpmod:hume_detector`、`scpmod:beryllium_bronze`、`scpmod:broken_entry`、`scpmod:lss_device`、`scpmod:wormhole`、`scpmod:kant_counter`、`scpmod:scp_document`、`scpmod:scp_005`、`scpmod:scp_500`、`scpmod:scp_006_bucket`、`scpmod:scp_006_bottle`、`scpmod:scp_131_spawner`、`scpmod:scp_173_spawner` |
| 配方 | `scpmod:beryllium_bronze`（无序 4 铜锭 + 4 绿宝石）、`scpmod:scranton_anchor`（有序 5 铍青铜 + 钻石 + 红石块） |
| 实体 | `scpmod:scp_173`、`scpmod:scp_131` |
| 流体 | `scpmod:scp_006`、`scpmod:scp_006_flowing` |
| 状态效果 | `scpmod:scp500_resistance` |
| 维度 | `scpmod:scp_3001`（维度类型 `scpmod:scp_3001`） |
| 结构 | `scpmod:scp_jigsaw_station`、`scpmod:scp_006_lake` |
| 伤害类型 | `scpmod:neck_snap` |

## 模组兼容

SCP-500 的清除逻辑提供三层兼容手段：

1. **原版分类**：自动清除 `HARMFUL` 分类的效果，覆盖绝大多数模组的负面效果。
2. **数据包标签** `scpmod:curable_effects`：

   ```json
   {
     "replace": false,
     "values": ["othermod:radiation", "othermod:infection"]
   }
   ```

3. **公开事件** `com.scpmod.api.Scp500Events.CURE`：

   ```java
   Scp500Events.CURE.register((player, resistant) -> MyInfectionData.clear(player));
   ```

适用于用自定义数据（而不是 MobEffect）表示“疾病/感染”的模组。

SCP-005 也提供 `com.scpmod.api.Scp005Events` 供其他模组接入自定义锁，以及方块标签 `scpmod:key_openable`。

## 项目结构

```
src/main/java/com/scpmod/
├─ ScpMod.java              入口：配置、注册、生命周期事件
├─ api/                     公开 API（Scp500Events / Scp005Events）
├─ block/                   方块：收容单元、终端、LSS 面板、LSS 稳定器、现实锚、红现实入口/虫洞、不老泉液体、方块基类
│  └─ entity/               方块实体：收容单元、终端、现实锚（持久化激活状态）
├─ command/                 /scp 命令
├─ config/                  JsonConfig 基类 + 框架/事件/异常/休谟配置（原子读写、迁移、隔离自测）
├─ content/                 注册表（方块/物品/实体/流体/声音/效果/创造栏/结构）
├─ dimension/               SCP-3001 维度 key
├─ effect/                  自定义状态效果
├─ entity/                  Scp173Entity / Scp131Entity
├─ event/                   异常控制器（按维度隔离）、休谟处理器、SCP-3001 处理与 ticker、红现实限制、统计、旧事件兼容壳
├─ fluid/                   SCP-006 流体实现
├─ hume/                    Hume / HumeField（含现实锚/虫洞/末地梯度）/ PlayerHume / HumeSyncPayload
├─ item/                    SCP-173/131 生成器、SCP-500/005/006、档案、康德计数器
├─ scp/                     SCP 注册表 + ScpModule 模块系统 + ScpIds + ScpArchiveData
│  └─ module/               各 SCP 的模块实现（新增 SCP 只需写一个）
├─ registry/                Registrar：方块/物品/声音统一注册
├─ util/                    TickedHandler/TickRegistry、PlayerTicker、PlayerStateStore
└─ structure/               Jigsaw 站点、不老泉结构、调试蓝图、无头自检 StructureDiagnostics
src/client/java/com/scpmod/client/
├─ hud/HumeHud.java         休谟 HUD（显示服务端同步值）
├─ model/                   26.2 实体模型（173 / 131）
├─ render/                  26.2 渲染器（submit / RenderState）
└─ screen/ScpArchiveScreen  SCP 档案界面（索引 + 详情 + 使命宣言 + 173 3D 预览）
src/main/resources/
├─ assets/scpmod/           贴图、模型、语言、声音、GUI
└─ data/scpmod/             结构、模板池、维度、维度类型、伤害类型、标签
```

## 文档与工具

| 路径 | 说明 |
|---|---|
| `docs/ADDING_AN_SCP.md` | **如何新增一个 SCP**（模块系统、tick、配置、常见坑、检查清单） |
| `docs/templates/ExampleScpModule.java.txt` | 新 SCP 模块模板（可直接复制） |
| `TESTING.md` | 测试方法（部分内容较旧，以本 README 与脚本实际行为为准） |
| `docs/ASSETS.md` | 材质/模型添加指南（方块、物品、Blockbench） |
| `docs/BLOCKBENCH_ENTITY.md` | 用 Blockbench 制作实体模型并接入 26.2 渲染管线 |
| `docs/labels/` | 批量生成的 SCP 收容室标牌样例 |
| `tools/gen_scp_label.py` | 按 JSON 配置批量生成统一风格的 SCP 标牌 |
| `tools/labels.example.json` | 标牌生成配置示例 |
| `memory/` | 决策、进度、错误记录（本地，不入库） |

## 已知限制 / 路线图

**已知限制**

- **收容突破 / 预警 / 再收容暂时停用**：`BreachEventManager` 仅保留兼容壳（恒为空闲、所有启动/收容调用返回 false）；终端、收容单元与万能钥匙的收容类交互改为提示「已暂时停用」。站点生成、查看、取样、历史统计与独立 173 不受影响。
- 收容突破停用期间，**不再有任何途径通过收容单元生成 173**，请用生成器物品。
- SCP-3001 入口为 `C 类破碎入口` 方块或 `LSS 稳定器`；返回方式是在隐形地面上步行找到 3 个虫洞之一（LSS 面板只读日志，不提供出口）。旧版存档中停留在 Y>8 高处的玩家会在加入时被移到 Y=1 地面。
- 红现实内的物品腐坏只作用于存活的生存/冒险玩家；反胃只在自身休谟 ≤ 50 时出现；创造/旁观不受负面效果影响。
- 音效字幕需要在 `选项 → 音乐和声音 → 显示字幕` 中开启。
- SCP-500 / 005 / 006 / 131 未接入站点战利品箱；目前通过创造栏、`/scp give` 或收容单元取样获取。
- 26.2 的实体渲染 API 较新，升级 Minecraft 版本时需要重新核对渲染管线。
- 暂无 GameTest 自动化测试；当前使用无头自检（`scripts/selftest.ps1`）+ 实机验证。
- `TESTING.md` 中关于收容事件与旧自检的说明已过时，后续可同步更新。

**路线图**

- [x] SCP-006 不老泉（液体 + 生成 + 水桶/水瓶）
- [x] SCP-005 万能钥匙（开锁 + 开启传送门）
- [x] SCP-131 眼豆（跟随 + 看守 173）
- [x] SCP 档案图鉴（索引式 GUI + 自动记录）
- [x] 休谟系统（双层 + 康德计数器 + 现实锚 + HUD + 临时修饰符血量上限）
- [x] SCP-3001 红现实（自定义维度 + 可行走地面 + 回程虫洞 + LSS 面板 + 斯克兰顿日志）
- [x] 模块化 ScpModule 框架与开发文档
- [ ] 收容突破恢复：按 SCP 分派突破行为、按维度隔离事件（当前整条链路停用）
- [ ] 更多 SCP（如 096 / 895 等）
- [ ] GameTest 自动化测试
- [ ] 收容室挂牌方块（使用 `tools/gen_scp_label.py` 的贴图）

## 许可与致谢

- 本项目为**非官方粉丝作品**，与 SCP 基金会无隶属关系。
- SCP 系列设定、名称与相关文本来自 [SCP 基金会](https://scp-wiki-cn.wikidot.com/)，遵循 **CC BY-SA 3.0** 协议。
- 本项目代码与自制美术资源版权归项目作者；使用或分发 SCP 相关设定时请遵守 CC BY-SA 3.0。
- 感谢 Fabric / Fabric API、Blockbench、以及 SCP 社区。
