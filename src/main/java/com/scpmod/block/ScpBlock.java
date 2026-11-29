package com.scpmod.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Function;

/**
 * 所有「普通方块」（无 BlockEntity）的基类。
 *
 * <p>消除每个方块类里重复的 MapCodec 样板，同时保证 **codec 是类型专用的**
 * （由传入的构造器引用生成），不会像复用 {@code Block.CODEC} 那样退化成基础 Block。
 *
 * <p>用法：
 * <pre>{@code
 * public class MyBlock extends ScpBlock {
 *     public MyBlock(BlockBehaviour.Properties properties) {
 *         super(properties, MyBlock::new);   // ← 只需多传一个构造器引用
 *     }
 * }
 * }</pre>
 *
 * <p>需要 BlockEntity 的方块请继承 {@code BaseEntityBlock}。
 */
public abstract class ScpBlock extends Block {
	private final MapCodec<? extends Block> selfCodec;

	/**
	 * @param properties 方块属性（id 已由 Registrar 注入）
	 * @param factory    本类的构造器引用，用于生成类型专用 codec
	 */
	protected ScpBlock(BlockBehaviour.Properties properties,
			Function<BlockBehaviour.Properties, Block> factory) {
		super(properties);
		this.selfCodec = simpleCodec(factory);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return selfCodec;
	}
}
