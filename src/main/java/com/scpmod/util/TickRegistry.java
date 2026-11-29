package com.scpmod.util;

import com.scpmod.ScpMod;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务端 tick 调度表。
 *
 * <p>新增处理器只需 {@code TickRegistry.register(myHandler)}，**不用再去改 ServerTickHandler**。
 * 单个处理器抛异常不会中断其他处理器。
 */
public final class TickRegistry {
	private static final class Entry {
		final TickedHandler handler;
		int counter;

		Entry(TickedHandler handler) {
			this.handler = handler;
		}
	}

	private static final List<Entry> ENTRIES = new ArrayList<>();

	private TickRegistry() {
	}

	public static void register(TickedHandler handler) {
		if (handler == null) {
			return;
		}
		for (Entry e : ENTRIES) {
			if (e.handler.id().equals(handler.id())) {
				ScpMod.LOGGER.warn("[scpmod] duplicate tick handler id: {}", handler.id());
				return;
			}
		}
		ENTRIES.add(new Entry(handler));
		ScpMod.LOGGER.debug("[scpmod] tick handler registered: {} (every {} ticks)",
				handler.id(), handler.intervalTicks());
	}

	/** 由 ServerTickEvents 每 tick 调用一次。 */
public static void dispatch(MinecraftServer server) {
		for (int i = 0; i < ENTRIES.size(); i++) {
			Entry entry = ENTRIES.get(i);
			int interval = Math.max(1, entry.handler.intervalTicks());
			// 用「累加到间隔即清零」而不是取模：避免 int 溢出与间隔动态变化时的相位错乱。
			if (++entry.counter < interval) {
				continue;
			}
			entry.counter = 0;
			try {
				entry.handler.tick(server);
			} catch (Exception e) {
				ScpMod.LOGGER.error("[scpmod] tick handler {} failed", entry.handler.id(), e);
			}
		}
	}

	public static int count() {
		return ENTRIES.size();
	}
}
