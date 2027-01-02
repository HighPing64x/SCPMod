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

		// 10) 休谟 → 红石信号映射：0~1000 → 0~15，超过 1000 固定 15
		total++;
		boolean signal = com.scpmod.hume.HumeSignal.selfTest();
		ScpMod.LOGGER.info("[scpmod][selftest] humeSignal={}", signal);
		if (!signal) failed.add("humeSignal");

		// 11) 自然底噪：确定性、有界、平滑、群系差异表
		total++;
		boolean natural = com.scpmod.hume.NaturalHume.selfTest();
		ScpMod.LOGGER.info("[scpmod][selftest] naturalHume={}", natural);
		if (!natural) failed.add("naturalHume");

		// 12) 异常区域：目标值/渐变/边界/重叠拦截与存档编解码往返（纯计算，不写真实存档）
		total++;
		boolean regions = com.scpmod.hume.HumeRegions.selfTest();
		ScpMod.LOGGER.info("[scpmod][selftest] humeRegions={}", regions);
		if (!regions) failed.add("humeRegions");

		// 13) 新方块 / 物品 / 方块实体已注册
		total++;
		var blockRegistry = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
		var itemRegistry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
		var betRegistry = net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE;
		// 用 containsKey 而不是 getValue(...) != null：找不到 ID 时 getValue 会返回默认值（AIR），不会返回 null。
		boolean registered = blockRegistry.containsKey(ScpMod.id("hume_detector"))
				&& itemRegistry.containsKey(ScpMod.id("beryllium_bronze"))
				&& itemRegistry.containsKey(ScpMod.id("hume_detector"))
				&& itemRegistry.containsKey(ScpMod.id("kant_counter"))
				&& betRegistry.containsKey(ScpMod.id("hume_detector"));
		ScpMod.LOGGER.info("[scpmod][selftest] humeContentRegistered={}", registered);
		if (!registered) failed.add("humeContentRegistered");

		// 14) 配方已加载：铍青铜（4 铜锭 + 4 绿宝石 无序）、现实锚与康德计数器
		total++;
		boolean recipes = server.getRecipeManager().byKey(
						net.minecraft.resources.ResourceKey.create(Registries.RECIPE, ScpMod.id("beryllium_bronze"))).isPresent()
				&& server.getRecipeManager().byKey(
						net.minecraft.resources.ResourceKey.create(Registries.RECIPE, ScpMod.id("scranton_anchor"))).isPresent()
				&& server.getRecipeManager().byKey(
						net.minecraft.resources.ResourceKey.create(Registries.RECIPE, ScpMod.id("kant_counter"))).isPresent();
		ScpMod.LOGGER.info("[scpmod][selftest] humeRecipes={}", recipes);
		if (!recipes) failed.add("humeRecipes");

		// 15) 固定式探测器：真实放置 → 采样 → 红石/比较器输出 → 历史记录 → 清理
		total++;
		boolean detector = detectorSelfTest(overworld);
		ScpMod.LOGGER.info("[scpmod][selftest] humeDetector={}", detector);
		if (!detector) failed.add("humeDetector");

		// 16) 管理员区域：真实写入存档存储 → 覆盖采样 → 禁止重叠 → 清理
		total++;
		boolean regionField = regionFieldSelfTest(overworld);
		ScpMod.LOGGER.info("[scpmod][selftest] humeRegionField={}", regionField);
		if (!regionField) failed.add("humeRegionField");

		// 17) 雾色参考基准与偏离规则：主世界 100 / 下界 75 / 末地支岛 50 / 红现实固定 100
		total++;
		ServerLevel nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
		ServerLevel end = server.getLevel(net.minecraft.world.level.Level.END);
		boolean fogRule = com.scpmod.hume.HumeFogRule.selfTest()
				&& Math.abs(HumeField.fogReference(overworld) - Hume.OVERWORLD) < 1.0E-9D
				&& nether != null && Math.abs(HumeField.fogReference(nether) - Hume.NETHER) < 1.0E-9D
				&& end != null && Math.abs(HumeField.fogReference(end) - Hume.END) < 1.0E-9D
				&& red != null && Math.abs(HumeField.fogReference(red) - Hume.BASELINE) < 1.0E-9D;
		ScpMod.LOGGER.info("[scpmod][selftest] humeFogRule={}", fogRule);
		if (!fogRule) failed.add("humeFogRule");

		// 18) SCP-3001 视觉属性：维度雾/天空颜色 + 原点处实际生效的群系天空颜色。
		// 原版 the_void 群系带 sky_color=#7ba4ff，会把红雾混成粉红；改用自定义群系 scpmod:scp_3001_void（黑色天空）。
		total++;
		int redFogColor = red == null ? 0
				: red.environmentAttributes().getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.FOG_COLOR);
		int redSkyColor = red == null ? 0
				: red.environmentAttributes().getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_COLOR);
		int redSkyAtOrigin = red == null ? 0
				: red.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_COLOR,
						new net.minecraft.world.phys.Vec3(0.5D, 2.0D, 0.5D));
		boolean visual = redFogColor == 0xFF050505 && redSkyColor == 0xFF000000 && redSkyAtOrigin == 0xFF000000;
		ScpMod.LOGGER.info("[scpmod][selftest] scp3001Visual={} fog={} sky={} biomeSkyAtOrigin={}",
				visual, Integer.toHexString(redFogColor), Integer.toHexString(redSkyColor),
				Integer.toHexString(redSkyAtOrigin));
		if (!visual) failed.add("scp3001Visual");

		// 19) 离开红现实的自身休谟阈值：自身太低时拒绝传送（避免回现实即死），并提示去虫洞附近回升。
		total++;
		boolean leaveRule = !com.scpmod.event.Scp3001Handler.canLeaveSafely(0.1D)
				&& !com.scpmod.event.Scp3001Handler.canLeaveSafely(2.5D)
				&& com.scpmod.event.Scp3001Handler.canLeaveSafely(3.0D)
				&& com.scpmod.event.Scp3001Handler.canLeaveSafely(100.0D);
		ScpMod.LOGGER.info("[scpmod][selftest] scp3001LeaveRule={}", leaveRule);
		if (!leaveRule) failed.add("scp3001LeaveRule");

		// 20) 配方解锁进度（advancement，限制合成规则下仍可解锁）与战利品表（现实锚/探测器挖掉会掉落）
		total++;
		boolean unlocks = server.getAdvancements().get(ScpMod.id("recipes/beryllium_bronze")) != null
				&& server.getAdvancements().get(ScpMod.id("recipes/scranton_anchor")) != null
				&& server.getAdvancements().get(ScpMod.id("recipes/kant_counter")) != null;
		boolean loot = server.reloadableRegistries().getLootTable(
						net.minecraft.resources.ResourceKey.create(Registries.LOOT_TABLE, ScpMod.id("blocks/scranton_anchor")))
						!= net.minecraft.world.level.storage.loot.LootTable.EMPTY
				&& server.reloadableRegistries().getLootTable(
						net.minecraft.resources.ResourceKey.create(Registries.LOOT_TABLE, ScpMod.id("blocks/hume_detector")))
						!= net.minecraft.world.level.storage.loot.LootTable.EMPTY;
		boolean contentOk = unlocks && loot;
		ScpMod.LOGGER.info("[scpmod][selftest] recipeUnlocksAndLoot={} unlocks={} loot={}", contentOk, unlocks, loot);
		if (!contentOk) failed.add("recipeUnlocksAndLoot");

		// 21) 调试覆盖精确性（/scp hume ambient 1000 → 精确 1000、红石 15）、虫洞恢复目标与离开阈值联动、
		//     自动维护只清理旧版自然方块（不删现实锚/探测器/虫洞/LSS 面板/收容单元/黑曜石）。
		total++;
		boolean overrideExact;
		HumeField.override(overworld.dimension(), 1000.0D);
		try {
			double overridden = HumeField.sample(overworld, new BlockPos(-30, 250, -30)).ambient();
			overrideExact = Math.abs(overridden - 1000.0D) < 1.0E-9D
					&& com.scpmod.hume.HumeSignal.toSignal(overridden) == 15;
		} finally {
			HumeField.override(overworld.dimension(), null);
		}
		boolean recoveryLinked = true;
		for (double ratio : new double[] {2.0D, 3.0D, 4.0D, 5.0D, 40.0D, 1000.0D}) {
			double recovery = HumeField.wormholeRecoveryHume(ratio);
			if (recovery < 30.0D - 1.0E-9D || recovery <= 100.0D / ratio) {
				recoveryLinked = false;
			}
		}
		boolean upkeepSafe = com.scpmod.event.Scp3001Handler.isLegacyTerrain(
						net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState())
				&& com.scpmod.event.Scp3001Handler.isLegacyTerrain(
						net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())
				&& !com.scpmod.event.Scp3001Handler.isLegacyTerrain(
						com.scpmod.content.ModBlocks.SCRANTON_ANCHOR.defaultBlockState())
				&& !com.scpmod.event.Scp3001Handler.isLegacyTerrain(
						com.scpmod.content.ModBlocks.HUME_DETECTOR.defaultBlockState())
				&& !com.scpmod.event.Scp3001Handler.isLegacyTerrain(
						com.scpmod.content.ModBlocks.WORMHOLE.defaultBlockState())
				&& !com.scpmod.event.Scp3001Handler.isLegacyTerrain(
						com.scpmod.content.ModBlocks.LSS_PANEL.defaultBlockState())
				&& !com.scpmod.event.Scp3001Handler.isLegacyTerrain(
						com.scpmod.content.ModBlocks.CONTAINMENT_UNIT.defaultBlockState())
				&& !com.scpmod.event.Scp3001Handler.isLegacyTerrain(
						net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState());
		boolean extraRules = overrideExact && recoveryLinked && upkeepSafe;
		ScpMod.LOGGER.info("[scpmod][selftest] humeExtraRules={} overrideExact={} recoveryLinked={} upkeepSafe={}",
				extraRules, overrideExact, recoveryLinked, upkeepSafe);
		if (!extraRules) failed.add("humeExtraRules");

		boolean pass = failed.isEmpty();
		ScpMod.LOGGER.info("[scpmod][selftest] checked={} failed={} list={}", total, failed.size(), failed);
		ScpMod.LOGGER.info("[scpmod][selftest] RESULT {}", pass ? "PASS" : "FAIL");
		finish(server);
	}

	/** 探测器的端到端检查：放在生成的区块上空，手动驱动 20 tick 采样一次。 */
	private static boolean detectorSelfTest(ServerLevel level) {
		BlockPos pos = new BlockPos(10, 250, 10);
		var state = com.scpmod.content.ModBlocks.HUME_DETECTOR.defaultBlockState();
		boolean placed = level.setBlock(pos, state, 3);
		try {
			if (!placed || !(level.getBlockEntity(pos) instanceof com.scpmod.block.entity.HumeDetectorBlockEntity detector)) {
				return false;
			}
			for (int i = 0; i < com.scpmod.block.entity.HumeDetectorBlockEntity.SAMPLE_INTERVAL_TICKS; i++) {
				com.scpmod.block.entity.HumeDetectorBlockEntity.serverTick(level, pos, state, detector);
			}
			double expectedAmbient = HumeField.sample(level, pos).ambient();
			int expectedSignal = com.scpmod.hume.HumeSignal.toSignal(expectedAmbient);
			var direction = net.minecraft.core.Direction.NORTH;
			int analog = state.getAnalogOutputSignal(level, pos, direction);
			int weak = state.getSignal(level, pos, direction);
			int direct = state.getDirectSignal(level, pos, direction);
			return detector.historySnapshot().length == 1
					&& Math.abs(detector.ambient() - expectedAmbient) < 1.0E-6D
					&& detector.signal() == expectedSignal
					&& analog == expectedSignal && weak == expectedSignal && direct == expectedSignal;
		} finally {
			level.removeBlock(pos, false);
		}
	}

	/** 管理员区域的端到端检查：写入真实存储后采样，验证中心覆盖与重叠拒绝，最后清理。 */
	private static boolean regionFieldSelfTest(ServerLevel level) {
		var regions = com.scpmod.hume.HumeRegions.get(level.getServer());
		int before = regions.size();
		BlockPos center = new BlockPos(2, 250, 2);
		double target = 7.0D;
		var region = new com.scpmod.hume.HumeRegion(
				com.scpmod.hume.HumeRegion.dimensionId(level.dimension()), center, target, 2.0D, 6.0D);
		int index = regions.add(region);
		if (index < 0) {
			return false;
		}
		boolean ok;
		try {
			double inside = HumeField.sample(level, center).ambient();
			double outside = HumeField.sample(level, center.offset(10, 0, 0)).ambient();
			boolean overlapRejected = regions.add(new com.scpmod.hume.HumeRegion(
					com.scpmod.hume.HumeRegion.dimensionId(level.dimension()),
					center.offset(3, 0, 0), target, 1.0D, 3.0D)) < 0;
			ok = Math.abs(inside - target) < 1.0E-6D
					&& Math.abs(outside - target) > 1.0D
					&& overlapRejected
					&& regions.size() == before + 1;
		} finally {
			regions.remove(index);
		}
		return ok && regions.size() == before;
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
