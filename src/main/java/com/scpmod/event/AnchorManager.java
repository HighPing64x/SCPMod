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

	/** 核心区半径：此范围内休谟被完全固定在基准值。 */
	private static final double CORE_RADIUS = 6.0D;

	/**
	 * 该位置受到的「锚定强度」0~1（0 = 无影响，1 = 完全固定）。
	 *
	 * <p>距离越近越强：核心区（6 格）内为 1.0，之后到作用半径线性衰减到 0。
	 */
	public static double strengthAt(ServerLevel level, BlockPos pos) {
		if (ACTIVE.isEmpty()) {
			return 0.0D;
		}
		double radius = radius();
		double best = 0.0D;
		for (AnchorKey key : ACTIVE) {
			if (!key.dimension().equals(level.dimension())) {
				continue;
			}
			BlockPos anchor = BlockPos.of(key.pos());
			double dx = anchor.getX() + 0.5D - (pos.getX() + 0.5D);
			double dy = anchor.getY() + 0.5D - (pos.getY() + 0.5D);
			double dz = anchor.getZ() + 0.5D - (pos.getZ() + 0.5D);
			double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (dist > radius) {
				continue;
			}
			// 核心区完全固定；过渡区线性衰减
			double strength = dist <= CORE_RADIUS
					? 1.0D
					: 1.0D - (dist - CORE_RADIUS) / Math.max(0.001D, radius - CORE_RADIUS);
			best = Math.max(best, strength);
		}
		return best;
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
