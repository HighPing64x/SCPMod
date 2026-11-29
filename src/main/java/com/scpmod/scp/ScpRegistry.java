package com.scpmod.scp;

import com.scpmod.ScpMod;
import com.scpmod.scp.module.Scp005Module;
import com.scpmod.scp.module.Scp006Module;
import com.scpmod.scp.module.Scp131Module;
import com.scpmod.scp.module.Scp173Module;
import com.scpmod.scp.module.Scp3001Module;
import com.scpmod.scp.module.Scp500Module;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Code-level SCP registry (D23): new anomalies are registered here by adding a definition. */
public final class ScpRegistry {
	private static final Map<Identifier, ScpDefinition> REGISTRY = new LinkedHashMap<>();

	private ScpRegistry() {
	}

	/**
	 * 登记全部 SCP 模块。
	 *
	 * <p>**新增一个 SCP 只需要在这里加一行**，其余（定义/事件/tick/战利品）由
	 * {@link ScpModules#register} 自动接线。详见 docs/ADDING_AN_SCP.md。
	 */
	public static void bootstrap() {
		ScpModules.register(new Scp173Module());
		ScpModules.register(new Scp500Module());
		ScpModules.register(new Scp005Module());
		ScpModules.register(new Scp006Module());
		ScpModules.register(new Scp131Module());
		ScpModules.register(new Scp3001Module());
	}

	public static ScpDefinition register(ScpDefinition definition) {
		REGISTRY.put(definition.id(), definition);
		return definition;
	}

	public static ScpDefinition get(Identifier id) {
		return id == null ? null : REGISTRY.get(id);
	}

	public static ScpDefinition get(String id) {
		if (id == null || id.isEmpty()) {
			return null;
		}
		Identifier parsed = Identifier.tryParse(id);
		if (parsed == null) {
			return null;
		}
		ScpDefinition definition = get(parsed);
		if (definition != null) {
			return definition;
		}
		// 允许只传 path（例如 "scp_173"），默认补上 scpmod 命名空间。
		if ("minecraft".equals(parsed.getNamespace())) {
			return get(ScpMod.id(parsed.getPath()));
		}
		return null;
	}

	public static Collection<ScpDefinition> all() {
		return REGISTRY.values();
	}

	public static int size() {
		return REGISTRY.size();
	}

	/** Translation key for a stored scp id; unknown ids fall back to a generic key. */
	public static String nameKey(String id) {
		ScpDefinition definition = get(id);
		return definition == null ? "scp.scpmod.unknown" : definition.nameKey();
	}

	public static Component displayName(String id) {
		return Component.translatable(nameKey(id));
	}
}
