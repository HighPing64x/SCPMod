package com.scpmod.block;

import com.scpmod.dimension.ModDimensions;
import com.scpmod.event.Scp3001Handler;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 「朗-斯克兰顿稳定器」（LSS）实验装置。
 *
 * <p>原文：Site-120 现实实验室 A 中数台 LSS 在一次意外地震中被破坏，
 * 斯克兰顿博士因此被传送至 SCP-3001。
 * 本实现：右键启动 → 3 秒过载倒计时（有音效与粒子预警）→ 把玩家吸进 SCP-3001。
 */
public class LssDeviceBlock extends Block {
	public static final MapCodec<LssDeviceBlock> CODEC = simpleCodec(LssDeviceBlock::new);
	private static final int OVERLOAD_TICKS = 60;

	public LssDeviceBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hitResult) {
		if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)
				|| !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		if (serverLevel.dimension().equals(ModDimensions.SCP_3001)) {
			serverPlayer.sendSystemMessage(Component.translatable("message.scpmod.lss.in_3001"));
			return InteractionResult.SUCCESS;
		}
		// 原文式的「不可阻止的过载」：先警告，几秒后强制传送
		serverPlayer.sendSystemMessage(Component.translatable("message.scpmod.lss.start"));
		serverLevel.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 0.6F);
		serverLevel.scheduleTick(pos, this, OVERLOAD_TICKS);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
		super.tick(state, level, pos, random);
		// 过载瞬间：把附近 6 格内的所有玩家吸进去
		level.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 2.0F, 0.5F);
		level.sendParticles(ParticleTypes.PORTAL,
				pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 120, 2.0D, 2.0D, 2.0D, 0.8D);
		for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class,
				new net.minecraft.world.phys.AABB(pos).inflate(6.0D))) {
			Scp3001Handler.enter(player);
		}
	}
}
