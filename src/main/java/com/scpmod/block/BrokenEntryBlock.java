package com.scpmod.block;

import com.scpmod.dimension.ModDimensions;
import com.scpmod.event.Scp3001Handler;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 「C 类破碎入口」虫洞——SCP-3001 的正式入口。
 *
 * <p>原文：SCP-3001 通过创建瞬时的 C 类「破碎入口」虫洞抵达。
 * 玩家**站上去**即被拉进红现实；右键可查看说明。
 */
public class BrokenEntryBlock extends Block {
	public static final MapCodec<BrokenEntryBlock> CODEC = simpleCodec(BrokenEntryBlock::new);

	public BrokenEntryBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
			net.minecraft.world.entity.InsideBlockEffectApplier applier, boolean stepping) {
		if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (!(entity instanceof ServerPlayer player)) {
			return;
		}
		// 已经在 SCP-3001 里就不重复传送（避免循环）
		if (serverLevel.dimension().equals(ModDimensions.SCP_3001)) {
			return;
		}
		serverLevel.playSound(null, pos, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.6F, 0.5F);
		Scp3001Handler.enter(player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hitResult) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(Component.translatable("message.scpmod.entry.hint"));
		}
		return InteractionResult.SUCCESS;
	}
}
