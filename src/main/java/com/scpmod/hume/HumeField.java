package com.scpmod.hume;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * 区域休谟场：每个维度一个基底值，可被「现实扭曲区」临时覆盖。
 *
 * <p>默认：主世界 / 下界 / 末地 都是 100（正常），SCP-3001 维度为 3.2。
 */
public final class HumeField {
	private static final Map<ResourceKey<Level>, Double> BASE = new HashMap<>();
	private static final Map<ResourceKey<Level>, Double> OVERRIDE = new HashMap<>();

	static {
		BASE.put(Level.OVERWORLD, Hume.OVERWORLD);
		BASE.put(Level.NETHER, Hume.NETHER);
		BASE.put(Level.END, Hume.END);
		BASE.put(com.scpmod.dimension.ModDimensions.SCP_3001, Hume.SCP_3001);
	}

	private HumeField() {
	}

	/** 查询某维度的当前环境休谟。 */
	public static double get(Level level) {
		ResourceKey<Level> key = level.dimension();
		Double override = OVERRIDE.get(key);
		if (override != null) {
			return override;
		}
		return BASE.getOrDefault(key, Hume.BASELINE);
	}

	/** 末地：主岛区的边界（格）。 */
	private static final double END_MAIN_RADIUS = 1000.0D;
	/** 末地：休谟衰减到最低点所需的额外距离（格）。 */
	private static final double END_FALLOFF = 2000.0D;
	/** 虫洞浓稠区半径（格）。 */
	private static final double WORMHOLE_RADIUS = 8.0D;

	/**
	 * 带位置的环境休谟查询（会考虑末地虚空与虫洞浓稠区）。
	 */
	public static double getAt(Level level, net.minecraft.core.BlockPos pos) {
		double base = get(level);
		// 末地：距离原点越远，休谟越低（主岛 1000 格内为 END，向外线性衰减到 END_VOID）。
		if (level.dimension().equals(Level.END)) {
			double dist = Math.sqrt((double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ());
			if (dist > END_MAIN_RADIUS) {
				double t = Math.min(1.0D, (dist - END_MAIN_RADIUS) / END_FALLOFF);
				base = Hume.END + (Hume.END_VOID - Hume.END) * t;
			}
		}
		// 虫洞附近的「浓稠区」：环境休谟显著升高，便于康德计数器定位
		if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
			double boost = scanWormholeBoost(serverLevel, pos);
			if (boost > base) {
				base = boost;
			}
		}
		return base;
	}

	/** 扫描附近是否有虫洞方块，返回该处应有环境休谟（无则 0）。 */
	private static double scanWormholeBoost(net.minecraft.server.level.ServerLevel level,
			net.minecraft.core.BlockPos pos) {
		int r = (int) Math.ceil(WORMHOLE_RADIUS);
		net.minecraft.core.BlockPos.MutableBlockPos cursor = new net.minecraft.core.BlockPos.MutableBlockPos();
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dy * dy + dz * dz > WORMHOLE_RADIUS * WORMHOLE_RADIUS) {
						continue;
					}
					cursor.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
					if (level.getBlockState(cursor).is(com.scpmod.content.ModBlocks.WORMHOLE)) {
						return wormholeBoost;
					}
				}
			}
		}
		return 0.0D;
	}

	/**
	 * 虫洞周围的「浓稠区」：在 SCP-3001 等低休谟维度里，
	 * 虫洞附近 8 格的环境休谟会显著升高（便于康德计数器定位）。
	 */
	public static double wormholeBoost = 30.0D;

	/** 修改某维度的基底休谟（供配置文件/指令用）。 */
	public static void setBase(ResourceKey<Level> dimension, double hume) {
		BASE.put(dimension, Double.isFinite(hume) ? Math.max(0.0D, hume) : Hume.BASELINE);
	}

	/** 临时覆盖（事件用），设为 null 取消覆盖。 */
	public static void override(ResourceKey<Level> dimension, Double hume) {
		if (hume == null) {
			OVERRIDE.remove(dimension);
		} else {
			OVERRIDE.put(dimension, Double.isFinite(hume) ? Math.max(0.0D, hume) : Hume.BASELINE);
		}
	}
}
