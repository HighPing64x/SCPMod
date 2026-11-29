package com.scpmod.event;

import com.scpmod.dimension.ModDimensions;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** SCP-3001「红实体现实」：进入后施加持续的失明/缓慢，只有远处一点红光。 */
public final class Scp3001Handler {
	private Scp3001Handler() {
	}

	/**
	 * 物质腐坏：在 SCP-3001 中，随身物品以极低速率损毁
	 * （原文：物质以非常低的速率腐坏；长时间暴露会加速）。
	 */
	private static final com.scpmod.util.PlayerStateStore<Integer> DECAY_COUNTERS =
			com.scpmod.util.PlayerStates.create();

	public static void forget(UUID uuid) {
		DECAY_COUNTERS.remove(uuid);
	}

	public static void decayTick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		// 每 200 tick 随机损伤一件物品 1 点耐久（或消耗 1 个食物）。
		// 用独立计数器而非 tickCount：tickCount 依赖实体年龄，进入时机不对会很久不触发。
		int counter = DECAY_COUNTERS.merge(player.getUUID(), 1, Integer::sum);
		if (counter % 10 != 0) {
			return;
		}
		var inventory = player.getInventory();
		int size = inventory.getContainerSize();
		int slot = player.getRandom().nextInt(size);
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

	/**
	 * 重置 SCP-3001 原点区域（每次进入都调用）。
	 *
	 * <p>清空一个较大的立方区域并重建落脚点与地面的屏障层，
	 * 这样玩家上次挖掉的东西不会残留。
	 */
	private static void resetOriginArea(ServerLevel level, BlockPos pos) {
		int r = 24;
		// 1) 清空上方空间（y = 64..75）
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				for (int dy = 0; dy <= 11; dy++) {
					level.setBlockAndUpdate(pos.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
				}
			}
		}
		// 2) 重建地面：y = 63 一整层屏障（防止玩家掉出世界）
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				level.setBlockAndUpdate(pos.offset(dx, -1, dz), Blocks.BARRIER.defaultBlockState());
			}
		}
		// 3) 落点铺黑曜石
		level.setBlockAndUpdate(pos.below(), Blocks.OBSIDIAN.defaultBlockState());
	}

	/**
	 * 在原点四周随机散布几个回程虫洞。
	 *
	 * <p>原文：那些平行现实「正在逐渐创造出一个新虫洞，通向往……家」。
	 * 这里放 3 个，距离 60~220 格，玩家需要在黑暗中四处游荡才能找到。
	 */
	private static void spawnWormholes(ServerLevel level, BlockPos origin) {
		java.util.Random random = new java.util.Random(level.getSeed() ^ 3001L);
		int count = 3;
		for (int i = 0; i < count; i++) {
			double angle = random.nextDouble() * Math.PI * 2.0D;
			double dist = 60.0D + random.nextDouble() * 160.0D;
			int x = origin.getX() + (int) (Math.cos(angle) * dist);
			int z = origin.getZ() + (int) (Math.sin(angle) * dist);
			int y = origin.getY() + random.nextInt(3) - 1;
			BlockPos wormhole = new BlockPos(x, y, z);
			level.getChunk(wormhole);
			if (level.getBlockState(wormhole).isAir()) {
				level.setBlockAndUpdate(wormhole, com.scpmod.content.ModBlocks.WORMHOLE.defaultBlockState());
				// 虫洞下方给一块落脚石，避免玩家掉进虚空
				level.setBlockAndUpdate(wormhole.below(), Blocks.OBSIDIAN.defaultBlockState());
			}
		}
	}

	/**
	 * SCP-3001 内的持续环境效果：随着停留时间增加，
	 * 玩家开始出现视野模糊（反胃）、听到低语（环境音）。
	 * 对应原文中斯克兰顿博士逐渐恶化的精神状态。
	 */
	public static void ambientTick(ServerPlayer player, int ticksInside) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		// 每 5 秒检查一次
		if (ticksInside % 100 != 0) {
			return;
		}
		// 环境音（低沉的洞穴声，营造空旷感）
		if (player.getRandom().nextInt(3) == 0) {
			level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.AMBIENT_CAVE.value(),
					net.minecraft.sounds.SoundSource.AMBIENT, 0.25F, 0.35F);
		}
	}

	/**
	 * 低休谟带来的生理反应：**只在自身休谟够低时**才出现反胃，
	 * 而不是按停留时间随机触发。
	 */
	public static void lowHumeEffect(ServerPlayer player, double ownHume) {
		// 自身休谟 > 50 时没有任何不适（离开后仍处于缓冲期也一样）
		if (ownHume > 50.0D) {
			return;
		}
		// 越低越严重：50 → 0 级；25 → 1 级；10 → 2 级
		int amplifier = ownHume > 25.0D ? 0 : (ownHume > 10.0D ? 1 : 2);
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
				net.minecraft.world.effect.MobEffects.NAUSEA, 20 * 8, amplifier, false, false, false));
		// 极低时叠加失明（视野被稀薄的现实吞掉）
		if (ownHume < 10.0D) {
			player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.DARKNESS, 20 * 6, 0, false, false, false));
		}
	}

	/** 从 SCP-3001 返回主世界（原文：靠 LSS 面板的意外副作用返回）。 */
	public static void leave(ServerPlayer player) {
		ServerLevel overworld = player.level().getServer().getLevel(Level.OVERWORLD);
		if (overworld == null) {
			return;
		}
		DECAY_COUNTERS.remove(player.getUUID());
		// 26.2：从服务器的 RespawnData 取全局出生点。
		var respawnData = player.level().getServer().getRespawnData();
		BlockPos spawn = respawnData.pos();
		player.teleportTo(overworld, spawn.getX() + 0.5D, spawn.getY() + 1.0D, spawn.getZ() + 0.5D,
				java.util.Set.of(), player.getYRot(), player.getXRot(), false);
		// 归返缓冲：60 秒内不因休谟过低而撕裂
		HumeHandler.grantGrace(player);
		player.sendSystemMessage(Component.translatable("message.scpmod.scp3001.left"));
	}

	/** 把玩家送入 SCP-3001。 */
