package com.scpmod.item;

import com.scpmod.hume.Hume;
import com.scpmod.hume.HumeField;
import com.scpmod.hume.PlayerHume;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 康德计数器（Kant Counter）——基金会用来测量休谟的仪器。
 *
 * <p>原文：由两个通往「基准口袋现实」（分别固定在 100 与 0）的传送门构成，
 * 通过对比得到局部区域的休谟读数。这里简化为右键读取：
 * 环境休谟 / 自身休谟 / 两者差值与判定。
 */
public class KantCounterItem extends Item {
	public KantCounterItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = serverPlayer.getItemInHand(hand);
		if (serverPlayer.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.FAIL;
		}
		serverPlayer.getCooldowns().addCooldown(stack, 20);

		double ambient = HumeField.getAt(level, serverPlayer.blockPosition());
		double own = PlayerHume.get(serverPlayer);
		serverPlayer.sendSystemMessage(Component.literal("── 康德计数器 ──").withStyle(ChatFormatting.GOLD));
		serverPlayer.sendSystemMessage(Component.literal("环境休谟：" + Hume.format(ambient))
				.withStyle(ambient < 50.0D ? ChatFormatting.RED : ChatFormatting.GRAY));
		serverPlayer.sendSystemMessage(Component.literal("自身休谟：" + Hume.format(own))
				.withStyle(own < 50.0D ? ChatFormatting.RED : ChatFormatting.GRAY));
		// 差值判定：环境低于自身 → 正在被稀释
		double diff = ambient - own;
		if (diff < -5.0D) {
			serverPlayer.sendSystemMessage(Component.translatable("message.scpmod.kant.diluting")
					.withStyle(ChatFormatting.DARK_RED));
		} else if (diff > 5.0D) {
			serverPlayer.sendSystemMessage(Component.translatable("message.scpmod.kant.enriching")
					.withStyle(ChatFormatting.AQUA));
		} else {
			serverPlayer.sendSystemMessage(Component.translatable("message.scpmod.kant.stable")
					.withStyle(ChatFormatting.DARK_GRAY));
		}
		// 在 SCP-3001 里测量会记录该异常
		if (level.dimension().equals(com.scpmod.dimension.ModDimensions.SCP_3001)) {
			ScpDocumentItem.record(serverPlayer, "scp_3001");
		}
		level.playSound(null, serverPlayer.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
				SoundSource.PLAYERS, 0.3F, 1.8F);
		return InteractionResult.SUCCESS;
	}
}
