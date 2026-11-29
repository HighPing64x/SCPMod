# 如何新增一个 SCP

> 面向：想给 SCPMod 增加新异常的人。
> 目标：**只写一个模块类 + 在注册表加一行**，其余由框架自动接线。

---

## 0. 三分钟速览

新增 SCP-999 的完整改动：

1. `scp/ScpIds.java` 加常量 `SCP_999 = "scp_999"`
2. 新建 `scp/module/Scp999Module.java`（实现 `ScpModule`）
3. `scp/ScpRegistry.java` 的 `bootstrap()` 加一行 `ScpModules.register(new Scp999Module());`
4. 语言文件加 `scp.scpmod.scp_999` 和 `scp.scpmod.scp_999.desc`

完成。档案、`/scp scps`、收容单元战利品都会自动认识它。

---

## 1. 框架分层

```
scp/ScpModule.java        一个 SCP 的声明（id/等级/内容/事件/tick/战利品）
scp/ScpModules.java       模块登记处：自动接进注册表、tick、战利品
scp/ScpRegistry.java      定义表（名称/描述/等级），由 ScpModules 自动填充
scp/ScpIds.java           所有 SCP 的 id 常量（杜绝字符串拼错）
scp/module/               各 SCP 的模块实现

util/TickedHandler.java   服务端 tick 处理器接口
util/TickRegistry.java    tick 调度表（自动节流、异常隔离）
util/SimpleTicker.java    用 lambda 快速造 TickedHandler
util/PlayerTicker.java    遍历在线玩家（全部 / 跳过旁观 / 只生存）
util/PlayerStateStore.java 按玩家存运行时状态
util/PlayerStates.java    所有状态表的登记处（断线统一清理）

config/JsonConfig.java    JSON 配置基类（load/save/sanitize 统一）
registry/Registrar.java   方块 / 物品 / 声音注册辅助
block/ScpBlock.java       无 BlockEntity 方块的基类（免写 MapCodec 样板）
```

---

## 2. 步骤一：加 id 常量

`src/main/java/com/scpmod/scp/ScpIds.java`

```java
public static final String SCP_999 = "scp_999";
```

> 之后所有地方都用 `ScpIds.SCP_999`，不要写字符串字面量，避免改名时漏改。

---

## 3. 步骤二：写模块类

`src/main/java/com/scpmod/scp/module/Scp999Module.java`

最小实现（只有一个物品的 Safe 级异常）：

```java
package com.scpmod.scp.module;

import com.scpmod.content.ModItems;
import com.scpmod.scp.ScpIds;
import com.scpmod.scp.ScpModule;

import net.minecraft.world.item.ItemStack;

public final class Scp999Module implements ScpModule {
    @Override
    public String id() {
        return ScpIds.SCP_999;
    }

    @Override
    public String classification() {
        return "Safe";          // Safe / Euclid / Keter / Thaumiel
    }

    @Override
    public int threat() {
        return 1;               // 1 = 低，5 = 极高
    }

    @Override
    public ItemStack loot() {
        return new ItemStack(ModItems.SCP_999);
    }
}
```

### ScpModule 的全部可覆写方法

| 方法 | 默认值 | 说明 |
|---|---|---|
| `id()` | 必填 | 不带命名空间的 id |
| `classification()` | `"Safe"` | 收容等级 |
| `threat()` | `1` | 威胁等级 1~5 |
| `nameKey()` | `scp.scpmod.<id>` | 名称翻译键 |
| `descriptionKey()` | `<nameKey>.desc` | 描述翻译键 |
| `registerContent()` | 空 | 注册它自己的物品/方块/实体 |
| `registerEvents()` | 空 | 挂 Fabric 回调（右键、破坏等） |
| `tickers()` | 空列表 | 需要周期性 tick 时返回 |
| `loot()` | `ItemStack.EMPTY` | 从收容单元取样得到的物品；空 = 不可取样 |

---

## 4. 步骤三：在注册表登记

`src/main/java/com/scpmod/scp/ScpRegistry.java`

```java
public static void bootstrap() {
    ScpModules.register(new Scp173Module());
    // ...
    ScpModules.register(new Scp999Module());   // ← 只加这一行
}
```

`ScpModules.register` 会自动完成：

1. 向 `ScpRegistry` 登记定义（档案 GUI / `/scp scps` 立刻可见）
2. 调用 `registerContent()`
3. 调用 `registerEvents()`
4. 把 `tickers()` 注册进 `TickRegistry`
5. 把 `loot()` 接进收容单元取样表

---

## 5. 步骤四：注册内容（物品 / 方块 / 实体）

### 物品

```java
// content/ModItems.java
public static final Item SCP_999 = registerItem("scp_999",
        properties -> new Scp999Item(properties.stacksTo(1)));
```

`registerItem` 内部走 `Registrar.item`，已处理 26.2 必须的 `Properties.setId(...)`。

### 方块

普通方块（无 BlockEntity）继承 `ScpBlock`，**完全不用写 MapCodec 样板**
（`Block` 自身已提供具体实现）：

```java
public class Scp999Block extends ScpBlock {
    public Scp999Block(BlockBehaviour.Properties properties) {
        super(properties);
    }
}
```

```java
// content/ModBlocks.java
public static final Block SCP_999 = register("scp_999", Scp999Block::new,
        BlockBehaviour.Properties.of().strength(3.0F).sound(SoundType.STONE));
```

需要 BlockEntity 的，照旧继承 `BaseEntityBlock`。

### 实体

