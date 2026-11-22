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
		BASE.put(Level.OVERWORLD, Hume.BASELINE);
		BASE.put(Level.NETHER, Hume.BASELINE);
		BASE.put(Level.END, Hume.BASELINE);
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

	/** 修改某维度的基底休谟（供配置文件/指令用）。 */
	public static void setBase(ResourceKey<Level> dimension, double hume) {
		BASE.put(dimension, Math.max(0.0D, hume));
	}

	/** 临时覆盖（事件用），设为 null 取消覆盖。 */
	public static void override(ResourceKey<Level> dimension, Double hume) {
		if (hume == null) {
			OVERRIDE.remove(dimension);
		} else {
			OVERRIDE.put(dimension, Math.max(0.0D, hume));
		}
	}
}
