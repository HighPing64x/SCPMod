package com.scpmod.event;

import com.scpmod.dimension.ModDimensions;
import com.scpmod.config.HumeConfig;
import com.scpmod.hume.Hume;
import com.scpmod.hume.PlayerHume;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SCP-3001「红实体现实」。
 *
 * <p>地形是超平坦的一层屏障（Y=0），玩家在 Y=1 的隐形地面上行走；
 * 回程虫洞也摆在同一个平面上，因此普通生存玩家可以走过去。
 */
public final class Scp3001Handler {
	/** 天然屏障层。 */
	public static final int GROUND_Y = 0;
	/** 可行走高度。 */
	public static final int WALK_Y = 1;
	/** 虫洞数量与距离范围。 */
	private static final int WORMHOLE_COUNT = 3;
	private static final double WORMHOLE_MIN = 60.0D;
	private static final double WORMHOLE_MAX = 120.0D;
	private static final double WORMHOLE_SAFE_RADIUS = 8.0D;
	/** 虫洞彼此最小间距。 */
	private static final double WORMHOLE_SPACING = 40.0D;
	/** 扫描已加载区块里未登记虫洞的水平范围（覆盖 60~120 格选址范围并留余量）。 */
	private static final int SWEEP_RADIUS = 136;
	/** 已加载区块扫描节流（tick）：约每秒最多一次。 */
	private static final long SWEEP_INTERVAL_TICKS = 20L;
	/** 旧存档首次迁移时最多主动检查前多少个旧版候选坐标（每个会加载一次区块，只发生一次）。 */
	private static final int LEGACY_CANDIDATE_LIMIT = 16;
	/** 每 20 tick 维护玩家周围的隐形地面 / 清理遗留方块的水平半径。 */
	private static final int UPKEEP_RADIUS = 6;
	/** 清理遗留方块的竖直范围（WALK_Y 之上）。 */
	private static final int UPKEEP_HEIGHT = 8;
	/** 自身休谟过低提示的节流（毫秒）。 */
	private static final long LOW_HUME_HINT_INTERVAL_MS = 8000L;

	private static final com.scpmod.util.PlayerStateStore<Integer> DECAY_COUNTERS =
			com.scpmod.util.PlayerStates.create();
	/** 每个世界已摆放的虫洞位置（运行时索引，停服清理）。 */
	private static final Map<ResourceKey<Level>, List<BlockPos>> WORMHOLES = new HashMap<>();
	/** 上次扫描已加载区块的时间（tick），用于节流。 */
	private static final Map<ResourceKey<Level>, Long> LAST_SWEEP = new HashMap<>();
	/** 上次提示「自身休谟过低」的时间（毫秒），避免刷屏；走统一玩家状态表，断线自动清理。 */
	private static final com.scpmod.util.PlayerStateStore<Long> LOW_HUME_HINTS =
			com.scpmod.util.PlayerStates.create();

	private Scp3001Handler() {
	}

	public static void forget(UUID uuid) {
		DECAY_COUNTERS.remove(uuid);
		LOW_HUME_HINTS.remove(uuid);
	}

	public static void clear() {
		WORMHOLES.clear();
		LAST_SWEEP.clear();
		LOW_HUME_HINTS.clear();
	}

	/** 虫洞安全区判定（服务端权威）。 */
	public static boolean nearWormhole(ServerLevel level, BlockPos pos) {
		List<BlockPos> list = WORMHOLES.get(level.dimension());
		if (list == null || list.isEmpty()) {
			return false;
		}
		double r2 = WORMHOLE_SAFE_RADIUS * WORMHOLE_SAFE_RADIUS;
		for (BlockPos hole : list) {
			double dx = hole.getX() + 0.5D - pos.getX();
			double dy = hole.getY() + 0.5D - pos.getY();
			double dz = hole.getZ() + 0.5D - pos.getZ();
			if (dx * dx + dy * dy + dz * dz <= r2) {
				return true;
			}
		}
		return false;
	}

