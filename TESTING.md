# 如何测试 SCPMod

分四层：从最快的自动检查到最完整的人工验收。

## 0. 构建检查（秒级~分钟级）

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1
```

期望：`BUILD SUCCESSFUL`，产物 `build/libs/scpmod-0.1.0.jar`。
首次运行需要迷雾通代理（`<代理端口>`）下载 Minecraft/Fabric 依赖。

## 1. 无头自检（推荐每次改完都跑，约 2~5 分钟）

```powershell
powershell -ExecutionPolicy Bypass -File scripts\selftest.ps1
```

它启动开发用专用服务器（带 `-Dscpmod.selftest=true`），等日志出现下列标记后自动判 PASS/FAIL：

| 检查项 | 日志标记 | 含义 |
|---|---|---|
| structure generated in world | `scanned=... stone_bricks=N>0` | 世界生成路径真的产出了方块/方块实体 |
| event reached BREACHED | `event phase=BREACHED` | 事件状态机 WARNING→BREACHED |
| anomaly body spawned | `anomaly body spawned` | 突破时异常实体生成 |
| event re-contained | `event phase=CONTAINED` | 终端再收容闭环 |
| anomaly body removed | `anomaly body removed` | 再收容时实体移除 |
| neck_snap damage type loaded | `neckSnapDamageTypeLoaded=true` | 自定义伤害类型（死亡消息）已注册 |

日志位置：`run/logs/latest.log`、`selftest-console.log`。

> 注意：无头自检**无法验证**需要真实玩家的部分（注视冻结、瞬移贴脸、死亡消息文本、音效、Boss 条 UI）——那些在第 3 层。

## 2. 专用服务器 + 控制台（半自动）

```powershell
powershell -ExecutionPolicy Bypass -File scripts\run-server.ps1
```

在服务器控制台可执行（不需要玩家）：

| 命令 | 期望 |
|---|---|
| `/scp status` | 输出 `phase=... ticks=... scps=1 events=on` |
| `/scp stats` | 输出统计（全新世界为全 0） |
| `/scp scps` | `registered: scpmod:scp_173` |
| `/scp reload` | 重载 `config/scpmod.json` |

需要玩家的命令（`/scp event start`、`/scp station build`、`/scp unit set`）在控制台会报 `player only`，请在客户端里用。

## 3. 客户端人工验收清单（最完整）

```powershell
# 首次会下载约 200MB 客户端 assets，走迷雾通代理
$env:JAVA_TOOL_OPTIONS='-DsocksProxyHost=127.0.0.1 -DsocksProxyPort=9909 -Djava.net.preferIPv4Stack=true'
& '<Gradle 路径>\bin\gradle.bat' --no-daemon --console=plain runClient
```

进入世界（建议开创造 + 允许作弊），逐条验收：

| # | 操作 | 期望 |
|---|---|---|
| 1 | `/give @s scpmod:containment_unit`、`/give @s scpmod:terminal` | 拿到两个方块，可放置 |
| 2 | 右键收容单元 | 聊天栏提示「收容单元是空的」 |
| 3 | 右键终端 | 「终端已激活」/「已关闭」切换 |
| 4 | `/scp station build` | 脚下生成 17×8×17 站点（地板/墙/隔断/灯/2 收容单元/2 终端/铁栏牢房） |
| 5 | 右键站点里的收容单元 | 显示收容中：SCP-173 |
| 6 | 打掉一个**有内容**的收容单元 | Boss 条出现预警倒计时；到期后提示「SCP-173 已脱逃」 |
| 7 | 正对 SCP-173 保持盯视 | 它**完全不动** |
| 8 | 视线移开（转头/后退到墙后） | 它瞬间贴脸（12 格/tick），移动时有**石头脚步声** |
| 9 | 被贴近 | 死亡界面显示「<你的名字> 被 SCP-173 折断了颈部」 |
| 10 | `/scp event start` + 用已激活终端交互 | 事件转为 CONTAINED，Boss 条变绿 |
| 11 | `/scp stats` | `triggered/recontained` 数字增长，且重启后不丢（`config/scpmod_stats.json`） |
| 12 | 关闭服务端/客户端再进 | 站点结构仍在；已生成的区块不会新增结构（正常） |

## 3b. 新增行为参数（本轮 L3 反馈）

| 参数（config/scpmod-anomalies.json） | 默认 | 作用 |
|---|---|---|
| observationFovDegrees | **100** | 判定"在屏幕上"的视场角（不再是以准星命中为准） |
| closeRangeObserved | 3.0 | 该距离内只要在身前就算被观察（修复贴脸误判） |
| ignoreCreativePlayers | true | 创造模式玩家不作为目标、不追 |
| respawnProtectionSeconds | 5 | 重生后 5 秒内不作为目标（防刷人头） |
| maxStep / killRange / neckSnapDamage / attackCooldownTicks | 12 / 2.5 / 1000 / 20 | 位移速度、击杀距离、伤害、攻击冷却 |

| 参数（config/scpmod-events.json） | 默认 | 作用 |
|---|---|---|
| breachWarningSeconds | **30**（已从 60 调低） | 预警秒数 |
| containedDisplaySeconds | 5 | 再收容提示停留时长 |

## 3c. 本轮新增：休谟系统扩展 L3 验收清单

无头自检已覆盖 19 项（含探测器真实放置采样与红石/比较器输出、区域覆盖采样、两份配方加载、存档编解码往返、雾色参考基准与偏离规则、SCP-3001 视觉属性、离开红现实的自身休谟阈值）；以下是客户端人工验收项：

| # | 操作 | 期望 |
|---|---|---|
| 1 | 合成台：4 铜锭 + 4 绿宝石（任意摆位） | 产出 1 个铍青铜（`scpmod:beryllium_bronze`） |
| 2 | 合成台：` D / BBB / BRB`（B=铍青铜，D=钻石，R=红石块） | 产出 1 个斯克兰顿现实锚 |
| 3 | 放置现实锚，右键 | 打开面板：环境休谟、自身休谟、激活状态；无聊天栏「on」消息 |
| 4 | 面板点「切换开关」 | 状态变为已激活/未激活，聊天栏出现「现实锚已激活/已关闭」，环境读数变化（激活后核心为 100.0） |
| 5 | 把锚放在 `/scp hume ambient 30` 的区域旁，或在 SCP-3001 中激活 | 环境读数被拉回 100；多个锚重叠处取最强（数值连续，无断层） |
| 6 | 放置探测器，右键 | 打开面板：当前环境休谟、`红石输出 x / 15`、曲线与最低/最高/平均；曲线按 60 秒固定窗口从左到右绘制（不足 60 条右侧留空、不横向拉伸），相邻采样连成线；最新记录高亮；面板保持打开时数值每秒刷新 |
| 7 | 给探测器接红石灯/红石粉并观察 | 信号强度随环境休谟变化：0~1000 线性到 0~15，超过 1000 为 15（用 `/scp hume ambient 500` / `1000` / `1500` 验证约 8 / 15 / 15） |
| 8 | 探测器放置 1 分钟后重进世界 | 面板历史记录仍在（60 条以内），信号不归零 |
| 9 | `/scp humes_region add 30 4 12` | 以玩家为中心创建区域 #1；`list` 可见；玩家周围 4 格内 `/scp hume` 环境 = 30.0，12 格外回到自然值 |
| 10 | `/scp humes_region add 30 4 12 0 64 0` 后再 `/scp humes_region add 30 4 12 5 64 0` | 第二次提示与 #1（或已有区域）重叠，未创建 |
| 11 | `/scp humes_region add 300 8 24` 后用 `/scp hume ambient 30` 再删除区域 | 区域内覆盖为 300（叠加维度覆盖的结果），删除后回到维度/自然值 |
| 12 | 退出世界重进，`/scp humes_region list` | 区域仍在（持久化）；`remove <编号>` / `clear` / `clear all` 正常 |
| 13 | 进入 SCP-3001 | 雾色为**深红**（不再偏粉）；天空/背景不出现蓝色调；回到主世界后逐渐消退 |
| 14 | `/scp hume ambient 400` 后观察雾色 | 明显偏蓝（浓稠）；`/scp hume ambient 100` 后逐渐恢复 |
| 15 | 走到蘑菇岛 / 深暗之域（带康德计数器） | 环境读数明显低于周围（约 ×0.82 / ×0.78）；普通群系只有微幅波动；HUD 常驻显示，不随时隐现 |
| 16 | 创造/旁观模式站在异常环境 | 雾色仍随环境更新（不再只在生存/冒险同步）；带康德计数器时 HUD 也更新 |
| 17 | 进入末地主岛（原地 `/locate` 或正常流程） | 环境约 50，属末地自然值，**不应再被染成红雾**（保持末地原色） |
| 18 | 飞到末地外岛（距原点 >1000 格，环境约 12） | 低于末地基准（50），雾色明显偏红，比主岛更红 |
| 19 | 进入下界（环境约 75） | 属下界自然值，不再整体染红 |
| 20 | 打开创造模式物品栏「SCPMod：方块&杂项」，逐个悬停 | 所有物品显示正确中文名，不再出现 `item.scpmod.*` 原始键（本轮补齐了 `lss_panel`、`scranton_anchor`、`hume_detector`、`broken_entry`、`lss_device`、`wormhole` 的 `item.*` 译名） |
| 21 | 身上不带康德计数器查看左上角；再拿一个康德计数器 | 无计数器时 HUD 不显示；拿到计数器后 HUD 出现并常驻（`scpmod-hume.json` 的 `hudRequiresKantCounter=false` 可强制常显） |
| 22 | 打开探测器面板，等刷新几秒后连续按 Esc 二三十次（随机间隔） | 每次都能立刻关闭，关闭后不会再自己弹出来（原刷新回执会把刚关闭的面板重新打开） |
| 23 | 在 SCP-3001 靠近原点看旧世界遗留的泥土/石头块 | 进入后约 1 秒内被清理为空气；LSS 控制面板与 3 个虫洞保留（旧存档自愈） |
| 24 | 在 SCP-3001 玩家附近制造一处 Y=0 的空缺（如创造模式挖掉屏障）后走过去 | 约 1 秒内脚下屏障被补回，不会掉下去；若已掉到 Y<0，会被传送回原点地面并提示「你被拽回了地面」 |
| 25 | 在 SCP-3001 用 `/scp hume set 1` 后看聊天栏，再走向虫洞 | 约每 8 秒出现一次「自身休谟太低…去虫洞附近」提示；走进虫洞被拒绝并再次提示「留在虫洞附近缓慢提升休谟」，不会传送；站在虫洞附近等自身休谟升到 2.5 以上（HUD/计数器查看）后再进入即可返回 |
| 26 | 在 SCP-3001 `/scp hume set 3` 后立刻进虫洞 | 自身休谟 3 > 2.5 → 正常返回主世界（带 60 秒缓冲） |
| 27 | 创造模式（自身休谟 100）飞到虫洞正上方悬停 / 右键点击虫洞 | 约 1 秒内（或右键立即）返回主世界；走进/站上虫洞同样有效——不再只依赖碰撞盒进入方块触发 |
| 28 | 生存模式走到虫洞处 | 与之前一致：走进/站上立即返回主世界 |

## 4. 常见问题

| 现象 | 原因 / 处理 |
|---|---|
| `Could not resolve net.fabricmc...` / 下载卡住 | 迷雾通没开或端口变了：确认 9909/9910 在监听再去跑构建 |
| `requires at least Gradle 9.8.0` | 别用系统 Gradle 9.5.1，用脚本里指定的 `<Gradle 路径>` |
| 构建/启动特别慢、`Can't keep up!` | 内存压力：关掉 VS Code Java 扩展等；至少留 2~3GB 空闲内存 |
| `Address already in use: 25565` | 有残留服务端：`taskkill /F /IM java.exe` 后重跑 |
| 服务端提示 eula | 脚本已自动写 `run/eula.txt`；手动跑时检查该文件 |
| 死亡消息显示成 `death.attack.scpmod.neck_snap` | 语言文件未加载（确认构建包含 assets、客户端用对应语言） |

## 5. 计划中的自动化（尚未实现）

- `GameTest`：拆解收容单元→事件启动、终端再收容、站点生成断言；目标命令 `gradle runGametest`。
- 结构生成种子快照测试（固定 seed + 期望方块计数）。
