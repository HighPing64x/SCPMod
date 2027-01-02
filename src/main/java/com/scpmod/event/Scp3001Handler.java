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
	 * <p>服务器重启后内存里的虫洞索引会被清空，但虫洞方块仍在存档里；
	 * 玩家加入该维度或每次 tick 检查时调用这里，按世界种子确定性恢复同一组虫洞位置。
	 */
	public static boolean ensurePrepared(ServerLevel level) {
		restoreLssPanel(level);
		List<BlockPos> list = WORMHOLES.get(level.dimension());
		if (list != null && list.size() >= WORMHOLE_COUNT && allPresent(level, list)) {
			return true;
		}
		return placeWormholes(level);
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

	private static boolean placeWormholes(ServerLevel level) {
		List<BlockPos> placed = new ArrayList<>();
		java.util.Random random = new java.util.Random(level.getSeed() ^ 0x3001L);
		int attempts = 0;
		// 候选位置若被其他方块/设备占用则跳过（不覆盖），继续用同一个确定性随机序列找下一个空位。
		// 这样重启后同一组位置会被稳定恢复；被管理员改动的位置也不会被覆盖回虫洞。
		while (placed.size() < WORMHOLE_COUNT && attempts < 2000) {
			attempts++;
			double angle = random.nextDouble() * Math.PI * 2.0D;
			double dist = WORMHOLE_MIN + random.nextDouble() * (WORMHOLE_MAX - WORMHOLE_MIN);
			int x = (int) Math.round(Math.cos(angle) * dist);
			int z = (int) Math.round(Math.sin(angle) * dist);
			BlockPos hole = new BlockPos(x, WALK_Y, z);
			boolean tooClose = false;
			for (BlockPos other : placed) {
				if (other.distSqr(hole) < 40.0D * 40.0D) {
					tooClose = true;
					break;
				}
			}
			if (tooClose) {
				continue;
			}
			level.getChunk(hole);
			var existing = level.getBlockState(hole);
			if (existing.is(com.scpmod.content.ModBlocks.WORMHOLE)) {
				// 已存在的虫洞（例如重启前摆放的）直接收入索引。
				placed.add(hole);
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
		if (placed.size() < WORMHOLE_COUNT) {
			return false;
		}
		WORMHOLES.put(level.dimension(), placed);
		return true;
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
		if (!prepare(red)) {
			return false;
		}
		List<BlockPos> list = WORMHOLES.get(red.dimension());
		if (list == null || list.size() != WORMHOLE_COUNT) {
			return false;
		}
		for (BlockPos hole : list) {
			if (hole.getY() != WALK_Y) {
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
		return true;
	}
}
