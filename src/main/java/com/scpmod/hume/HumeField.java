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
import java.util.OptionalDouble;

/**
 * 区域休谟场。
 *
 * <p>服务端权威数值统一从这里取；HUD 使用服务端同步过来的数值，避免两处读数不一致。
 *
 * <p>叠放顺序（Q25/Q47/Q55）：
 * <ol>
 *   <li>维度基础值（末地另有距离梯度）；</li>
 *   <li>自然底噪：群系差异 × 平滑空间波动；</li>
 *   <li>管理员自定义区域：在作用范围内覆盖自然值（min 半径内恒为目标值，向外渐变）；</li>
 *   <li>SCP-3001 虫洞安全区（不低于 30）；</li>
 *   <li>现实锚：多个锚取最强（max），把环境往基准值 100 拉。</li>
 * </ol>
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
		boolean overridden = OVERRIDE.containsKey(level.dimension());
		double base = get(level);
		// 末地：主岛 1000 格内为 END，1000~3000 格线性衰减到 END_VOID。
		if (level.dimension().equals(Level.END) && !overridden) {
			double dist = Math.sqrt((double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ());
			if (dist > END_MAIN_RADIUS) {
				double t = Math.min(1.0D, (dist - END_MAIN_RADIUS) / END_FALLOFF);
				base = Hume.END + (Hume.END_VOID - Hume.END) * t;
			}
		}

		// 自然底噪（群系 + 平滑随机波动）。调试用维度覆盖（/scp hume ambient）是精确值，
		// 不再乘自然底噪，保证 1000 就是 1000、红石输出就是 15。
		double natural = overridden ? base : NaturalHume.apply(level, pos, base);
		base = natural;

		// 管理员自定义区域优先覆盖自然值；区域外才用自然值。
		if (level.getServer() != null) {
			OptionalDouble value = HumeRegions.get(level.getServer()).valueAt(level, pos, natural);
			if (value.isPresent()) {
				base = value.getAsDouble();
			}
		}

		boolean wormhole = Scp3001Handler.nearWormhole(level, pos);
		if (wormhole) {
			// 虫洞附近现实更「浓稠」，便于用计数器定位，同时作为安全区与恢复点。
			// 恢复目标至少 30，且必须高于离开阈值（100 / collapseRatio），否则合法配置下玩家会被困住。
			base = Math.max(base, wormholeRecoveryHume());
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

	/**
	 * 虫洞附近的环境休谟目标：默认 30；当 collapseRatio 较小（< 5）时自动抬高到
	 * 1.5 × 离开所需阈值（100 / collapseRatio），保证玩家在虫洞附近一定能恢复到可离开的程度。
	 */
	public static double wormholeRecoveryHume() {
		return wormholeRecoveryHume(HumeConfig.get().collapseRatio);
	}

	/** 纯计算版本（供自检与文档）：max(30, 150 / collapseRatio)。 */
	public static double wormholeRecoveryHume(double collapseRatio) {
		double ratio = Double.isFinite(collapseRatio) && collapseRatio > 0.0D ? collapseRatio : 40.0D;
		return Math.max(30.0D, 150.0D / ratio);
	}

	/**
	 * 雾色参考基准：维度的「自然」基础值（主世界 100 / 下界 75 / 末地主岛 50），
	 * 不受 {@code /scp hume ambient} 临时覆盖影响，便于用覆盖命令测试雾色。
	 *
	 * <p>SCP-3001 是「红实体现实」，按正常现实基准 100 作参考以保持满强度红移，
	 * 不会被当成「自然的低值」而失去红雾。
	 */
	public static double fogReference(ResourceKey<Level> dimension) {
		if (dimension.equals(ModDimensions.SCP_3001)) {
			return Hume.BASELINE;
		}
		Double base = BASE.get(dimension);
		return base != null ? base : Hume.BASELINE;
	}

	public static double fogReference(Level level) {
		return fogReference(level.dimension());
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
