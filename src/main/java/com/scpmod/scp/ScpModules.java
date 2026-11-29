package com.scpmod.scp;

import com.scpmod.ScpMod;
import com.scpmod.util.TickRegistry;
import com.scpmod.util.TickedHandler;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SCP 模块登记处：把 {@link ScpModule} 接入注册表、tick 调度与战利品表。
 *
 * <p>新增 SCP 的**唯一**入口就是这里：
 * <pre>{@code
 * ScpModules.register(new Scp999Module());
 * }</pre>
 */
public final class ScpModules {
	private static final Map<String, ScpModule> BY_ID = new LinkedHashMap<>();
	private static final List<ScpModule> ORDER = new ArrayList<>();

	private ScpModules() {
	}

	/** 登记一个模块（同时完成全部自动接线）。 */
	public static ScpModule register(ScpModule module) {
		String id = module.id();
		if (BY_ID.containsKey(id)) {
			throw new IllegalStateException("[scpmod] duplicate SCP module id: " + id);
		}
		// 先完成全部接线，最后才对外发布：任何一步抛异常都不会留下半个模块。
		module.registerContent();
		module.registerEvents();

		ScpRegistry.register(new ScpDefinition(
				ScpMod.id(id), module.nameKey(), module.descriptionKey(),
				module.threat(), module.classification()));

		for (TickedHandler ticker : module.tickers()) {
			TickRegistry.register(ticker);
		}

		// 对外可见（原子发布）
		BY_ID.put(id, module);
		ORDER.add(module);
		return module;
	}

	public static ScpModule get(String id) {
		if (id == null) {
			return null;
		}
		String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
		return BY_ID.get(path);
	}

	/** 只读视图，外部无法改坏注册表顺序。 */
	public static Collection<ScpModule> all() {
		return java.util.Collections.unmodifiableList(ORDER);
	}

	public static int size() {
		return ORDER.size();
	}

	/** 该 id 能否从收容单元取样（有战利品即可）。 */
	public static boolean lootable(String id) {
		ScpModule module = get(id);
		return module != null && !module.loot().isEmpty();
	}

	/** 取战利品；不可取样时返回空栈。 */
	public static ItemStack loot(String id) {
		ScpModule module = get(id);
		return module == null ? ItemStack.EMPTY : module.loot();
	}
}
