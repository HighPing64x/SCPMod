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

/** SCP-3001「红实体现实」：进入后施加持续的失明/缓慢，只有远处一点红光。 */
public final class Scp3001Handler {
	private Scp3001Handler() {
	}

	/**
	 * 物质腐坏：在 SCP-3001 中，随身物品以极低速率损毁
	 * （原文：物质以非常低的速率腐坏；长时间暴露会加速）。
	 */
	private static int decayCounter;

	public static void decayTick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		// 每 200 tick 随机损伤一件物品 1 点耐久（或消耗 1 个食物）。
		// 用独立计数器而非 tickCount：tickCount 依赖实体年龄，进入时机不对会很久不触发。
		if (++decayCounter % 10 != 0) {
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

	/** 从 SCP-3001 返回主世界（原文：靠 LSS 面板的意外副作用返回）。 */
	public static void leave(ServerPlayer player) {
		ServerLevel overworld = player.level().getServer().getLevel(Level.OVERWORLD);
		if (overworld == null) {
			return;
		}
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
		// 不直接把休谟设为 3.2：从当前值开始，由 HumeHandler 按环境同化速度**缓慢下降**。
		// （原文：长时间暴露才会使物质休谟逐渐接近 SCP-3001 本身。）
		// 进入时只给短暂的视觉/行动压制，不做数值突变。
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 10, 0, false, false, false));
		com.scpmod.item.ScpDocumentItem.record(player, "scp_3001");
	}
}
