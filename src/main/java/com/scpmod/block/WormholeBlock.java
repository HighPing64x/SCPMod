package com.scpmod.block;

import com.scpmod.dimension.ModDimensions;
import com.scpmod.event.Scp3001Handler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 新虫洞——SCP-3001 里的回程出口。
 *
 * <p>原文：那些平行现实「正在逐渐创造出一个新虫洞，通向往……家」。
 * 表现：**微弱发光但无材质**（不可见方块本体），靠近时环境休谟升高。
 * 走进去、站上去、右键点击、或在它正上方悬停贴近都会返回主世界
 * （不依赖碰撞盒触发：创造模式飞行悬停时也能用）。
 */
public class WormholeBlock extends ScpBlock {
	public WormholeBlock(BlockBehaviour.Properties properties) {
		super(properties);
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
		// 只有身处 SCP-3001 时才生效（防止在主世界误放后当传送门用）
		if (!serverLevel.dimension().equals(ModDimensions.SCP_3001)) {
			return;
		}
		tryLeave(serverLevel, pos, player);
	}

	/** 右键点击虫洞也能尝试离开（创造模式悬停/点击时不必让碰撞盒进入方块）。 */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hitResult) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		if (!serverLevel.dimension().equals(ModDimensions.SCP_3001)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			tryLeave(serverLevel, pos, serverPlayer);
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * 尝试离开红现实；自身休谟过低时 leave 会拒绝传送并给出提示（此时不播放传送特效）。
	 *
	 * @return 是否成功离开
	 */
	private static boolean tryLeave(ServerLevel serverLevel, BlockPos pos, ServerPlayer player) {
		if (!Scp3001Handler.leave(player)) {
			return false;
		}
		serverLevel.playSound(null, pos, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 1.0F, 1.4F);
		serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL,
				pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 80, 1.0D, 1.0D, 1.0D, 0.3D);
		return true;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		// 客户端粒子：明亮的紫白色光柱，便于在黑暗中远远看到
		for (int i = 0; i < 8; i++) {
			level.addParticle(ParticleTypes.END_ROD,
					pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 2.0D,
					pos.getY() + random.nextDouble() * 3.0D,
					pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 2.0D,
					0.0D, 0.02D, 0.0D);
		}
		for (int i = 0; i < 4; i++) {
			level.addParticle(ParticleTypes.REVERSE_PORTAL,
					pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 1.5D,
					pos.getY() + random.nextDouble() * 2.5D,
					pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 1.5D,
					0.0D, 0.03D, 0.0D);
		}
	}
}