public static void enter(ServerPlayer player) {
		ServerLevel target = player.level().getServer().getLevel(ModDimensions.SCP_3001);
		if (target == null) {
			return;
		}
		BlockPos pos = new BlockPos(0, 64, 0);
		// 保证落点区块已加载，否则 setBlock 无效
		target.getChunk(pos);
		resetOriginArea(target, pos);
		DECAY_COUNTERS.remove(player.getUUID());
		// 原点：脚下铺一块黑曜石落脚，旁边放 LSS 控制面板（那盏始终闪烁的小红灯）。
		target.setBlockAndUpdate(pos.below(), Blocks.OBSIDIAN.defaultBlockState());
		// 清空玩家周围，避免卡在方块里
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int dy = 0; dy <= 2; dy++) {
					BlockPos air = pos.offset(dx, dy, dz);
					if (!target.getBlockState(air).isAir()) {
						target.setBlockAndUpdate(air, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
		// LSS 面板放在旁边（不在落点正方格里）
		BlockPos panelPos = pos.offset(1, 0, 0);
		target.setBlockAndUpdate(panelPos, com.scpmod.content.ModBlocks.LSS_PANEL.defaultBlockState());
		player.teleportTo(target, 0.5D, pos.getY(), 0.5D, java.util.Set.of(), player.getYRot(), player.getXRot(), false);
		// 进入时散布几个「新虫洞」作为回程出口（原文：平行现实正在创造出新虫洞）。
		spawnWormholes(target, pos);
		// 不直接把休谟设为 3.2：从当前值开始，由 HumeHandler 缓慢同化。
		// 进入瞬间的表现：短暂全黑 + 虚弱（对应原文里「被扯进虚无」的失重感）
		// 进入时的小标题提示（类似 173 的接近提示）
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.scpmod.scp3001.title")));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.scpmod.scp3001.subtitle")));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 100, 20));
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 12, 0, false, false, false));
		player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 20, 0, false, false, false));
		player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 30, 0, false, false, false));
		target.playSound(null, pos, net.minecraft.sounds.SoundEvents.PORTAL_TRAVEL,
				net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.4F);
		// 落点周围的暗红色粒子（现实稀薄感）
		target.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
				0.5D, pos.getY() + 1.0D, 0.5D, 60, 1.5D, 1.5D, 1.5D, 0.5D);
		com.scpmod.item.ScpDocumentItem.record(player, "scp_3001");
	}
}
