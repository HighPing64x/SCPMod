package com.scpmod.util;

import net.minecraft.server.MinecraftServer;

import java.util.function.Consumer;

/** 用 lambda 快速构造 {@link TickedHandler}（无需为每个 Handler 写一个类）。 */
public record SimpleTicker(String id, int intervalTicks, Consumer<MinecraftServer> action)
		implements TickedHandler {

	public static SimpleTicker of(String id, int intervalTicks, Consumer<MinecraftServer> action) {
		return new SimpleTicker(id, intervalTicks, action);
	}

	@Override
	public void tick(MinecraftServer server) {
		action.accept(server);
	}
}
