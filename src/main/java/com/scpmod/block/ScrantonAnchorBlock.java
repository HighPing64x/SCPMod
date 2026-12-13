package com.scpmod.block;

import com.scpmod.block.entity.ScrantonAnchorBlockEntity;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 斯克兰顿现实锚。
 *
 * <p>右键开关；激活时把周围环境休谟抬向基准值：核心 6 格恒为 100，向外线性过渡。
 * 激活状态由方块实体保存，重启后保持。
 */
public class ScrantonAnchorBlock extends BaseEntityBlock {
	public static final MapCodec<ScrantonAnchorBlock> CODEC = simpleCodec(ScrantonAnchorBlock::new);

	public ScrantonAnchorBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ScrantonAnchorBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hitResult) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(level.getBlockEntity(pos) instanceof ScrantonAnchorBlockEntity anchor)
				|| !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		boolean active = anchor.toggle();
		serverPlayer.sendSystemMessage(Component.translatable(
				active ? "message.scpmod.anchor.on" : "message.scpmod.anchor.off"));
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.playSound(null, pos, active ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
					SoundSource.BLOCKS, 1.0F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}
}
