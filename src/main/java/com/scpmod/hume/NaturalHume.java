package com.scpmod.hume;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

/**
 * 自然休谟底噪：群系差异 + 确定性空间波动。
 *
 * <p>只在没有管理员区域覆盖的位置使用（区域优先级更高）。设计口径（Q3/Q7/Q11/Q17）：
 * 大多数群系只有微幅差异；少数群系（如蘑菇岛、深暗之域）明显偏低；
 * 随机波动只影响自然底值、平时接近基准、偶发较明显起伏，并且空间上平滑渐变（无硬边）。
 */
public final class NaturalHume {
	/** 普通噪声幅度：因子 1 ± 0.06。 */
	private static final double NOISE_AMPLITUDE = 0.06D;
	/** 偶发明显波动的额外幅度（最多 ±0.18）。 */
	private static final double SPIKE_AMPLITUDE = 0.18D;
	/** 偶发波动阈值：噪声值超过该值才触发。 */
	private static final double SPIKE_THRESHOLD = 0.80D;

	private NaturalHume() {
	}

	/** 群系乘数（只关心群系 id，便于测试与跨维度通用）。 */
	public static double biomeFactor(Holder<Biome> biome) {
		return biome.unwrapKey()
				.map(key -> biomeFactor(key.identifier().getPath()))
				.orElse(1.0D);
	}

	/**
	 * 群系差异表：多数为 1.0 附近的微调，少数明显偏离。
	 * 可按需继续追加，未列出的默认 1.0。
	 */
	public static double biomeFactor(String biomePath) {
		if (biomePath == null) {
			return 1.0D;
		}
		switch (biomePath) {
			case "mushroom_fields":
			case "mushroom_field_shore":
				return 0.82D; // 蘑菇岛：明显偏低
			case "deep_dark":
				return 0.78D; // 深暗之域：sculk 覆盖，明显偏低
			case "lush_caves":
				return 1.08D;
			case "dripstone_caves":
				return 1.04D;
			case "soul_sand_valley":
				return 0.94D;
			case "warped_forest":
				return 1.06D;
			case "crimson_forest":
				return 0.96D;
			case "basalt_deltas":
				return 1.03D;
			default:
				return categoryFactor(biomePath);
		}
	}

	/** 粗略的「海洋性 / 陆地性」分类：海洋与河流略稀薄，常见陆地略浓稠。 */
	private static double categoryFactor(String path) {
		if (path.equals("ocean") || path.endsWith("_ocean")
				|| path.equals("river") || path.endsWith("_river")) {
			return 0.96D;
		}
		if (path.contains("plains") || path.contains("forest") || path.contains("jungle")
				|| path.contains("taiga") || path.contains("desert") || path.contains("savanna")
				|| path.contains("badlands") || path.contains("swamp") || path.contains("beach")
				|| path.contains("meadow") || path.contains("grove") || path.contains("peak")
				|| path.contains("highland") || path.contains("mountain") || path.contains("hill")) {
			return 1.02D;
		}
		return 1.0D;
	}

	/**
	 * 空间波动因子（围绕 1.0，范围约 0.76 ~ 1.24）。
	 * 使用两组平滑值噪声叠加：大尺度 + 中尺度；偶发尖峰由另一组噪声平滑抬升。
	 */
	public static double factor(long seed, int x, int z) {
		double broad = valueNoise(seed * 31L + 17L, x / 220.0D, z / 220.0D);
		double medium = valueNoise(seed * 31L + 71L, x / 90.0D, z / 90.0D);
		double n = broad * 0.65D + medium * 0.35D;
		double factor = 1.0D + NOISE_AMPLITUDE * n;
		double spike = valueNoise(seed * 13L + 5L, x / 140.0D + 37.0D, z / 140.0D - 11.0D);
		if (spike > SPIKE_THRESHOLD) {
			double strength = (spike - SPIKE_THRESHOLD) / (1.0D - SPIKE_THRESHOLD); // 0..1 平滑
			// 尖峰方向必须随 n 连续变化：原先 n>=0?1:-1 在 n 穿过 0 时会瞬间翻转，
			// 造成相邻一格底噪突变（实测约 26%）。改用 tanh(n/0.08) 平滑过零。
			double direction = Math.tanh(n / 0.08D);
			factor += direction * SPIKE_AMPLITUDE * strength * strength;
		}
		return clamp(factor, 0.55D, 1.45D);
	}

