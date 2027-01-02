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

无头自检已覆盖 21 项（含探测器真实放置采样与红石/比较器输出、区域覆盖采样、三份配方加载、存档编解码往返、雾色参考基准与偏离规则、SCP-3001 视觉属性、离开红现实的自身休谟阈值、配方解锁进度与战利品表、调试覆盖精确性、虫洞恢复阈值联动、维护白名单、模拟重启后虫洞索引恢复与固定生成点不覆盖设备、自然底噪跨零点连续性扫描）；以下是客户端人工验收项：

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
| 29 | 生存模式合成康德计数器（` G / IRI / G`：2 铁锭、2 玻璃、1 红石） | 获得康德计数器；放进背包后 HUD 显示（无计数器时不显示） |
| 30 | 开启「限制合成规则」的新存档：获得铜锭、绿宝石后打开配方书；获得红石/玻璃后查看配方书 | 铍青铜、现实锚、康德计数器配方在获得对应材料后自动解锁（advancement：`scpmod:recipes/*`） |
| 31 | 生存模式合成现实锚/探测器后放错位置再挖掉 | 掉落实物本身，可回收（战利品表 `scpmod:blocks/scranton_anchor`、`scpmod:blocks/hume_detector`） |
| 32 | 探测器 → 石头 → 红石灯（强充能链路），用 `/scp hume ambient 100` 与 `1000` 切换 | 信号跨档时灯的亮/灭与探测器输出一致，不会不亮或卡在旧状态 |
| 33 | 打开探测器面板时改变环境（如 `/scp hume ambient 300`） | 面板显示的红石输出与紧邻的实际红石信号同步（刷新即时应用，不再相差最多 1 秒）；面板与红石同为 round(300/1000×15)=5 |
| 34 | 两人（或两个客户端）同时打开同一现实锚的面板，A 点切换 | B 的面板立刻反映新状态（已激活/未激活）；B 再点一次得到与显示一致的结果（不会误把 A 刚开的关掉） |
| 35 | 服务器重启后玩家留在 SCP-3001 内（正常地面高度） | 虫洞索引自动恢复：虫洞周围环境回升到 ≥30；贴洞/右键可离开；LSS 面板仍在原点旁（不再依赖高度异常触发 restore） |
| 36 | 在 SCP-3001 执行 `/setblock 5 1 0 scpmod:scranton_anchor`、`/setblock 5 1 1 scpmod:hume_detector` 后等待数秒 | 现实锚、探测器**不会被**自动维护删除；遗留的泥土/石头仍会被清理 |
| 37 | 在 SCP-3001 原点附近放遗留泥土/石头（或旧存档残留） | 约 1 秒内被清理（只清自然方块白名单：泥土/石头/深板岩/凝灰岩/砾石/沙子等） |
| 38 | `/scp hume ambient 1000` 后看 `/scp hume` 与世界内探测器 | 环境读数精确 1000（不再被自然底噪乘成 ~869）；红石实际输出 15；测试后用 `/scp hume ambient reset` 取消覆盖、确认读数回到自然值（含群系/底噪/末地距离梯度） |
| 39 | 把 `scpmod-hume.json` 的 `collapseRatio` 改成 3，`/scp reload` 后在 SCP-3001 自身休谟设为 1，待在虫洞附近 | 虫洞附近环境为 max(30, 150/3)=50；自身休谟回升到严格大于 33.33（> 100/3）后即可离开（不再出现合法配置下永远离开不了的死局）；自身为 30 时**仍会被拒绝**（100/30≈3.33 ≥ 3，代码正确） |
| 40 | 创造模式 `collapseRatio=3`、自身休谟 1 时右键虫洞 | 创造模式豁免离开阈值：直接返回主世界 |
| 41 | 自然底噪连续性：主世界任意相邻一格走动（或旧 bug 坐标附近：seed 12345、x=5→6、z=397） | 环境读数不再出现约 26% 的跳变（相邻格抽查最大约 2.1%，属平滑噪声正常范围；自检阈值 < 3%） |
| 42 | 退出世界再进入另一个世界 | 雾色动画复位、客户端缓存的休谟读数复位为 100（不会把上一个世界的环境读数带进来） |
| 43 | 跨维度锚面板：A 在主世界 (100,64,100) 开锚，B 在下界 (100,64,100) 开另一个锚；A 切换 | B 的面板不变（仍显示 B 自己锚的状态）；A 面板更新为自己的锚。B 切换时 A 也不受影响（数据包带维度 ID，只向同维度广播） |
| 44 | SCP-3001：在某虫洞位置 `/setblock <x> 1 <z> scpmod:scranton_anchor` 替换虫洞后，重启服务器/重新进入；以及 `/setblock 1 1 0 scpmod:hume_detector` 再 `/scp enter3001` | 现实锚/探测器保留不被覆盖：虫洞跳过被占位置另寻空位，仍凑够 3 个可离开的虫洞；LSS 面板位置被占用时不再强制替换 |
| 45 | 探测器→石头→红石灯亮着时直接挖掉探测器 | 红石灯立即熄灭，不卡亮（affectNeighborsAfterRemoval 两级邻居通知） |
| 46 | `/scp hume ambient 1000` 后再 `/scp hume ambient reset` | 提示已恢复自然休谟；`/scp hume` 与其他读数回到自然环境值（主世界约 100 ± 底噪；末地恢复 50 主岛与距离梯度）；雾色随之恢复 |
| 47 | 没有环境覆盖时直接 `/scp hume ambient reset` | 命令成功执行，读数保持自然值（无副作用） |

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
