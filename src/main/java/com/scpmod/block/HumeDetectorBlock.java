package com.scpmod.block;

import com.scpmod.block.entity.HumeDetectorBlockEntity;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 固定式休谟探测器（Q29/Q30/Q53）。
 *
 * <p>独立方块，专责测量与红石输出，与现实锚分开：
 * 持续测量环境休谟，红石/比较器按 0~1000 → 0~15 输出，并记录近期变化。
 * 右键打开面板查看当前读数与曲线（不导出到物品）。
 */
public class HumeDetectorBlock extends BaseEntityBlock {
	public HumeDetectorBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(HumeDetectorBlock::new);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new HumeDetectorBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide()) {
			return null;
		}
		return (tickLevel, pos, tickState, blockEntity) -> {
			if (blockEntity instanceof HumeDetectorBlockEntity detector) {
				HumeDetectorBlockEntity.serverTick(tickLevel, pos, tickState, detector);
			}
		};
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hitResult) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (level instanceof ServerLevel serverLevel
				&& level.getBlockEntity(pos) instanceof HumeDetectorBlockEntity detector
				&& player instanceof ServerPlayer serverPlayer) {
			// 打开面板时立刻采一次样，保证第一条读数不是“等待采样”。
			detector.primeIfNeeded(serverLevel);
			ServerPlayNetworking.send(serverPlayer, detector.buildPayload(serverLevel, true));
		}
		return InteractionResult.SUCCESS;
	}

	// ---- 红石 / 比较器输出 ----

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
		return signalAt(level, pos);
	}

	@Override
	protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
		return signalAt(level, pos);
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
		return signalAt(level, pos);
	}

	private static int signalAt(BlockGetter level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof HumeDetectorBlockEntity detector ? detector.signal() : 0;
	}

	/**
	 * 拆除/被替换后输出归零。除了通知本位置周围，还要通知相邻方块的周围——
	 * 强充能经过一层实心方块（探测器 → 石头 → 红石灯）时，灯需要再收到一次更新，
	 * 否则把亮着的探测器直接挖掉后灯可能保持卡亮。
	 */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		var block = state.getBlock();
		level.updateNeighborsAt(pos, block);
		level.updateNeighbourForOutputSignal(pos, block);
		for (Direction direction : Direction.values()) {
			BlockPos neighbor = pos.relative(direction);
			level.updateNeighborsAt(neighbor, block);
			level.updateNeighbourForOutputSignal(neighbor, block);
		}
	}
}
