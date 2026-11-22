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
	/** SCP-3001 的环境休谟。 */
	public static final double SCP_3001 = 3.2D;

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

	/** 格式化显示，例如 "100.0 (正常)"。 */
	public static String format(double hume) {
		return String.format(java.util.Locale.ROOT, "%.1f (%s)", hume, grade(hume));
	}
}
