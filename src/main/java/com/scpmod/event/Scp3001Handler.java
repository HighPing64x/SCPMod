package com.scpmod.event;

import com.scpmod.dimension.ModDimensions;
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

	private static final com.scpmod.util.PlayerStateStore<Integer> DECAY_COUNTERS =
			com.scpmod.util.PlayerStates.create();
	/** 每个世界已摆放的虫洞位置（运行时索引，停服清理）。 */
	private static final Map<ResourceKey<Level>, List<BlockPos>> WORMHOLES = new HashMap<>();

	private Scp3001Handler() {
	}

	public static void forget(UUID uuid) {
		DECAY_COUNTERS.remove(uuid);
	}

	public static void clear() {
		WORMHOLES.clear();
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

	/** 确保某个世界已经布置好可行走地面与虫洞。 */
	public static boolean prepare(ServerLevel level) {
		ensureGround(level, new BlockPos(0, WALK_Y, 0));
		List<BlockPos> list = WORMHOLES.get(level.dimension());
		if (list != null && list.size() >= WORMHOLE_COUNT && allPresent(level, list)) {
			return true;
		}
		return placeWormholes(level);
	}

	private static boolean allPresent(ServerLevel level, List<BlockPos> list) {
		for (BlockPos pos : list) {
			if (!level.getBlockState(pos).is(com.scpmod.content.ModBlocks.WORMHOLE)) {
				return false;
			}
		}
		return true;
	}

	/** 只补上缺失的地面，不清空玩家已有方块。 */
	private static void ensureGround(ServerLevel level, BlockPos center) {
		level.getChunk(center);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				BlockPos ground = new BlockPos(center.getX() + dx, GROUND_Y, center.getZ() + dz);
				if (level.getBlockState(ground).isAir()) {
					level.setBlockAndUpdate(ground, Blocks.BARRIER.defaultBlockState());
				}
				for (int dy = 0; dy <= 2; dy++) {
					BlockPos air = new BlockPos(center.getX() + dx, WALK_Y + dy, center.getZ() + dz);
					if (!level.getBlockState(air).isAir()) {
						level.setBlockAndUpdate(air, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
	}

	private static boolean placeWormholes(ServerLevel level) {
		List<BlockPos> placed = new ArrayList<>();
		java.util.Random random = new java.util.Random(level.getSeed() ^ 0x3001L);
		int attempts = 0;
		while (placed.size() < WORMHOLE_COUNT && attempts < 200) {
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

	/** 把玩家送进红现实。 */
	public static boolean enter(ServerPlayer player) {
		ServerLevel target = player.level().getServer().getLevel(ModDimensions.SCP_3001);
		if (target == null) {
			return false;
		}
		boolean prepared = prepare(target);
		BlockPos spawn = new BlockPos(0, WALK_Y, 0);
		target.setBlockAndUpdate(new BlockPos(1, WALK_Y, 0), com.scpmod.content.ModBlocks.LSS_PANEL.defaultBlockState());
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
		if (player.getY() <= WALK_Y + 8) {
			return false;
		}
		prepare(level);
		player.teleportTo(level, 0.5D, WALK_Y, 0.5D, java.util.Set.of(), player.getYRot(), player.getXRot(), false);
		player.sendSystemMessage(Component.translatable("message.scpmod.scp3001.relocated"));
		return true;
	}

	/** 玩家加入时调用。 */
	public static void onJoin(ServerPlayer player) {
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
		return !red.getBlockState(new BlockPos(0, GROUND_Y, 0)).isAir();
	}
}
