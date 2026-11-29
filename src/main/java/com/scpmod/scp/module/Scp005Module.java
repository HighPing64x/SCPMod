package com.scpmod.scp.module;

import com.scpmod.content.ModItems;
import com.scpmod.scp.ScpIds;
import com.scpmod.scp.ScpModule;

import net.minecraft.world.item.ItemStack;

/** SCP-005「万能钥匙」：Safe，可开锁与激活传送门。 */
public final class Scp005Module implements ScpModule {
	@Override
	public String id() {
		return ScpIds.SCP_005;
	}

	@Override
	public String classification() {
		return "Safe";
	}

	@Override
	public ItemStack loot() {
		return new ItemStack(ModItems.SCP_005);
	}
}
