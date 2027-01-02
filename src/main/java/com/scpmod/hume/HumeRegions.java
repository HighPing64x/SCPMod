package com.scpmod.hume;

import com.scpmod.ScpMod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

/**
 * 自定义异常区域的持久化存储（存档 {@code data/scpmod_hume_regions.dat}）。
 *
 * <p>区域列表永久保存、手动删除；同一个世界只有一份。由管理员命令增删，
 * 采样时由 {@link HumeField} 读取，优先级高于自然底噪，低于现实锚修正。
 */
public final class HumeRegions extends SavedData {
	/** 区域列表编码（单项见 {@link HumeRegion#CODEC}）。 */
	public static final Codec<HumeRegions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			HumeRegion.CODEC.listOf().optionalFieldOf("regions", List.of()).forGetter(HumeRegions::regions)
	).apply(instance, HumeRegions::new));

	public static final SavedDataType<HumeRegions> TYPE = new SavedDataType<>(
			ScpMod.id("hume_regions"), HumeRegions::new, CODEC, DataFixTypes.SAVED_DATA_MAP_DATA);

	private final List<HumeRegion> regions = new ArrayList<>();

	public HumeRegions() {
	}

	private HumeRegions(List<HumeRegion> loaded) {
		for (HumeRegion region : loaded) {
			// 手工改档可能塞入无效区域：在这里丢弃。
			if (region.maxRadius() > 0.0D && region.target() >= 0.0D && region.minRadius() <= region.maxRadius()) {
				regions.add(region);
			}
		}
	}

	/** 取当前世界的区域存储（主世界数据存储下）。 */
	public static HumeRegions get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public List<HumeRegion> regions() {
		return List.copyOf(regions);
	}

	public int size() {
		return regions.size();
	}

	/**
	 * 尝试创建区域。若与同维度已有区域重叠则返回失败（不修改任何状态）。
	 *
	 * @return 成功时返回从 0 开始的索引；重叠时返回 {@code -overlapIndex - 1}
	 */
	public int add(HumeRegion region) {
		for (int i = 0; i < regions.size(); i++) {
			if (regions.get(i).overlaps(region)) {
				return -i - 1;
			}
		}
		regions.add(region);
		setDirty();
		return regions.size() - 1;
	}

	/** 按全局编号（0 开始）删除。 */
	public boolean remove(int index) {
		if (index < 0 || index >= regions.size()) {
			return false;
		}
		regions.remove(index);
		setDirty();
		return true;
	}

	/**
	 * 清除区域。
	 *
	 * @param dimensionId 为 null 时清空全部维度，否则只清该维度
	 * @return 清除数量
	 */
	public int clear(String dimensionId) {
		int before = regions.size();
		if (dimensionId == null) {
			regions.clear();
		} else {
			regions.removeIf(region -> region.matches(dimensionId));
		}
		int removed = before - regions.size();
		if (removed > 0) {
			setDirty();
		}
		return removed;
	}

	/**
	 * 查询该位置被哪个区域覆盖。
	 *
	 * @return 空表示不在任何区域内（使用自然值）；否则返回区域计算出的环境休谟
	 */
	public OptionalDouble valueAt(ServerLevel level, BlockPos pos, double natural) {
		String dimensionId = HumeRegion.dimensionId(level.dimension());
		for (HumeRegion region : regions) {
			if (!region.matches(dimensionId)) {
				continue;
			}
			double value = region.valueAt(pos, natural);
			if (!Double.isNaN(value)) {
				return OptionalDouble.of(value);
			}
		}
		return OptionalDouble.empty();
	}

	/** 隔离自检使用的纯计算版本（不依赖存档）。 */
	public static boolean selfTest() {
		HumeRegion a = new HumeRegion("minecraft:overworld", new BlockPos(0, 64, 0), 30.0D, 4.0D, 12.0D);
		HumeRegion b = new HumeRegion("minecraft:overworld", new BlockPos(10, 64, 0), 30.0D, 4.0D, 12.0D);
		HumeRegion c = new HumeRegion("minecraft:overworld", new BlockPos(100, 64, 0), 30.0D, 4.0D, 12.0D);
		HumeRegion nether = new HumeRegion("minecraft:the_nether", new BlockPos(0, 64, 0), 30.0D, 4.0D, 12.0D);
		boolean core = Math.abs(a.valueAt(new BlockPos(0, 64, 0), 100.0D) - 30.0D) < 1.0E-9D;
		boolean edge = Math.abs(a.valueAt(new BlockPos(8, 64, 0), 100.0D) - 65.0D) < 1.0E-9D;
		boolean outside = Double.isNaN(a.valueAt(new BlockPos(12, 64, 0), 100.0D));
		boolean overlap = a.overlaps(b) && !a.overlaps(c) && !a.overlaps(nether);
		HumeRegions data = new HumeRegions();
		boolean added = data.add(a) == 0;
		boolean rejected = data.add(b) == -1 && data.size() == 1;
		boolean removed = data.remove(0) && data.size() == 0;
		boolean roundTrip = roundTrip(a);
		return core && edge && outside && overlap && added && rejected && removed && roundTrip;
	}

	private static boolean roundTrip(HumeRegion region) {
		try {
			// 用 SavedData 的整体编解码器验证存档往返。
			HumeRegions source = new HumeRegions(List.of(region));
			var ops = net.minecraft.nbt.NbtOps.INSTANCE;
			var encoded = CODEC.encodeStart(ops, source).getOrThrow();
			HumeRegions decoded = CODEC.parse(ops, encoded).getOrThrow();
			return decoded.size() == 1 && decoded.regions().get(0).equals(region);
		} catch (RuntimeException exception) {
			return false;
		}
	}
}