`content/ModEntities.java` 里按现有 `SCP_173` 的写法加即可（注意 `.build(ResourceKey.create(...))` 与 `FabricDefaultAttributeRegistry.register`）。

---

## 6. 步骤五：需要周期性逻辑 → TickedHandler

**不要**再自己写 `private static int counter` 和 `% 20`。用：

```java
@Override
public List<TickedHandler> tickers() {
    return List.of(
        SimpleTicker.of("scp999_contact", 20, Scp999Handler::tick)   // 每 20 tick
    );
}
```

如果需要更复杂的处理器，直接实现接口：

```java
public final class Scp999Ticker implements TickedHandler {
    @Override public String id() { return "scp999_tick"; }
    @Override public int intervalTicks() { return 5; }
    @Override public void tick(MinecraftServer server) { ... }
}
```

`TickRegistry` 会保证：
- 按 `intervalTicks` 自动节流（1 = 每 tick）
- 单个处理器抛异常不会影响其他处理器
- 同一个 id 重复注册会告警而不是静默覆盖

遍历玩家请用 `PlayerTicker`：

```java
PlayerTicker.forEachPlaying(server, player -> { ... });  // 跳过旁观
PlayerTicker.forEachSurvival(server, player -> { ... }); // 只生存/冒险
```

---

## 7. 步骤六：需要按玩家存状态 → PlayerStateStore

```java
private static final PlayerStateStore<Integer> COUNTERS = PlayerStates.create();
```

支持 `get / getOrDefault / put / computeIfAbsent / merge / remove / contains / clear / view`。

> **必须**用 `PlayerStates.create()` 创建。这样玩家断线时 `PlayerStates.forget(uuid)`
> 会自动清理，不会留下 UUID 泄漏。

---

## 8. 步骤七：需要配置 → JsonConfig

```java
public final class Scp999Config extends JsonConfig<Scp999Config> {
    private static Scp999Config instance = new Scp999Config();

    public double someField = 1.0;

    private Scp999Config() {}

    public static Scp999Config get()    { return instance; }
    public static void load()           { instance.loadFromDisk(); }
    public static void save()           { instance.saveToDisk(); }

    @Override public String fileName() { return "scpmod-scp999.json"; }
    @Override protected Scp999Config self() { return instance; }
    @Override protected void replace(Scp999Config loaded) { instance = loaded; }
    @Override protected void sanitize() { someField = clamp(someField, 0.0, 10.0, 1.0); }
}
```

然后在 `ScpMod.onInitialize` 里加 `Scp999Config.load();`，并在 `/scp reload` 里一并重载。

---

## 9. 步骤八：语言与资源

### 语言（`assets/scpmod/lang/zh_cn.json` 与 `en_us.json`，**两边都要加**）

```json
"scp.scpmod.scp_999": "SCP-999 名称",
"scp.scpmod.scp_999.desc": "描述……",
"item.scpmod.scp_999": "物品名",
"block.scpmod.scp_999": "方块名"
```

### 资源文件（缺一个就会显示紫黑格）

- 物品：`assets/scpmod/items/<id>.json` + `assets/scpmod/models/item/<id>.json` + `textures/item/<id>.png`
- 方块：`assets/scpmod/blockstates/<id>.json` + `models/block/<id>.json` + `items/<id>.json`

> 26.2 的 `items/<id>.json` 是**物品模型定义**（`{"model":{"type":"minecraft:model","model":"..."}}`），
> 缺它物品会渲染成紫黑格。

---

## 10. 常见坑（都踩过）

| 症状 | 原因 | 解法 |
|---|---|---|
| 紫黑格物品 | 缺 `assets/scpmod/items/<id>.json` | 补物品模型定义 |
| 方块一放下就崩 | `Properties` 没 `setId` | 用 `Registrar.block` / `registerBlockItem` |
| tick 逻辑完全不跑 | 忘了在 `tickers()` 里返回 | 检查模块的 `tickers()` |
| 同一个 id 注册两次 | 两个模块 id 相同 | `ScpModules.register` 会抛异常，检查 id |
| 玩家死亡后反复死亡 | 血量上限被算成 0 | 用比例且设下限，参考 `HumeHandler.applyHealthCap` |
| 重启后状态没了 | 用了普通 Map | 改用 persistent Attachment 或 `PlayerStateStore`（运行时） |
| 客户端没收到数值 | 只用了 `syncWith` | 发自定义 payload，参考 `HumePayload` |
| 音效没声音 | `sounds.json` 结构错 | `{"事件":{"sounds":[{"type":"event","name":"minecraft:..."}]}}` |

---

## 11. 提交前检查清单

- [ ] `ScpIds` 加了常量
- [ ] 模块类的 `id()` 与 `ScpIds` 一致
- [ ] `ScpRegistry.bootstrap()` 里登记了
- [ ] 中英文语言键都加了
- [ ] 物品/方块资源 json 与贴图齐了
- [ ] `gradle --offline build` 通过
- [ ] `scripts/selftest.ps1` 通过（会验证结构/事件/休谟/维度）
- [ ] 更新 README 的「已实现内容」与「内容 ID 速查」

---

## 12. 参考实现

按复杂度递增阅读：

| 模块 | 展示了什么 |
|---|---|
| `Scp005Module` | 最小模块：只有 id + 分类 + 战利品 |
| `Scp500Module` | 随机数量战利品 |
| `Scp006Module` | `registerEvents()` + `tickers()` |
| `Scp3001Module` | 自定义 ticker 类 + 维度限制事件 |
| `Scp173Module` | 行为完全由框架级 `AnomalyController` 驱动（无 ticker） |
