package com.scpmod.event;

import com.scpmod.content.ModItems;

import net.minecraft.world.item.ItemStack;

import java.util.Random;

/**
 * 站点战利品映射：从收容单元取样时按异常编号给对应道具。
 *
 * <p>对应原文：Safe 级异常可以自由取用（如 SCP-500 药片、SCP-005 钥匙、SCP-006 泉水）。
 * Euclid 级（如 SCP-173）不给物品——它们不是可携带的道具。
 */
public final class ScpLoot {
	private static final Random RANDOM = new Random();

	private ScpLoot() {
	}

	/** 返回该异常对应的战利品；不可取样时返回 null。 */
	public static ItemStack lootFor(String scpId) {
		if (scpId == null || scpId.isEmpty()) {
			return null;
		}
		String path = scpId.contains(":") ? scpId.substring(scpId.indexOf(':') + 1) : scpId;
		return switch (path) {
			case "scp_500" -> new ItemStack(ModItems.SCP_500, 1 + RANDOM.nextInt(3));
			case "scp_005" -> new ItemStack(ModItems.SCP_005);
			case "scp_006" -> new ItemStack(ModItems.SCP_006_BOTTLE, 1 + RANDOM.nextInt(2));
			case "scp_131" -> new ItemStack(ModItems.SCP_131_SPAWNER);
			default -> null;
		};
	}
}