	/** 把自然底噪应用到维度基础值上。 */
	public static double apply(ServerLevel level, BlockPos pos, double dimensionBase) {
		if (dimensionBase <= 0.0D) {
			return dimensionBase;
		}
		double factor = biomeFactor(level.getBiome(pos)) * factor(level.getSeed(), pos.getX(), pos.getZ());
		return clamp(dimensionBase * factor, 0.0D, 2000.0D);
	}

	/** 双线性插值的二维值噪声，返回 [-1, 1]。 */
	private static double valueNoise(long seed, double x, double z) {
		int x0 = (int) Math.floor(x);
		int z0 = (int) Math.floor(z);
		double fx = x - x0;
		double fz = z - z0;
		double sx = fx * fx * (3.0D - 2.0D * fx);
		double sz = fz * fz * (3.0D - 2.0D * fz);
		double v00 = hash(seed, x0, z0);
		double v10 = hash(seed, x0 + 1, z0);
		double v01 = hash(seed, x0, z0 + 1);
		double v11 = hash(seed, x0 + 1, z0 + 1);
		double a = v00 + (v10 - v00) * sx;
		double b = v01 + (v11 - v01) * sx;
		return (a + (b - a) * sz) * 2.0D - 1.0D;
	}

	/** 整数坐标哈希 → [0,1)；与维度种子共同决定波动形状。 */
	private static double hash(long seed, int x, int z) {
		long h = seed;
		h ^= (long) x * 0x9E3779B97F4A7C15L;
		h = Long.rotateLeft(h, 27) * 0x3C79AC492BA7B653L;
		h ^= (long) z * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 33;
		h *= 0xFF51AFD7ED558CCDL;
		h ^= h >>> 33;
		h *= 0xC4CEB9FE1A85EC53L;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	/** 隔离自检：确定性、有界、平滑（大范围相邻格差异都小，含尖峰过零点）、群系表合理。 */
	public static boolean selfTest() {
		boolean bounded = true;
		for (int i = 0; i < 4096; i++) {
			double f = factor(12345L, i * 37 - 5000, i * 53 - 7000);
			if (f < 0.55D || f > 1.45D || Double.isNaN(f)) {
				bounded = false;
				break;
			}
		}
		boolean deterministic = factor(998877L, 123, -456) == factor(998877L, 123, -456);
		boolean smooth = Math.abs(factor(4242L, 10, 20) - factor(4242L, 11, 20)) < 0.05D
				&& Math.abs(factor(4242L, 1000, 1000) - factor(4242L, 1001, 1000)) < 0.05D;
		// 跨零点/跨尖峰阈值的回归测试：扫描大范围相邻格，任何一步都不应超过 3%（实测最大约 2.1%）。
		double maxStep = 0.0D;
		for (long seed : new long[] {12345L, 4242L, 998877L, -77L}) {
			for (int z = -400; z <= 400; z += 37) {
				double previous = factor(seed, -400, z);
				for (int x = -399; x <= 400; x++) {
					double current = factor(seed, x, z);
					maxStep = Math.max(maxStep, Math.abs(current - previous));
					previous = current;
				}
				for (int x = -400; x <= 400; x += 20) {
					maxStep = Math.max(maxStep, Math.abs(factor(seed, x, z) - factor(seed, x, z + 1)));
				}
			}
		}
		boolean continuous = maxStep < 0.03D;
		boolean biomes = biomeFactor("mushroom_fields") < 0.9D
				&& biomeFactor("deep_dark") < 0.9D
				&& biomeFactor("plains") > 0.98D && biomeFactor("plains") < 1.05D
				&& biomeFactor("ocean") < 1.0D
				&& biomeFactor("unknown_biome") == 1.0D;
		return bounded && deterministic && smooth && continuous && biomes;
	}
}
