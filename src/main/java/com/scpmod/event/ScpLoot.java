package com.scpmod.event;

import com.scpmod.scp.ScpModules;

import net.minecraft.world.item.ItemStack;

/**
 * 站点战利品查询。
 *
 * <p>真正的映射由各 {@link com.scpmod.scp.ScpModule#loot()} 提供——
 * 新增 SCP 时不需要再来改这里。
 */
public final class ScpLoot {
	private ScpLoot() {
	}

	/** 返回该异常对应的战利品；不可取样时返回 null。 */
	public static ItemStack lootFor(String scpId) {
		if (scpId == null || scpId.isEmpty()) {
			return null;
		}
		ItemStack stack = ScpModules.loot(scpId);
		return stack.isEmpty() ? null : stack;
	}
}
