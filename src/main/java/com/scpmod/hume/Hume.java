package com.scpmod.hume;

/**
 * 休谟（Hume）——SCP 设定中衡量「现实强度」的标度。
 *
 * <p>基准：普通人自身与所处环境都是 **100**。数值越低，现实越稀薄、越容易被扭曲。
 * 参考：低级现实扭曲者环境 75~80 / 自身 130~150；4 级约 500；5 级 860~900；
 * SCP-3001（红实体现实）环境仅约 **3.2**（原文 0.032 以 100 为基准换算）。
 */
public final class Hume {
	/** 常态基准。 */
public static final double BASELINE = 100.0D;
	/** 主世界（基准）。 */
	public static final double OVERWORLD = 100.0D;
	/** 下界：现实稍弱。 */
	public static final double NETHER = 75.0D;
	/** 末地：现实明显偏弱。 */
	public static final double END = 50.0D;
	/** 末地外岛虚空：接近崩坏。 */
	public static final double END_VOID = 12.0D;
	/** SCP-3001 的环境休谟（原文即为 0.032）。 */
	public static final double SCP_3001 = 0.032D;

	private Hume() {
	}

	/** 把环境休谟换算成「现实稳定度」0~1（用于缩放异常强度等）。 */
	public static double stability(double hume) {
		return Math.max(0.0D, Math.min(2.0D, hume / BASELINE));
	}

	/** 正常度 0~1：1 = 完全正常，0 = 完全崩坏。 */
	public static double normality(double hume) {
		return Math.max(0.0D, Math.min(1.0D, hume / BASELINE));
	}

	/** 分级名称（用于 HUD 显示）。 */
	public static String grade(double hume) {
		if (hume < 10.0D) {
			return "崩坏";
		}
		if (hume < 50.0D) {
			return "稀薄";
		}
		if (hume < 90.0D) {
			return "微弱偏低";
		}
		if (hume <= 110.0D) {
			return "正常";
		}
		if (hume < 200.0D) {
			return "偏高";
		}
		if (hume < 500.0D) {
			return "异常强化";
		}
		return "现实扭曲者级";
	}

	/** 格式化显示：大数值保留 1 位小数，极小值（<1）保留 3 位。 */
	public static String format(double hume) {
		String number = hume < 1.0D
				? String.format(java.util.Locale.ROOT, "%.3f", hume)
				: String.format(java.util.Locale.ROOT, "%.1f", hume);
		return number + " (" + grade(hume) + ")";
	}
}
