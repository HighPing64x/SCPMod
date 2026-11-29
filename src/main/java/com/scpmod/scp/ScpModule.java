package com.scpmod.scp;

import com.scpmod.util.TickedHandler;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * **一个 SCP 的完整描述**——新异常只需要写一个实现类。
 *
 * <p>框架会自动完成：
 * <ul>
 *   <li>向 {@link ScpRegistry} 登记定义（名称/描述/等级/威胁）；</li>
 *   <li>调用 {@link #registerContent()} 注册它自己的实体/物品/方块；</li>
 *   <li>调用 {@link #registerEvents()} 挂接 Fabric 回调；</li>
 *   <li>把 {@link #tickers()} 注册进 tick 调度表；</li>
 *   <li>把它加入收容单元的战利品表。</li>
 * </ul>
 *
 * <p>最小实现（只有一个物品的 Safe 级异常）：
 * <pre>{@code
 * public final class Scp999Module implements ScpModule {
 *     @Override public String id() { return ScpIds.SCP_999; }
 *     @Override public String classification() { return "Safe"; }
 *     @Override public ItemStack loot() { return new ItemStack(ModItems.SCP_999); }
 * }
 * }</pre>
 *
 * <p>然后只需在 {@link ScpRegistry#bootstrap()} 里加一行：
 * {@code ScpModules.register(new Scp999Module());}
 */
public interface ScpModule {
	/** 不带命名空间的 id，例如 {@code ScpIds.SCP_173}。 */
	String id();

	/** 收容等级：Safe / Euclid / Keter / Thaumiel。 */
	default String classification() {
		return "Safe";
	}

	/** 威胁等级（1 = 低，5 = 极高）。 */
	default int threat() {
		return 1;
	}

	/** 名称翻译键。 */
	default String nameKey() {
		return "scp.scpmod." + id();
	}

	/** 描述翻译键。 */
	default String descriptionKey() {
		return nameKey() + ".desc";
	}

	/** 注册本异常自己的内容（实体/物品/方块）。方块与物品在 Mod* 里静态注册过的可不实现。 */
	default void registerContent() {
	}

	/** 挂接 Fabric 事件回调（UseBlock / UseItem / 按键等）。 */
	default void registerEvents() {
	}

	/** 本异常需要被调度的 tick 处理器（可返回多个，不同间隔）。 */
	default List<TickedHandler> tickers() {
		return List.of();
	}

	/** 从收容单元取样时得到的物品；返回空表示不可取样。 */
	default ItemStack loot() {
		return ItemStack.EMPTY;
	}
}
