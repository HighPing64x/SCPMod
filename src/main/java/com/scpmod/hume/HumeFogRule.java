package com.scpmod.hume;

/**
 * 雾色偏离规则（纯计算，可被无头自检覆盖）。
 *
 * <p>参考值 {@code reference} 是维度的自然基准：主世界 100、下界 75、末地主岛 50；
 * SCP-3001 是「红实体现实」，参考值固定按正常现实基准 100，以保持满强度红移。
 * 偏离按相对比例计算（{@code (ambient - reference) / reference}，与休谟量级无关）：
 * <ul>
 *   <li>偏离在 4% 以内不染色（自然底噪的微幅波动不造成闪烁）；</li>
 *   <li>低于参考：约 4%~80% 线性增强到满强度偏红；</li>
 *   <li>高于参考：约 4%~254% 线性增强到满强度偏蓝。</li>
 * </ul>
 */
public final class HumeFogRule {
	/** 相对死区：自然波动 ±4% 内不染色。 */
	private static final double DEADZONE = 0.04D;
	/** 低侧线性区间：相对偏离 4% → 80%。 */
	private static final double LOW_SPAN = 0.76D;
	/** 高侧线性区间：相对偏离 4% → 254%。 */
	private static final double HIGH_SPAN = 2.5D;

	private HumeFogRule() {
	}

	/**
	 * @return 负值 = 偏红强度，正值 = 偏蓝强度，范围 [-1, 1]
	 */
	public static float strength(double ambient, double reference) {
		if (!Double.isFinite(ambient) || !Double.isFinite(reference) || reference <= 0.0D) {
			return 0.0F;
		}
		double deviation = (ambient - reference) / reference;
		if (deviation < -DEADZONE) {
			return (float) -Math.min(1.0D, (-deviation - DEADZONE) / LOW_SPAN);
		}
		if (deviation > DEADZONE) {
			return (float) Math.min(1.0D, (deviation - DEADZONE) / HIGH_SPAN);
		}
		return 0.0F;
	}

	/** 隔离自检：各维度自然值不染色、末地外岛强红、红现实满红、高休谟偏蓝。 */
	public static boolean selfTest() {
		boolean overworldNormal = strength(100.0D, 100.0D) == 0.0F;
		boolean endMainNormal = strength(48.8D, 50.0D) == 0.0F;
		boolean netherNormal = strength(75.0D, 75.0D) == 0.0F;
		boolean endOuterRed = strength(12.0D, 50.0D) < -0.9F;
		boolean redReality = strength(0.032D, 100.0D) < -0.99F;
		boolean highBlue = strength(350.0D, 100.0D) > 0.9F;
		boolean lowRed = strength(30.0D, 100.0D) < -0.8F;
		boolean guard = strength(Double.NaN, 100.0D) == 0.0F && strength(100.0D, 0.0D) == 0.0F;
		return overworldNormal && endMainNormal && netherNormal && endOuterRed
				&& redReality && highBlue && lowRed && guard;
	}
}
