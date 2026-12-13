package com.scpmod.structure;

import com.scpmod.ScpMod;
import com.scpmod.config.JsonConfig;
import com.scpmod.dimension.ModDimensions;
import com.scpmod.event.Scp3001Handler;
import com.scpmod.hume.Hume;
import com.scpmod.hume.HumeField;
import com.scpmod.registry.Registrar;
import com.scpmod.scp.ScpModules;
import com.scpmod.scp.ScpRegistry;
import com.scpmod.util.PlayerStates;
import com.scpmod.util.TickRegistry;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.ArrayList;
import java.util.List;

/**
 * 无头自检（{@code -Dscpmod.selftest=true}）。
 *
 * <p>同步执行全部检查，逐项写出 {@code [scpmod][selftest] <name>=true|false}，
 * 最后写出唯一一条 {@code RESULT PASS|FAIL} 并主动停止服务器。
 * 检查过程不再往主世界铺设测试结构、也不触发真实收容事件。
 */
public final class StructureDiagnostics {
	private static boolean finished;

	private StructureDiagnostics() {
	}

	public static void register() {
		if (!Boolean.getBoolean("scpmod.selftest")) {
			return;
		}
		ServerLifecycleEvents.SERVER_STARTED.register(StructureDiagnostics::run);
	}

	private static void run(MinecraftServer server) {
		List<String> failed = new ArrayList<>();
		int total = 0;

		// 1) 模块框架接线完整（模块/定义/tick/玩家状态表）
		total++;
		int modules = ScpModules.size();
		int definitions = ScpRegistry.size();
		boolean framework = modules == definitions && modules > 0
				&& TickRegistry.count() > 0 && PlayerStates.storeCount() > 0;
		ScpMod.LOGGER.info("[scpmod][selftest] framework={} modules={} definitions={} tickHandlers={} playerStores={}",
				framework, modules, definitions, TickRegistry.count(), PlayerStates.storeCount());
		if (!framework) failed.add("framework");

		// 2) 休谟常量与维度基础值
		total++;
		ServerLevel overworld = server.overworld();
		boolean hume = Hume.BASELINE == 100.0D && Hume.SCP_3001 > 0.0D && Hume.SCP_3001 < 10.0D
				&& HumeField.get(overworld) > 0.0D;
		ScpMod.LOGGER.info("[scpmod][selftest] hume={} baseline={} scp3001={} overworld={}",
				hume, Hume.BASELINE, Hume.SCP_3001, HumeField.get(overworld));
		if (!hume) failed.add("hume");

		// 3) 红现实维度已注册
		total++;
		ServerLevel red = server.getLevel(ModDimensions.SCP_3001);
		boolean dimension = red != null;
		ScpMod.LOGGER.info("[scpmod][selftest] scp3001Dimension={}", dimension);
		if (!dimension) failed.add("scp3001Dimension");

		// 4) 红现实地形与出口可达（真实摆放并验证）
		total++;
		boolean redLayout = dimension && Scp3001Handler.selfTest(red);
		ScpMod.LOGGER.info("[scpmod][selftest] scp3001Layout={}", redLayout);
		if (!redLayout) failed.add("scp3001Layout");

		// 5) 断颈伤害类型已加载
		total++;
		boolean damageType = overworld.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
				.get(ScpMod.NECK_SNAP).isPresent();
		ScpMod.LOGGER.info("[scpmod][selftest] neckSnapDamageTypeLoaded={}", damageType);
		if (!damageType) failed.add("neckSnapDamageType");

		// 6) 配置隔离自检（异常保留 + 旧值迁移），不触碰真实配置
		total++;
		boolean config = JsonConfig.selfTest();
		ScpMod.LOGGER.info("[scpmod][selftest] configSelfTest={}", config);
		if (!config) failed.add("config");

		// 7) 站点结构注册（只做只读查询，不再往世界铺测试结构）
		total++;
		TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, ScpMod.id("scp_stations"));
		BlockPos found = overworld.findNearestMapStructure(tag, new BlockPos(0, 64, 0), 64, false);
		boolean structure = found != null;
		ScpMod.LOGGER.info("[scpmod][selftest] stationStructure={} at={}", structure, found);
		if (!structure) failed.add("stationStructure");

		// 8) 站点蓝图可生成（纯计算，不写世界）
		total++;
		boolean blueprint;
		try {
			StationBlueprint.Site site = StationBlueprint.generate(overworld.getRandom());
			blueprint = !site.ops().isEmpty() && !site.units().isEmpty();
		} catch (RuntimeException e) {
			blueprint = false;
		}
		ScpMod.LOGGER.info("[scpmod][selftest] stationBlueprint={}", blueprint);
		if (!blueprint) failed.add("stationBlueprint");

		// 9) 收容功能已停用（事件接口必须无副作用）
		total++;
		boolean containmentDisabled = !com.scpmod.event.BreachEventManager.start(
				overworld, overworld.getRespawnData().pos(), "scp_173");
		ScpMod.LOGGER.info("[scpmod][selftest] containmentDisabled={}", containmentDisabled);
		if (!containmentDisabled) failed.add("containmentDisabled");

		boolean pass = failed.isEmpty();
		ScpMod.LOGGER.info("[scpmod][selftest] checked={} failed={} list={}", total, failed.size(), failed);
		ScpMod.LOGGER.info("[scpmod][selftest] RESULT {}", pass ? "PASS" : "FAIL");
		finish(server);
	}

	/** 主动停机，避免测试脚本靠超时收场。 */
	private static void finish(MinecraftServer server) {
		if (finished) {
			return;
		}
		finished = true;
		new Thread(() -> {
			try {
				Thread.sleep(1000L);
			} catch (InterruptedException ignored) {
				Thread.currentThread().interrupt();
			}
			server.halt(false);
		}, "scpmod-selftest-halt").start();
	}
}
