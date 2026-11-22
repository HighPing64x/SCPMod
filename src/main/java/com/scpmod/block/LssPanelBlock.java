package com.scpmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 「朗-斯克兰顿稳定器」（LSS）控制面板残骸：SCP-3001 原点那一盏仍在闪烁的小红灯。
 *
 * <p>原文：斯克兰顿博士靠它的指示灯判断自己还活着；面板本身保存着记录。
 * 这里作为 SCP-3001 的原点标记与唯一光源（微弱红光）。
 */
public class LssPanelBlock extends Block {
	/** 0 = 暗，1 = 亮（每 tick 交替，形成闪烁）。 */
	public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 1);

	public LssPanelBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(PHASE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PHASE);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return true;
	}

	@Override
	protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
			net.minecraft.util.RandomSource random) {
		level.setBlock(pos, state.setValue(PHASE, state.getValue(PHASE) == 0 ? 1 : 0), 2);
	}

	@Override
	protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state,
			net.minecraft.world.level.Level level, BlockPos pos,
			net.minecraft.world.entity.player.Player player,
			net.minecraft.world.phys.BlockHitResult hitResult) {
		if (level.isClientSide()) {
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			// 原文：斯克兰顿博士用这台面板记录自己的经历。
			com.scpmod.event.LssLog.play(serverPlayer);
			// 读满一轮（7 条）后，面板开始「不稳定」——再次右键就有机会被弹回去，
			// 对应原文中那次意外副作用导致面板与记录一同返回。
			if (com.scpmod.event.LssLog.cyclesCompleted(serverPlayer) >= 1) {
				serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
						"message.scpmod.lss.unstable"));
				com.scpmod.event.Scp3001Handler.leave(serverPlayer);
			}
		}
		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Block.box(4.0D, 0.0D, 4.0D, 12.0D, 6.0D, 12.0D);
	}
}
