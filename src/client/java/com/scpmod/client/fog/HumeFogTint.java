package com.scpmod.client.fog;

import com.scpmod.hume.HumeFogRule;
import com.scpmod.hume.PlayerHume;

import org.joml.Vector4f;

/**
 * 雾色随休谟偏离变化（Q26/Q28/Q31/Q32/Q37 + 后续修正）。
 *
 * <p>参考基准是维度的自然基础值（主世界 100 / 下界 75 / 末地主岛 50；SCP-3001 固定按 100 保持红雾）：
 * 低于基准 → 偏红（现实稀薄，红移）；高于基准 → 偏蓝（现实浓稠，蓝移）；
 * 偏离越大越明显（规则见 {@link HumeFogRule}），全部维度通用；只混合雾的颜色，不改动雾距/地形结构。
 * 强度在每帧内以指数逼近目标，进入/离开区域时平滑显现与消退。
 *
 * <p>颜色插值直接按强度从原色向目标色逼近（强度 1 时完全覆盖原色）。
 * 这样在 SCP-3001 这类天空/群系底色偏蓝的维度里，满强度红雾不会被混成粉红。
 */
public final class HumeFogTint {
	/** 渐变速度（每秒逼近比例）。 */
	private static final float FADE_SPEED = 2.2F;

	/** 目标色调（显示用 RGB，0~1）：深红移 / 深蓝移。 */
	private static final float[] RED = {0.60F, 0.03F, 0.02F};
	private static final float[] BLUE = {0.04F, 0.14F, 0.82F};

	private static float current;
	private static long lastNanos;

	private HumeFogTint() {
	}

	/** 每帧把当前强度平滑逼近目标强度（由服务端同步的环境休谟与参考基准决定）。 */
	public static void update() {
		float target = HumeFogRule.strength(PlayerHume.getClientAmbient(), PlayerHume.getClientReference());
		long now = System.nanoTime();
		float deltaSeconds = lastNanos == 0L ? 1.0F / 60.0F : (now - lastNanos) / 1_000_000_000.0F;
		lastNanos = now;
		if (!Float.isFinite(deltaSeconds) || deltaSeconds <= 0.0F) {
			deltaSeconds = 1.0F / 60.0F;
		}
		deltaSeconds = Math.min(deltaSeconds, 0.25F);
		float rate = 1.0F - (float) Math.exp(-deltaSeconds * FADE_SPEED);
		current += (target - current) * rate;
		if (Math.abs(target - current) < 0.0015F) {
			current = target;
		}
	}

	public static float current() {
		return current;
	}

	/** 把雾色向量按当前强度向目标色调覆盖/混合；alpha 不变。 */
	public static void apply(Vector4f color) {
		update();
		float strength = current;
		if (color == null || Math.abs(strength) < 0.002F) {
			return;
		}
		float amount = Math.min(1.0F, Math.abs(strength));
		float[] target = strength < 0.0F ? RED : BLUE;
		color.x += (target[0] - color.x) * amount;
		color.y += (target[1] - color.y) * amount;
		color.z += (target[2] - color.z) * amount;
	}

	/** 断开服务器/切换世界时复位。 */
	public static void reset() {
		current = 0.0F;
		lastNanos = 0L;
	}
}
