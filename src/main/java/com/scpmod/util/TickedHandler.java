package com.scpmod.util;

import net.minecraft.server.MinecraftServer;

/**
 * 服务端 tick 处理器。
 *
 * <p>**取代**过去每个 Handler 里手写的 {@code private static int counter;} + {@code if (++counter % 20 != 0) return;}。
 * 只需实现本接口并交给 {@link TickRegistry#register}，节流由注册表统一完成。
 *
 * <p>用法：
 * <pre>{@code
 * public final class MyHandler implements TickedHandler {
 *     @Override public String id() { return "my_handler"; }
 *     @Override public int intervalTicks() { return 20; }   // 每 20 tick 一次
 *     @Override public void tick(MinecraftServer server) { ... }
 * }
 * }</pre>
 */
public interface TickedHandler {
	/** 唯一 id（用于日志与诊断）。 */
	String id();

	/** 调度间隔（tick）。1 = 每 tick；默认 20（每秒一次）。 */
	default int intervalTicks() {
		return 20;
	}

	/** 执行一次。已经按 intervalTicks 节流，内部不要再自己取模。 */
	void tick(MinecraftServer server);
}
