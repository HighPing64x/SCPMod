package com.scpmod.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 所有「普通方块」（无 BlockEntity）的基类。
 *
 * <p>存在的意义：给后续 SCP 的简单方块一个统一父类，便于集中加通用行为
 * （例如统一材质、统一破坏规则）；同时避免每个类重复写样板。
 *
 * <p>**不需要写 MapCodec**：{@link Block} 自身已提供具体实现，
 * 子类只要一个普通构造器即可：
 * <pre>{@code
 * public class MyBlock extends ScpBlock {
 *     public MyBlock(BlockBehaviour.Properties properties) {
 *         super(properties);
 *     }
 * }
 * }</pre>
 *
 * <p>需要 BlockEntity 的方块请继承 {@code BaseEntityBlock}。
 */
public abstract class ScpBlock extends Block {
	protected ScpBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}
}
