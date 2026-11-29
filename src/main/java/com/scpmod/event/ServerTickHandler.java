package com.scpmod.event;

import com.scpmod.util.SimpleTicker;
import com.scpmod.util.TickRegistry;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;

/**
 * 服务端 tick 入口：只负责把各处理器注册进 {@link TickRegistry}。
 *
 * <p>过去每加一个 SCP 都要在这里手改调用列表；现在新的处理器在各自的
 * {@code ScpModule#tickers()} 里声明即可，本类无需改动。
 */
public final class ServerTickHandler {
	private ServerTickHandler() {
	}

	public static void register() {
		// 框架级处理器
		TickRegistry.register(SimpleTicker.of("breach_event", 1, server -> BreachEventManager.tick()));
		TickRegistry.register(SimpleTicker.of("anomaly_adopt", 1, server -> {
			for (ServerLevel level : server.getAllLevels()) {
				AnomalyController.ensureAdopted(level);
			}
		}));
		TickRegistry.register(SimpleTicker.of("anomaly_tick", 1, server -> AnomalyController.tick()));
		TickRegistry.register(SimpleTicker.of("hume", 20, HumeHandler::tick));

		// SCP 级处理器由各自的 ScpModule 注册（见 ScpModules.register）。
		ServerTickEvents.END_SERVER_TICK.register(TickRegistry::dispatch);
	}
}
