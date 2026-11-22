package com.scpmod.event;

import com.scpmod.dimension.ModDimensions;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

/**
 * SCP-3001 内的限制：**无法放置方块、无法破坏方块**。
 *
 * <p>原文中那个空间几乎什么都没有，斯克兰顿博士也没有材料可用；
 * 在这里表现为「现实太过稀薄，任何结构都无法维持」。
 */
public final class Scp3001Restrictions {
	private Scp3001Restrictions() {
	}

	public static void register() {
		// 1) 禁止放置方块（仅拦「可放置的方块物品」，不拦康德计数器、食物等普通使用）
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (level.isClientSide() || !level.dimension().equals(ModDimensions.SCP_3001)) {
				return InteractionResult.PASS;
			}
			net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
			if (!(stack.getItem() instanceof net.minecraft.world.item.BlockItem)) {
				return InteractionResult.PASS;
			}
			if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
				serverPlayer.sendSystemMessage(Component.translatable("message.scpmod.scp3001.no_build"), true);
			}
			return InteractionResult.FAIL;
		});

		// 2) 禁止破坏方块
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (level.dimension().equals(ModDimensions.SCP_3001)) {
				if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
					serverPlayer.sendSystemMessage(Component.translatable("message.scpmod.scp3001.no_build"), true);
				}
				return false;
			}
			return true;
		});

		// 3) 禁止左键敲方块（防止半破坏动画）
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (!level.isClientSide() && level.dimension().equals(ModDimensions.SCP_3001)) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}
}