	/** 物质腐坏：每约 200 tick 随机损伤一件物品。 */
	public static void decayTick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		int counter = DECAY_COUNTERS.merge(player.getUUID(), 1, Integer::sum);
		if (counter % 10 != 0) {
			return;
		}
		var inventory = player.getInventory();
		if (inventory.getContainerSize() <= 0) {
			return;
		}
		int slot = player.getRandom().nextInt(inventory.getContainerSize());
		net.minecraft.world.item.ItemStack stack = inventory.getItem(slot);
		if (stack.isEmpty()) {
			return;
		}
		if (stack.isDamageableItem()) {
			stack.setDamageValue(Math.min(stack.getMaxDamage(), stack.getDamageValue() + 1));
		} else if (stack.has(net.minecraft.core.component.DataComponents.FOOD)) {
			stack.shrink(1);
		}
	}

	/** 环境音。 */
	public static void ambientTick(ServerPlayer player, int ticksInside) {
		if (!(player.level() instanceof ServerLevel level) || ticksInside % 100 != 0) {
			return;
		}
		if (player.getRandom().nextInt(3) == 0) {
			level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.AMBIENT_CAVE.value(),
					SoundSource.AMBIENT, 0.25F, 0.35F);
		}
	}

	/** 仅自身休谟够低时出现生理反应。 */
	public static void lowHumeEffect(ServerPlayer player) {
		double own = PlayerHume.get(player);
		if (own > 50.0D) {
			return;
		}
		int amplifier = own > 25.0D ? 0 : (own > 10.0D ? 1 : 2);
		player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 8, amplifier, false, false, false));
		if (own < 10.0D) {
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 20 * 6, 0, false, false, false));
		}
	}

	/** 确保某个世界已经布置好可行走地面、LSS 控制面板与虫洞。 */
	public static boolean prepare(ServerLevel level) {
		ensureGround(level, new BlockPos(0, WALK_Y, 0));
		return ensurePrepared(level);
	}

	/**
	 * 恢复虫洞运行时索引与 LSS 控制面板（不依赖玩家高度异常）。
	 *
	 * <p>服务器重启后内存里的虫洞索引会被清空，但虫洞坐标已由 {@link Scp3001Wormholes}
	 * 持久化：先恢复仍然存在的登记位置，只对缺失/被占用的位置重新选址；同时扫描已加载区块，
	 * 未登记的虫洞会被纳入索引（有空位且不违反间距）或删除，保证地图上恰好 3 个、
	 * 彼此 ≥40 格且全部有安全区/传送效果。
	 */
	public static boolean ensurePrepared(ServerLevel level) {
		restoreLssPanel(level);
		ResourceKey<Level> key = level.dimension();
		Scp3001Wormholes data = Scp3001Wormholes.get(level);
		List<BlockPos> list = WORMHOLES.get(key);
		boolean restored = false;
		if (list == null) {
			list = new ArrayList<>();
			for (BlockPos stored : data.positions()) {
				if (list.size() >= WORMHOLE_COUNT) {
					break;
				}
				if (isValidHolePosition(stored) && !tooClose(list, stored)
						&& level.getBlockState(stored).is(com.scpmod.content.ModBlocks.WORMHOLE)) {
					list.add(stored);
				}
			}
			restored = true;
		}
		boolean complete = list.size() == WORMHOLE_COUNT && allPresent(level, list);
		boolean changed = restored && !data.positions().equals(list);
		// 旧存档（坐标存档为空）首次迁移：先按旧版种子候选坐标主动找回原虫洞，
		// 不能因为原虫洞所在区块还没加载就当成缺失并另选新位置。
		boolean legacyMigration = restored && data.positions().isEmpty();
		if (!complete) {
			// 只剔除已经不在（被设备占用/被挖掉）的登记位置；其余位置原样保留。
			int beforePrune = list.size();
			list.removeIf(pos -> !level.getBlockState(pos).is(com.scpmod.content.ModBlocks.WORMHOLE));
			changed |= list.size() != beforePrune;
			if (legacyMigration) {
				changed |= adoptLegacyCandidates(level, list);
			}
			// 先把已加载区块里存在的旧虫洞纳入索引（旧存档迁移），多余/过近的删除。
			changed |= sweepLoadedWormholes(level, list);
			if (list.size() < WORMHOLE_COUNT) {
				if (!placeWormholes(level, list)) {
					WORMHOLES.put(key, list);
					saveWormholes(level, list);
					return false;
				}
				changed = true;
			}
		}
		WORMHOLES.put(key, list);
		long now = level.getGameTime();
		Long last = LAST_SWEEP.get(key);
		boolean due = restored || !complete || last == null || now < last
				|| now - last >= SWEEP_INTERVAL_TICKS;
		if (due) {
			changed |= sweepLoadedWormholes(level, list);
			LAST_SWEEP.put(key, now);
		}
		if (changed) {
			saveWormholes(level, list);
		}
		return true;
	}

	private static void saveWormholes(ServerLevel level, List<BlockPos> list) {
		Scp3001Wormholes.get(level).setPositions(List.copyOf(list));
	}

	/**
	 * 虫洞坐标合法性（读取存档、生成、旧存档采纳/扫描三条路径共用同一套规则）：
	 * 可行走高度 + 距原点 60～120 格的**圆环**范围（不是正方形）。
	 *
	 * <p>只检查正方形会让原点 (0,1,0) 之类的坐标被当成合法宿位——玩家一进入红现实
	 * 就站在虫洞上被立刻传送回去。
	 */
	public static boolean isValidHolePosition(BlockPos pos) {
		if (pos == null || pos.getY() != WALK_Y) {
			return false;
		}
		double distanceSquared = (double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ();
		return distanceSquared >= WORMHOLE_MIN * WORMHOLE_MIN
				&& distanceSquared <= WORMHOLE_MAX * WORMHOLE_MAX;
	}

	private static boolean tooClose(List<BlockPos> list, BlockPos hole) {
		double spacing = WORMHOLE_SPACING * WORMHOLE_SPACING;
		for (BlockPos other : list) {
			if (other.distSqr(hole) < spacing) {
				return true;
			}
		}
		return false;
	}

	/** 原点旁的 LSS 控制面板只在缺失时补放，不覆盖其他设备/管理员方块。 */
	private static void restoreLssPanel(ServerLevel level) {
		BlockPos panel = new BlockPos(1, WALK_Y, 0);
		if (level.getBlockState(panel).isAir()) {
			level.setBlockAndUpdate(panel, com.scpmod.content.ModBlocks.LSS_PANEL.defaultBlockState());
		}
	}

	private static boolean allPresent(ServerLevel level, List<BlockPos> list) {
		for (BlockPos pos : list) {
			if (!level.getBlockState(pos).is(com.scpmod.content.ModBlocks.WORMHOLE)) {
				return false;
			}
		}
		return true;
	}

	/** 只补上缺失的地面，并只清理旧版本遗留的自然方块；设备与管理员放置的方块不动。 */
	private static void ensureGround(ServerLevel level, BlockPos center) {
		level.getChunk(center);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				BlockPos ground = new BlockPos(center.getX() + dx, GROUND_Y, center.getZ() + dz);
				if (level.getBlockState(ground).isAir()) {
					level.setBlockAndUpdate(ground, Blocks.BARRIER.defaultBlockState());
				}
				for (int dy = 0; dy <= 2; dy++) {
					BlockPos above = new BlockPos(center.getX() + dx, WALK_Y + dy, center.getZ() + dz);
					if (isLegacyTerrain(level.getBlockState(above))) {
						level.setBlockAndUpdate(above, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
	}

	/**
	 * 是否属于旧版本/早期测试可能残留的常见自然方块（且不带方块实体）。
	 *
	 * <p>自动维护**只**清理这些方块：现实锚、休谟探测器、收容单元、LSS 面板、虫洞、
	 * 其他模组的方块实体以及管理员用 /setblock 放置的任何设备都不会被删除。
	 */
	public static boolean isLegacyTerrain(net.minecraft.world.level.block.state.BlockState state) {
		if (state.isAir() || state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock) {
			return false;
		}
		return state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.GRASS_BLOCK)
				|| state.is(Blocks.STONE) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.DEEPSLATE)
				|| state.is(Blocks.TUFF) || state.is(Blocks.GRANITE) || state.is(Blocks.DIORITE)
				|| state.is(Blocks.ANDESITE) || state.is(Blocks.GRAVEL) || state.is(Blocks.SAND);
	}

	/**
	 * 把已加载区块（水平范围 ±{@link #SWEEP_RADIUS}，仅可行走高度）里的全部虫洞方块找出来。
	 *
	 * <p>只遍历已加载区块（{@code getChunkNow}），不会为了扫描强制加载新区块。
	 */
	public static List<BlockPos> scanLoadedWormholes(ServerLevel level) {
		List<BlockPos> found = new ArrayList<>();
		int minChunk = Math.floorDiv(-SWEEP_RADIUS, 16);
		int maxChunk = Math.floorDiv(SWEEP_RADIUS, 16);
		var chunks = level.getChunkSource();
		for (int cx = minChunk; cx <= maxChunk; cx++) {
			for (int cz = minChunk; cz <= maxChunk; cz++) {
				net.minecraft.world.level.chunk.LevelChunk chunk = chunks.getChunkNow(cx, cz);
				if (chunk == null) {
					continue;
				}
				for (int lx = 0; lx < 16; lx++) {
					int wx = (cx << 4) + lx;
					if (Math.abs(wx) > SWEEP_RADIUS) {
						continue;
					}
					for (int lz = 0; lz < 16; lz++) {
						int wz = (cz << 4) + lz;
						if (Math.abs(wz) > SWEEP_RADIUS) {
							continue;
						}
						BlockPos pos = new BlockPos(wx, WALK_Y, wz);
						if (chunk.getBlockState(pos).is(com.scpmod.content.ModBlocks.WORMHOLE)) {
							found.add(pos);
						}
					}
				}
			}
		}
		return found;
	}

	/**
	 * 清理/登记未登记的虫洞：地图上有、索引里没有的虫洞，若索引还有空位、坐标在
	 * 60～120 格圆环内（{@link #isValidHolePosition}）且与已有虫洞间距 ≥40 格就纳入索引
	 * （旧存档迁移）；否则删除方块，恢复「恰好 3 个、彼此 ≥40 格」的不变式。
	 *
	 * @return 是否改动了方块或索引
	 */
	public static boolean sweepLoadedWormholes(ServerLevel level, List<BlockPos> list) {
		boolean changed = false;
		for (BlockPos pos : scanLoadedWormholes(level)) {
			if (list.contains(pos)) {
				continue;
			}
			if (list.size() < WORMHOLE_COUNT && isValidHolePosition(pos) && !tooClose(list, pos)) {
				list.add(pos);
				changed = true;
			} else {
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
				changed = true;
			}
		}
		return changed;
	}

	/**
	 * 旧存档首次迁移专用：按旧版选址用的确定性随机序列，**主动加载候选坐标所在的区块**，
	 * 检查前 {@link #LEGACY_CANDIDATE_LIMIT} 个候选坐标上是否还是原来的虫洞：
	 * 在 60～120 格圆环内且有空位就收入索引，否则（含取整后略超圆环的旧位置）删除，
	 * 然后才判断要不要补建。
	 *
	 * <p>只扫描已加载区块会受区块加载顺序影响：原虫洞所在区块尚未加载时会被当成缺失并
	 * 另选新位置，等旧区块加载后原虫洞又会被当成多余方块清理——旧存档的虫洞被白白换了位置。
	 * 旧存档的虫洞区块一定在存档里（当初 setBlock 时已生成并保存），这里读取不会生成新地形；
	 * 迁移只发生一次（之后坐标已持久化）。候选坐标仍要过 40 格间距校验；圆环校验在这里
	 * 不提前跳过，而是先看有没有旧虫洞——这样取整后略超 60～120 格的旧虫洞也会在迁移当次被清理，
	 * 并与生成/恢复使用同一个 {@link #isValidHolePosition} 判定。
	 */
	private static boolean adoptLegacyCandidates(ServerLevel level, List<BlockPos> list) {
		boolean changed = false;
		java.util.Random random = new java.util.Random(level.getSeed() ^ 0x3001L);
		int attempts = 0;
		int examined = 0;
		while (attempts < 4000 && examined < LEGACY_CANDIDATE_LIMIT) {
			attempts++;
			double angle = random.nextDouble() * Math.PI * 2.0D;
			double dist = WORMHOLE_MIN + random.nextDouble() * (WORMHOLE_MAX - WORMHOLE_MIN);
			int x = (int) Math.round(Math.cos(angle) * dist);
			int z = (int) Math.round(Math.sin(angle) * dist);
			BlockPos hole = new BlockPos(x, WALK_Y, z);
			if (tooClose(list, hole)) {
				continue;
			}
			examined++;
			level.getChunk(hole);
			if (level.getBlockState(hole).is(com.scpmod.content.ModBlocks.WORMHOLE)) {
				if (isValidHolePosition(hole) && list.size() < WORMHOLE_COUNT) {
					list.add(hole);
					changed = true;
				} else {
					// 旧版本遗留的多余虫洞或圆环外的旧坐标：迁移当次就清掉，不留未登记的虫洞。
					level.setBlockAndUpdate(hole, Blocks.AIR.defaultBlockState());
					changed = true;
				}
			}
		}
		return changed;
	}

	/**
	 * 补足虫洞到 {@link #WORMHOLE_COUNT} 个：已登记的（仍在的）位置保持不动，只对缺失位置
	 * 用世界种子确定性随机序列另选空位；候选点若已是虫洞则收入索引（间距合规）或删除（过近），
	 * 被设备占用则跳过不覆盖。
	 */
	private static boolean placeWormholes(ServerLevel level, List<BlockPos> placed) {
		java.util.Random random = new java.util.Random(level.getSeed() ^ 0x3001L);
		int attempts = 0;
		while (placed.size() < WORMHOLE_COUNT && attempts < 4000) {
			attempts++;
			double angle = random.nextDouble() * Math.PI * 2.0D;
			double dist = WORMHOLE_MIN + random.nextDouble() * (WORMHOLE_MAX - WORMHOLE_MIN);
			int x = (int) Math.round(Math.cos(angle) * dist);
			int z = (int) Math.round(Math.sin(angle) * dist);
			BlockPos hole = new BlockPos(x, WALK_Y, z);
			// 圆角取整可能让候选点略微超出 60～120 格圆环：与恢复/采纳共用同一校验，直接跳过。
			if (!isValidHolePosition(hole)) {
				continue;
			}
			level.getChunk(hole);
			var existing = level.getBlockState(hole);
			if (existing.is(com.scpmod.content.ModBlocks.WORMHOLE)) {
				if (placed.contains(hole)) {
					continue;
				}
				if (!tooClose(placed, hole)) {
					// 已存在的未登记虫洞（例如旧存档/管理员放置）收入索引。
					placed.add(hole);
				} else {
					// 与已有虫洞过近：删除，保持虫洞间距 ≥40 格。
					level.setBlockAndUpdate(hole, Blocks.AIR.defaultBlockState());
				}
				continue;
			}
			if (tooClose(placed, hole)) {
				continue;
			}
			if (!existing.isAir()) {
				// 该位置被现实锚/探测器/管理员方块等占用：不覆盖，换下一个候选位置。
				continue;
			}
			BlockPos ground = hole.below();
			if (level.getBlockState(ground).isAir()) {
				level.setBlockAndUpdate(ground, Blocks.BARRIER.defaultBlockState());
			}
			level.setBlockAndUpdate(hole, com.scpmod.content.ModBlocks.WORMHOLE.defaultBlockState());
			placed.add(hole);
		}
		return placed.size() >= WORMHOLE_COUNT;
	}

	/**
	 * 玩家自身休谟是否足以安全回到现实（不触发崩断即死）。
	 *
	 * <p>回到主世界后环境休谟按基准 100 计算；若无缓冲，环境/自身 ≥ collapseRatio 会立刻崩断死亡。
	 */
	public static boolean canLeaveSafely(double ownHume) {
		if (!Double.isFinite(ownHume) || ownHume <= 0.0D) {
			return false;
		}
		return Hume.BASELINE / ownHume < HumeConfig.get().collapseRatio;
	}

	/**
	 * 维护玩家周围的隐形地面，并清理旧版本遗留的自然方块（泥土、石头等）。
	 *
	 * <p>每 20 tick 对 SCP-3001 内的每名玩家执行一次：Y=0 处为空气时补上屏障；
	 * Y=1..9 处只清理 {@link #isLegacyTerrain} 认定的方块。现实锚、探测器、收容单元、
	 * 其他模组方块与管理员调试设备全部保留。
	 */
	public static void upkeepAround(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		BlockPos center = player.blockPosition();
		for (int dx = -UPKEEP_RADIUS; dx <= UPKEEP_RADIUS; dx++) {
			for (int dz = -UPKEEP_RADIUS; dz <= UPKEEP_RADIUS; dz++) {
				BlockPos ground = new BlockPos(center.getX() + dx, GROUND_Y, center.getZ() + dz);
				if (level.getBlockState(ground).isAir()) {
					level.setBlockAndUpdate(ground, Blocks.BARRIER.defaultBlockState());
				}
				for (int dy = 0; dy <= UPKEEP_HEIGHT; dy++) {
					BlockPos pos = new BlockPos(center.getX() + dx, WALK_Y + dy, center.getZ() + dz);
					if (isLegacyTerrain(level.getBlockState(pos))) {
						level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
	}

	/** 自身休谟过低（此时离开会即死）的定期提示：告诉玩家可以在虫洞附近缓慢回升。 */
	public static void lowHumeLeaveHint(ServerPlayer player) {
		if (canLeaveSafely(PlayerHume.get(player))) {
			return;
		}
		long now = System.currentTimeMillis();
		Long last = LOW_HUME_HINTS.get(player.getUUID());
		if (last != null && now - last < LOW_HUME_HINT_INTERVAL_MS) {
			return;
		}
		LOW_HUME_HINTS.put(player.getUUID(), now);
		player.sendSystemMessage(Component.translatable("message.scpmod.scp3001.low_hume_hint"));
	}

	/**
	 * 玩家是否正贴着一个虫洞（含在它正上方悬停一格的情况）。
	 *
	 * <p>{@link com.scpmod.block.WormholeBlock#entityInside} 只覆盖碰撞盒真正进入方块的情形；
	 * 创造模式飞行悬停在虫洞上方时碰撞盒可能不与方块相交，由每 20 tick 的 tick 检查兜底。
	 */
	public static boolean isAtWormhole(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		List<BlockPos> list = WORMHOLES.get(level.dimension());
		if (list == null || list.isEmpty()) {
			return false;
		}
		if (player.getY() < WALK_Y - 0.3D || player.getY() > WALK_Y + 2.4D) {
			return false;
		}
		for (BlockPos hole : list) {
			double dx = hole.getX() + 0.5D - player.getX();
			double dz = hole.getZ() + 0.5D - player.getZ();
			if (dx * dx + dz * dz <= 0.85D * 0.85D) {
				return true;
			}
		}
		return false;
	}

	/** 把玩家送进红现实。 */
	public static boolean enter(ServerPlayer player) {
		ServerLevel target = player.level().getServer().getLevel(ModDimensions.SCP_3001);
		if (target == null) {
			return false;
		}
		boolean prepared = prepare(target);
		BlockPos spawn = new BlockPos(0, WALK_Y, 0);
		player.teleportTo(target, 0.5D, WALK_Y, 0.5D, java.util.Set.of(), player.getYRot(), player.getXRot(), false);
		DECAY_COUNTERS.remove(player.getUUID());

		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.scpmod.scp3001.title")));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.scpmod.scp3001.subtitle")));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 100, 20));
		target.playSound(null, spawn, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 1.0F, 0.4F);
		target.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
				0.5D, WALK_Y + 1.0D, 0.5D, 60, 1.5D, 1.5D, 1.5D, 0.5D);

		// 负面效果只作用于存活的生存/冒险玩家。
		if (player.isAlive() && !player.isSpectator() && !player.isCreative()) {
			player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 12, 0, false, false, false));
			player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 30, 0, false, false, false));
		}
		com.scpmod.item.ScpDocumentItem.record(player, "scp_3001");
		player.sendSystemMessage(Component.translatable("message.scpmod.scp3001.entered"));
		if (!prepared) {
			player.sendSystemMessage(Component.translatable("message.scpmod.scp3001.no_exit_yet"));
		}
		return true;
	}

	/** 从红现实返回主世界。 */
	public static boolean leave(ServerPlayer player) {
		ServerLevel overworld = player.level().getServer().getLevel(Level.OVERWORLD);
		if (overworld == null) {
			return false;
		}
		// 创造/旁观不会因休谟死亡，直接放行；生存/冒险玩家自身休谟太低、回到现实会立刻崩断：
		// 不传送，提示先在虫洞附近把休谟升回来。
		boolean immune = player.isCreative() || player.isSpectator();
		if (!immune && !canLeaveSafely(PlayerHume.get(player))) {
			long now = System.currentTimeMillis();
			Long last = LOW_HUME_HINTS.get(player.getUUID());
			if (last == null || now - last >= 1500L) {
				LOW_HUME_HINTS.put(player.getUUID(), now);
				player.sendSystemMessage(Component.translatable("message.scpmod.scp3001.too_low_hume"));
			}
			return false;
		}
		DECAY_COUNTERS.remove(player.getUUID());
		BlockPos spawn = player.level().getServer().getRespawnData().pos();
		player.teleportTo(overworld, spawn.getX() + 0.5D, spawn.getY() + 1.0D, spawn.getZ() + 0.5D,
				java.util.Set.of(), player.getYRot(), player.getXRot(), false);
		HumeHandler.grantGrace(player);
		player.sendSystemMessage(Component.translatable("message.scpmod.scp3001.left"));
		return true;
	}

	/** 兼容旧版存档：把滞留在高空（旧 Y=64 平台）的玩家移回可行走地面。 */
	public static boolean relocateIfStranded(ServerPlayer player) {
		if (!player.level().dimension().equals(ModDimensions.SCP_3001)) {
			return false;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		boolean tooHigh = player.getY() > WALK_Y + 8;
		// 掉进虚空（Y < 0）的玩家也拉回原点地面。
		boolean fallen = player.getY() < GROUND_Y;
		if (!tooHigh && !fallen) {
			return false;
		}
		prepare(level);
		player.teleportTo(level, 0.5D, WALK_Y, 0.5D, java.util.Set.of(), player.getYRot(), player.getXRot(), false);
		player.sendSystemMessage(Component.translatable("message.scpmod.scp3001.relocated"));
		return true;
	}

	/** 玩家加入时调用：若身处红现实，先恢复虫洞索引与 LSS 面板（不依赖高度异常）。 */
	public static void onJoin(ServerPlayer player) {
		if (player.level().dimension().equals(ModDimensions.SCP_3001)
				&& player.level() instanceof ServerLevel level) {
			ensurePrepared(level);
		}
		relocateIfStranded(player);
	}

	/** 隔离自检：地面可走、三个虫洞彼此独立且位于地面。 */
	public static boolean selfTest(ServerLevel red) {
		// 虫洞坐标存档编解码往返。
		if (!Scp3001Wormholes.selfTest()) {
			return false;
		}
		if (!prepare(red)) {
			return false;
		}
		List<BlockPos> list = WORMHOLES.get(red.dimension());
		if (list == null || list.size() != WORMHOLE_COUNT) {
			return false;
		}
		for (BlockPos hole : list) {
			if (hole.getY() != WALK_Y || !isValidHolePosition(hole)) {
				return false;
			}
			if (!red.getBlockState(hole).is(com.scpmod.content.ModBlocks.WORMHOLE)) {
				return false;
			}
			if (red.getBlockState(hole.below()).isAir()) {
				return false;
			}
			if (nearWormhole(red, hole) != true) {
				return false;
			}
		}
		// 任意两个虫洞必须相距 ≥40 格。
		for (int i = 0; i < list.size(); i++) {
			for (int j = i + 1; j < list.size(); j++) {
				if (list.get(i).distSqr(list.get(j)) < WORMHOLE_SPACING * WORMHOLE_SPACING) {
					return false;
				}
			}
		}
		// 原点地面必须是实心的，玩家才不会掉出世界。
		if (red.getBlockState(new BlockPos(0, GROUND_Y, 0)).isAir()) {
			return false;
		}
		// LSS 控制面板必须存在（prepare 会在缺失时补放，清理设备不得删掉它）。
		if (!red.getBlockState(new BlockPos(1, WALK_Y, 0)).is(com.scpmod.content.ModBlocks.LSS_PANEL)) {
			return false;
		}
		// 模拟服务器重启：运行时索引被清空后，ensurePrepared 应恢复出同一组虫洞位置。
		List<BlockPos> before = List.copyOf(list);
		WORMHOLES.remove(red.dimension());
		LAST_SWEEP.remove(red.dimension());
		if (!ensurePrepared(red)) {
			return false;
		}
		List<BlockPos> after = WORMHOLES.get(red.dimension());
		if (after == null || !after.equals(before)) {
			return false;
		}
		// 固定生成点不覆盖已有设备：把其中一个虫洞位置换成现实锚，模拟"管理员在这里放了设备"，
		// 再模拟重启恢复 —— 该位置必须保持现实锚，虫洞另寻空位补足 3 个。
		BlockPos occupied = before.get(0);
		red.setBlockAndUpdate(occupied, com.scpmod.content.ModBlocks.SCRANTON_ANCHOR.defaultBlockState());
		WORMHOLES.remove(red.dimension());
		LAST_SWEEP.remove(red.dimension());
		if (!ensurePrepared(red)) {
			return false;
		}
		List<BlockPos> afterReplace = WORMHOLES.get(red.dimension());
		if (afterReplace == null || afterReplace.size() != WORMHOLE_COUNT) {
			return false;
		}
		if (afterReplace.contains(occupied)) {
			return false;
		}
		if (!red.getBlockState(occupied).is(com.scpmod.content.ModBlocks.SCRANTON_ANCHOR)) {
			return false;
		}
		// 地图上不能存在未登记的虫洞（旧实现会多出一个没有安全区/悬停传送的虫洞）。
		if (!matchesPhysical(red, afterReplace)) {
			return false;
		}
		// 移除占用原虫洞位置的设备后再重启：已登记的 3 个位置保持不变，原位置不会重新长出虫洞。
		red.setBlockAndUpdate(occupied, Blocks.AIR.defaultBlockState());
		WORMHOLES.remove(red.dimension());
		LAST_SWEEP.remove(red.dimension());
		if (!ensurePrepared(red)) {
			return false;
		}
		List<BlockPos> afterReleased = WORMHOLES.get(red.dimension());
		if (afterReleased == null || !new java.util.HashSet<>(afterReleased)
				.equals(new java.util.HashSet<>(afterReplace))) {
			return false;
		}
		if (!red.getBlockState(occupied).isAir()) {
			return false;
		}
		if (!matchesPhysical(red, afterReleased)) {
			return false;
		}
		// 旧存档（没有坐标存档）：已加载区块里原有的虫洞应被采纳为登记位置，而不是另造一批。
		Scp3001Wormholes.get(red).setPositions(List.of());
		WORMHOLES.remove(red.dimension());
		LAST_SWEEP.remove(red.dimension());
		if (!ensurePrepared(red)) {
			return false;
		}
		List<BlockPos> adopted = WORMHOLES.get(red.dimension());
		if (adopted == null || adopted.size() != WORMHOLE_COUNT || !new java.util.HashSet<>(adopted)
				.equals(new java.util.HashSet<>(afterReplace))) {
			return false;
		}
		if (!matchesPhysical(red, adopted)) {
			return false;
		}
		// 旧存档/管理员留下的未登记虫洞（索引已满）：应被删除，地图上只剩登记的 3 个。
		BlockPos stray = findStraySpot(red, adopted);
		if (stray == null) {
			return false;
		}
		if (red.getBlockState(stray.below()).isAir()) {
			red.setBlockAndUpdate(stray.below(), Blocks.BARRIER.defaultBlockState());
		}
		red.setBlockAndUpdate(stray, com.scpmod.content.ModBlocks.WORMHOLE.defaultBlockState());
		WORMHOLES.remove(red.dimension());
		LAST_SWEEP.remove(red.dimension());
		if (!ensurePrepared(red)) {
			return false;
		}
		List<BlockPos> cleaned = WORMHOLES.get(red.dimension());
		if (cleaned == null || cleaned.size() != WORMHOLE_COUNT || cleaned.contains(stray)) {
			return false;
		}
		if (!red.getBlockState(stray).isAir()) {
			return false;
		}
		if (!matchesPhysical(red, cleaned)) {
			return false;
		}
		// 坐标存档必须与运行时索引一致。
		List<BlockPos> persisted = Scp3001Wormholes.get(red).positions();
		if (persisted.size() != WORMHOLE_COUNT
				|| !new java.util.HashSet<>(persisted).equals(new java.util.HashSet<>(cleaned))) {
			return false;
		}
		// 圆环校验（缺 1 个虫洞时）：出生点 (0,1,0) 的非法虫洞不得被旧存档采纳/持久化，
		// 否则玩家一进入红现实就站在虫洞上被立刻传送回去。这里同时模拟旧存档首次迁移
		// （坐标存档为空）——旧版候选坐标会被主动找回，原点虫洞则被删除。
		BlockPos originHole = new BlockPos(0, WALK_Y, 0);
		BlockPos removedHole = cleaned.get(0);
		red.setBlockAndUpdate(removedHole, Blocks.AIR.defaultBlockState());
		red.setBlockAndUpdate(originHole, com.scpmod.content.ModBlocks.WORMHOLE.defaultBlockState());
		Scp3001Wormholes.get(red).setPositions(List.of());
		WORMHOLES.remove(red.dimension());
		LAST_SWEEP.remove(red.dimension());
		if (!ensurePrepared(red)) {
			return false;
		}
		List<BlockPos> guarded = WORMHOLES.get(red.dimension());
		if (guarded == null || guarded.size() != WORMHOLE_COUNT || guarded.contains(originHole)) {
			return false;
		}
		if (!red.getBlockState(originHole).isAir()) {
			return false;
		}
		for (BlockPos hole : guarded) {
			if (!isValidHolePosition(hole)) {
				return false;
			}
		}
		if (!matchesPhysical(red, guarded)) {
			return false;
		}
		List<BlockPos> guardedPersisted = Scp3001Wormholes.get(red).positions();
		if (guardedPersisted.contains(originHole)
				|| !new java.util.HashSet<>(guardedPersisted).equals(new java.util.HashSet<>(guarded))) {
			return false;
		}
		// 读取存档时同样校验圆环：把原点虫洞写进坐标存档，重启恢复时不得采纳/持久化。
		red.setBlockAndUpdate(originHole, com.scpmod.content.ModBlocks.WORMHOLE.defaultBlockState());
		List<BlockPos> forged = new ArrayList<>();
		forged.add(originHole);
		forged.add(guarded.get(1));
		forged.add(guarded.get(2));
		Scp3001Wormholes.get(red).setPositions(forged);
		WORMHOLES.remove(red.dimension());
		LAST_SWEEP.remove(red.dimension());
		if (!ensurePrepared(red)) {
			return false;
		}
		List<BlockPos> validated = WORMHOLES.get(red.dimension());
		if (validated == null || validated.size() != WORMHOLE_COUNT || validated.contains(originHole)) {
			return false;
		}
		if (!red.getBlockState(originHole).isAir()) {
			return false;
		}
		for (BlockPos hole : validated) {
			if (!isValidHolePosition(hole)) {
				return false;
			}
		}
		if (!matchesPhysical(red, validated)) {
			return false;
		}
		List<BlockPos> validatedPersisted = Scp3001Wormholes.get(red).positions();
		return validatedPersisted.size() == WORMHOLE_COUNT
				&& !validatedPersisted.contains(originHole)
				&& new java.util.HashSet<>(validatedPersisted).equals(new java.util.HashSet<>(validated));
	}

	/** 已加载区块里实际存在的虫洞方块，必须与运行时索引完全一致（不允许未登记虫洞）。 */
	private static boolean matchesPhysical(ServerLevel level, List<BlockPos> list) {
		var physical = new java.util.HashSet<>(scanLoadedWormholes(level));
		return physical.equals(new java.util.HashSet<>(list));
	}

	/** 找一个距现有虫洞 ≥50 格、位于选址范围内的空气位置（用于模拟旧版本遗留的多余虫洞）。 */
	private static BlockPos findStraySpot(ServerLevel level, List<BlockPos> list) {
		for (double dist = WORMHOLE_MAX; dist >= WORMHOLE_MIN; dist -= 5.0D) {
			for (int degree = 0; degree < 360; degree += 3) {
				double angle = Math.toRadians(degree);
				int x = (int) Math.round(Math.cos(angle) * dist);
				int z = (int) Math.round(Math.sin(angle) * dist);
				BlockPos hole = new BlockPos(x, WALK_Y, z);
				boolean far = true;
				for (BlockPos other : list) {
					if (other.distSqr(hole) < 50.0D * 50.0D) {
						far = false;
						break;
					}
				}
				if (!far) {
					continue;
				}
				level.getChunk(hole);
				if (level.getBlockState(hole).isAir()) {
					return hole;
				}
			}
		}
		return null;
	}
}
