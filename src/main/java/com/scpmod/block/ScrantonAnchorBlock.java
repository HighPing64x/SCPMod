package com.scpmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 斯克兰顿现实锚（Scranton Reality Anchor）。
 *
 * <p>原文中基金会用来把某个区域的休谟**固定**在基准值（100）的装置，
 * 是收容现实扭曲类异常的核心设备。在这里：右键开/关，开启时把周围 32 格内
 * 玩家身上的「环境同化」效果抵消——即自身休谟不再被环境拉低。
 */
public class ScrantonAnchorBlock extends Block {
	public ScrantonAnchorBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(net.minecraft.world.level.block.state.BlockState state,
			Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
			boolean active = com.scpmod.event.AnchorManager.toggle(serverLevel, pos);
			serverPlayer.sendSystemMessage(Component.translatable(
					active ? "message.scpmod.anchor.on" : "message.scpmod.anchor.off"));
			serverLevel.playSound(null, pos, active ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
					SoundSource.BLOCKS, 1.0F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}
}
