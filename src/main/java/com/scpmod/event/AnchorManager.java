package com.scpmod.event;

import com.scpmod.config.HumeConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 现实锚登记处。
 *
 * <p>激活状态保存在方块的 BlockEntity 里（会随存档持久化），
 * 由方块实体的加载/移除生命周期注册或注销；这里只保存运行时索引。
 */
public final class AnchorManager {
	/** 核心区半径：此范围内环境休谟固定为基准值。 */
	public static final double CORE_RADIUS = 6.0D;

	private static final Map<ResourceKey<Level>, Set<Long>> ACTIVE = new HashMap<>();

	private AnchorManager() {
	}

	public static double radius() {
		return Math.max(CORE_RADIUS + 1.0D, HumeConfig.get().anchorRadius);
	}

	public static void register(ServerLevel level, BlockPos pos) {
		ACTIVE.computeIfAbsent(level.dimension(), key -> new HashSet<>()).add(pos.asLong());
	}

	public static void unregister(ServerLevel level, BlockPos pos) {
		Set<Long> set = ACTIVE.get(level.dimension());
		if (set != null) {
			set.remove(pos.asLong());
			if (set.isEmpty()) {
				ACTIVE.remove(level.dimension());
			}
		}
	}

	/** 0 = 无影响，1 = 完全固定在基准值。 */
	public static double strengthAt(ServerLevel level, BlockPos pos) {
		Set<Long> set = ACTIVE.get(level.dimension());
		if (set == null || set.isEmpty()) {
			return 0.0D;
		}
		double radius = radius();
		double span = radius - CORE_RADIUS;
		double best = 0.0D;
		for (long packed : set) {
			BlockPos anchor = BlockPos.of(packed);
			double dx = anchor.getX() + 0.5D - (pos.getX() + 0.5D);
			double dy = anchor.getY() + 0.5D - (pos.getY() + 0.5D);
			double dz = anchor.getZ() + 0.5D - (pos.getZ() + 0.5D);
			double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (dist > radius) {
				continue;
			}
			double strength = dist <= CORE_RADIUS ? 1.0D : 1.0D - (dist - CORE_RADIUS) / span;
			best = Math.max(best, strength);
		}
		return best;
	}

	public static boolean coreAt(ServerLevel level, BlockPos pos) {
		return strengthAt(level, pos) >= 0.999D;
	}

	public static void clear() {
		ACTIVE.clear();
	}
}
