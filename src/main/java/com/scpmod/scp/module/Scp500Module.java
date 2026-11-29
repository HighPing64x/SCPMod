package com.scpmod.scp.module;

import com.scpmod.content.ModItems;
import com.scpmod.scp.ScpIds;
import com.scpmod.scp.ScpModule;

import net.minecraft.world.item.ItemStack;

import java.util.Random;

/** SCP-500「万能药」：Safe，服用治病但会累积抗药性。 */
public final class Scp500Module implements ScpModule {
	private static final Random RANDOM = new Random();

	@Override
	public String id() {
		return ScpIds.SCP_500;
	}

	@Override
	public String classification() {
		return "Safe";
	}

	@Override
	public ItemStack loot() {
		return new ItemStack(ModItems.SCP_500, 1 + RANDOM.nextInt(3));
	}
}
