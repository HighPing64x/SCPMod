package com.scpmod.hume;

/**
 * 休谟 → 红石信号映射（Q34）。
 *
 * <p>环境休谟 0~1000 线性映射到 0~15；超过 1000 固定为 15。四舍五入到最近整数。
 * 固定式探测器的红石/比较器输出都走这里。
 */
public final class HumeSignal {
	/** 满量程环境休谟。 */
	public static final double FULL_SCALE = 1000.0D;
	/** 红石最大强度。 */
	public static final int MAX_SIGNAL = 15;

	private HumeSignal() {
	}

	public static int toSignal(double ambient) {
		if (!Double.isFinite(ambient) || ambient <= 0.0D) {
			return 0;
		}
		double ratio = Math.min(1.0D, ambient / FULL_SCALE);
		return (int) Math.round(ratio * MAX_SIGNAL);
	}

	/** 隔离自检：端点、超量程、线性区间与负数。 */
	public static boolean selfTest() {
		return toSignal(0.0D) == 0
				&& toSignal(-5.0D) == 0
				&& toSignal(100.0D) == 2
				&& toSignal(500.0D) == 8
				&& toSignal(1000.0D) == 15
				&& toSignal(1500.0D) == 15
				&& toSignal(Double.NaN) == 0;
	}
}
