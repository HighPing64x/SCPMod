package com.scpmod.hume;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/**
 * 管理员创建的自定义休谟异常区域（单个极点）。
 *
 * <p>形状：以中心为球心。半径 ≤ minRadius 内环境休谟恒为 target；
 * minRadius ~ maxRadius 之间随径向距离线性渐变回自然值；maxRadius 之外不生效。
 * 中心是独立的方块坐标（非区块），半径单位为方块格。区域只影响一个维度。
 */
public record HumeRegion(String dimension, BlockPos center, double target, double minRadius, double maxRadius) {
	public static final Codec<HumeRegion> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("dimension").forGetter(HumeRegion::dimension),
			BlockPos.CODEC.fieldOf("center").forGetter(HumeRegion::center),
			Codec.DOUBLE.fieldOf("target").forGetter(HumeRegion::target),
			Codec.DOUBLE.fieldOf("minRadius").forGetter(HumeRegion::minRadius),
			Codec.DOUBLE.fieldOf("maxRadius").forGetter(HumeRegion::maxRadius)
	).apply(instance, HumeRegion::new));

	/** 存档被手工改动时也保持数值可用。 */
	public HumeRegion {
		if (dimension == null || dimension.isBlank()) {
			dimension = "minecraft:overworld";
		}
		if (center == null) {
			center = BlockPos.ZERO;
		}
		target = Double.isFinite(target) ? Math.max(0.0D, Math.min(2000.0D, target)) : Hume.BASELINE;
		minRadius = Double.isFinite(minRadius) ? Math.max(0.0D, minRadius) : 0.0D;
		maxRadius = Double.isFinite(maxRadius) ? Math.max(0.0D, maxRadius) : 0.0D;
	}

	public static String dimensionId(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key) {
		Identifier id = key.identifier();
		return id.toString();
	}

	public boolean matches(String dimensionId) {
		return dimension.equals(dimensionId);
	}

	/** 与采样点（方块中心）的球面距离，单位为方块格。 */
	public double distanceTo(BlockPos pos) {
		double dx = pos.getX() - center.getX();
		double dy = pos.getY() - center.getY();
		double dz = pos.getZ() - center.getZ();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** 两个区域的作用范围是否相交（同维度才可能重叠）。 */
	public boolean overlaps(HumeRegion other) {
		return dimension.equals(other.dimension) && distanceTo(other.center) < maxRadius + other.maxRadius;
	}

	/**
	 * 采样该区域在指定位置给出的环境休谟。
	 *
	 * @return 不在作用范围内时返回 {@link Double#NaN}
	 */
	public double valueAt(BlockPos pos, double natural) {
		if (maxRadius <= 0.0D) {
			return Double.NaN;
		}
		double distance = distanceTo(pos);
		if (distance >= maxRadius) {
			return Double.NaN;
		}
		if (distance <= minRadius || maxRadius <= minRadius) {
			return target;
		}
		double t = (distance - minRadius) / (maxRadius - minRadius);
		return target + (natural - target) * t;
	}

	/** 列表显示用的简短描述。 */
	public String describe() {
		return dimension + " @ " + center.toShortString()
				+ " target=" + Hume.format(target)
				+ " r=" + formatRadius(minRadius) + "~" + formatRadius(maxRadius);
	}

	private static String formatRadius(double radius) {
		return String.format(java.util.Locale.ROOT, "%.1f", radius);
	}
}
