package com.scpmod.block;

import com.scpmod.dimension.ModDimensions;
import com.scpmod.event.Scp3001Handler;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 新虫洞——SCP-3001 里的回程出口。
 *
 * <p>原文：那些平行现实「正在逐渐创造出一个新虫洞，通向往……家」。
 * 表现：**微弱发光但无材质**（不可见方块本体），靠近时环境休谟升高，走进去即返回主世界。
 */
public class WormholeBlock extends Block {
	public static final MapCodec<WormholeBlock> CODEC = simpleCodec(WormholeBlock::new);

	public WormholeBlock(BlockBehaviour.Properties properties) {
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
		// 只有身处 SCP-3001 时才生效（防止在主世界误放后当传送门用）
		if (!serverLevel.dimension().equals(ModDimensions.SCP_3001)) {
			return;
		}
		serverLevel.playSound(null, pos, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 1.0F, 1.4F);
		serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL,
				pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 80, 1.0D, 1.0D, 1.0D, 0.3D);
		Scp3001Handler.leave(player);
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
