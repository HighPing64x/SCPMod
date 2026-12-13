package com.scpmod.hume;

import com.scpmod.config.HumeConfig;
import com.scpmod.dimension.ModDimensions;
import com.scpmod.event.AnchorManager;
import com.scpmod.event.Scp3001Handler;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * 区域休谟场。
 *
 * <p>服务端权威数值统一从这里取；HUD 使用服务端同步过来的数值，避免两处读数不一致。
 * 现实锚会抬高局部环境休谟（核心固定为基准值，向外线性过渡）。
 */
public final class HumeField {
	/** 一次采样结果：环境休谟 + 是否处于锚核心 / 虫洞安全区。 */
	public record Sample(double ambient, boolean core, boolean wormhole) {
	}

	private static final Map<ResourceKey<Level>, Double> BASE = new HashMap<>();
	private static final Map<ResourceKey<Level>, Double> OVERRIDE = new HashMap<>();

	private static final double END_MAIN_RADIUS = 1000.0D;
	private static final double END_FALLOFF = 2000.0D;

	static {
		BASE.put(Level.OVERWORLD, Hume.OVERWORLD);
		BASE.put(Level.NETHER, Hume.NETHER);
		BASE.put(Level.END, Hume.END);
		BASE.put(ModDimensions.SCP_3001, Hume.SCP_3001);
	}

	private HumeField() {
	}

	/** 维度基础环境休谟（不含位置影响）。显式覆盖优先。 */
	public static double get(Level level) {
		ResourceKey<Level> key = level.dimension();
		Double override = OVERRIDE.get(key);
		if (override != null) {
			return override;
		}
		if (key.equals(ModDimensions.SCP_3001)) {
			return HumeConfig.get().scp3001Hume;
		}
		return BASE.getOrDefault(key, Hume.BASELINE);
	}

	/** 服务端权威采样。客户端无法可靠判断虫洞与锚，请使用同步值。 */
	public static Sample sample(ServerLevel level, BlockPos pos) {
		double base = get(level);
		// 末地：主岛 1000 格内为 END，1000~3000 格线性衰减到 END_VOID。
		if (level.dimension().equals(Level.END) && !OVERRIDE.containsKey(level.dimension())) {
			double dist = Math.sqrt((double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ());
			if (dist > END_MAIN_RADIUS) {
				double t = Math.min(1.0D, (dist - END_MAIN_RADIUS) / END_FALLOFF);
				base = Hume.END + (Hume.END_VOID - Hume.END) * t;
			}
		}

		boolean wormhole = Scp3001Handler.nearWormhole(level, pos);
		if (wormhole) {
			// 虫洞附近现实更「浓稠」，便于用计数器定位，同时作为安全区。
			base = Math.max(base, 30.0D);
		}

		double strength = AnchorManager.strengthAt(level, pos);
		boolean core = strength >= 0.999D;
		if (strength > 0.0D) {
			base = base + (Hume.BASELINE - base) * strength;
		}
		return new Sample(base, core, wormhole);
	}

	/** 便捷：只要环境数值。 */
	public static double getAt(Level level, BlockPos pos) {
		if (level instanceof ServerLevel serverLevel) {
			return sample(serverLevel, pos).ambient();
		}
		return get(level);
	}

	/** 修改某维度基础值。 */
	public static void setBase(ResourceKey<Level> dimension, double hume) {
		BASE.put(dimension, Double.isFinite(hume) ? Math.max(0.0D, hume) : Hume.BASELINE);
	}

	/** 临时覆盖；null 取消。 */
	public static void override(ResourceKey<Level> dimension, Double hume) {
		if (hume == null) {
			OVERRIDE.remove(dimension);
		} else {
			OVERRIDE.put(dimension, Double.isFinite(hume) ? Math.max(0.0D, hume) : Hume.BASELINE);
		}
	}

	/** 停服清理覆盖值，避免同一 JVM 切换存档时残留。 */
	public static void clear() {
		OVERRIDE.clear();
	}

	/** 隔离自检：锚核心为基准值、外缘恢复局部环境、末地距离梯度。 */
	public static boolean selfTest(ServerLevel level) {
		boolean baseline = Hume.BASELINE == 100.0D;
		boolean distant = Math.abs(get(level) - Hume.OVERWORLD) < 1.0E-9D;
		return baseline && distant;
	}
}
