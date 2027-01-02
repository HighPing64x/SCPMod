package com.scpmod.block;

import com.scpmod.block.entity.ScrantonAnchorBlockEntity;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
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
 * <p>右键打开小面板（显示环境休谟、自身休谟、激活状态），面板上切换开关（Q48/Q51）。
 * 激活时把周围环境休谟拉向基准值 100：核心 6 格恒为 100，向外线性过渡；
 * 多个锚的重叠处取最强（max）。激活状态由方块实体保存，重启后保持。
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
		// 只打开面板；开关由面板上的按钮（AnchorTogglePayload）触发。
		ServerPlayNetworking.send(serverPlayer, anchor.buildPanelPayload(serverPlayer, true));
		return InteractionResult.SUCCESS;
	}
}
