package com.scpmod.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;

/**
 * 已激活的现实锚位置集合。
 *
 * <p>用一个不可变 record 做键，避免早先「把维度哈希与坐标塞进同一个 long」
 * 造成的高位截断与碰撞问题。
 */
public final class AnchorManager {
	/** 一个锚的唯一标识（维度 + 坐标）。 */
	private record AnchorKey(ResourceKey<Level> dimension, long pos) {
	}

	private static final Set<AnchorKey> ACTIVE = new HashSet<>();
	/** 锚的作用半径（格）。 */
	/** 作用半径（读配置，默认 32 格）。 */
	public static double radius() {
		return com.scpmod.config.HumeConfig.get().anchorRadius;
	}

	private AnchorManager() {
	}

	/** 切换锚的状态，返回切换后是否激活。 */
	public static boolean toggle(ServerLevel level, BlockPos pos) {
		AnchorKey key = new AnchorKey(level.dimension(), pos.asLong());
		if (ACTIVE.contains(key)) {
			ACTIVE.remove(key);
			return false;
		}
		ACTIVE.add(key);
		return true;
	}

	/** 该位置是否被任一激活的锚覆盖。 */
	public static boolean isAnchored(ServerLevel level, BlockPos pos) {
		if (ACTIVE.isEmpty()) {
			return false;
		}
		double radius = radius();
		double r2 = radius * radius;
		for (AnchorKey key : ACTIVE) {
			if (!key.dimension().equals(level.dimension())) {
				continue;
			}
			BlockPos anchor = BlockPos.of(key.pos());
			// 用平方距离判断，避免构造 AABB。
			double dx = anchor.getX() + 0.5D - (pos.getX() + 0.5D);
			double dy = anchor.getY() + 0.5D - (pos.getY() + 0.5D);
			double dz = anchor.getZ() + 0.5D - (pos.getZ() + 0.5D);
			if (dx * dx + dy * dy + dz * dz <= r2) {
				return true;
			}
		}
		return false;
	}

	/** 锚方块被破坏/移除时调用，避免集合里留下幽灵锚。 */
	public static void onBlockRemoved(ServerLevel level, BlockPos pos) {
		ACTIVE.remove(new AnchorKey(level.dimension(), pos.asLong()));
	}

	/** 服务器停止时清空（避免跨存档残留）。 */
	public static void clear() {
		ACTIVE.clear();
	}
}
