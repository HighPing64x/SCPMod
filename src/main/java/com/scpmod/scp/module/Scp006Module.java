package com.scpmod.scp.module;

import com.scpmod.content.ModItems;
import com.scpmod.event.Scp006Events;
import com.scpmod.event.Scp006Handler;
import com.scpmod.scp.ScpIds;
import com.scpmod.scp.ScpModule;
import com.scpmod.util.SimpleTicker;
import com.scpmod.util.TickedHandler;

import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Random;

/** SCP-006「不老泉」：Safe，接触再生、饮用更强；可装瓶取用。 */
public final class Scp006Module implements ScpModule {
	private static final Random RANDOM = new Random();

	@Override
	public String id() {
		return ScpIds.SCP_006;
	}

	@Override
	public String classification() {
		return "Safe";
	}

	@Override
	public void registerEvents() {
		Scp006Events.register();
	}

	@Override
	public List<TickedHandler> tickers() {
		return List.of(SimpleTicker.of("scp006_contact", 20, Scp006Handler::tick));
	}

	@Override
	public ItemStack loot() {
		return new ItemStack(ModItems.SCP_006_BOTTLE, 1 + RANDOM.nextInt(2));
	}
}
