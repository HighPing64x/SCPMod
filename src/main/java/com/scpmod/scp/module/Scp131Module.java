package com.scpmod.scp.module;

import com.scpmod.content.ModItems;
import com.scpmod.scp.ScpIds;
import com.scpmod.scp.ScpModule;

import net.minecraft.world.item.ItemStack;

/** SCP-131「眼豆」：Safe，跟随玩家并可看守 SCP-173。 */
public final class Scp131Module implements ScpModule {
	@Override
	public String id() {
		return ScpIds.SCP_131;
	}

	@Override
	public String classification() {
		return "Safe";
	}

	@Override
	public ItemStack loot() {
		return new ItemStack(ModItems.SCP_131_SPAWNER);
	}
}
