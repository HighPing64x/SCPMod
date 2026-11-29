package com.scpmod.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 所有「普通方块」（无 BlockEntity）的基类。
 *
 * <p>消除每个方块类里重复两行的样板：
 * <pre>{@code
 * public static final MapCodec<XBlock> CODEC = simpleCodec(XBlock::new);
 * @Override protected MapCodec<? extends Block> codec() { return CODEC; }
 * }</pre>
 * 这些方块只由代码注册（不走数据包反序列化），因此直接复用 {@link Block#CODEC} 即可。
 *
 * <p>需要 BlockEntity 的方块请继承 {@code BaseEntityBlock}。
 */
public abstract class ScpBlock extends Block {
	protected ScpBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return Block.CODEC;
	}
}
