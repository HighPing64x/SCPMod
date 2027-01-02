package com.scpmod.event;

import com.scpmod.ScpMod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * SCP-3001 三个回程虫洞**实际坐标**的持久化存储。
 *
 * <p>过去重启后按世界种子重新选址，遇到被设备占用的候选位置就跳过——重新选出的位置
 * 不保证覆盖地图上原有的虫洞，可能留下没有休谟安全区、没有悬停传送的“未登记虫洞”。
 * 现在把真正摆放过的三个坐标存进存档（红现实维度数据目录下的
 * {@code data/scpmod_scp3001_wormholes.dat}），重启时先恢复原位置，
 * 只对缺失或被占用的位置重新选址。
 */
public final class Scp3001Wormholes extends SavedData {
	public static final Codec<Scp3001Wormholes> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BlockPos.CODEC.listOf().optionalFieldOf("wormholes", List.of()).forGetter(Scp3001Wormholes::positions)
	).apply(instance, Scp3001Wormholes::new));

	public static final SavedDataType<Scp3001Wormholes> TYPE = new SavedDataType<>(
			ScpMod.id("scp3001_wormholes"), Scp3001Wormholes::new, CODEC, DataFixTypes.SAVED_DATA_MAP_DATA);

	private final List<BlockPos> positions = new ArrayList<>();

	public Scp3001Wormholes() {
	}

	private Scp3001Wormholes(List<BlockPos> loaded) {
		positions.addAll(loaded);
	}

	/** 取该红现实维度自己的虫洞坐标存储。 */
	public static Scp3001Wormholes get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public List<BlockPos> positions() {
		return List.copyOf(positions);
	}

	/** 写入最新的一组虫洞坐标；内容没变时不会标脏。 */
	public boolean setPositions(List<BlockPos> next) {
		if (positions.equals(next)) {
			return false;
		}
		positions.clear();
		positions.addAll(next);
		setDirty();
		return true;
	}

	/** 存档编解码往返自检（不写真实存档）。 */
	public static boolean selfTest() {
		try {
			List<BlockPos> source = List.of(new BlockPos(62, 1, 8), new BlockPos(-77, 1, 38), new BlockPos(-30, 1, 81));
			Scp3001Wormholes data = new Scp3001Wormholes(source);
			var ops = net.minecraft.nbt.NbtOps.INSTANCE;
			var encoded = CODEC.encodeStart(ops, data).getOrThrow();
			Scp3001Wormholes decoded = CODEC.parse(ops, encoded).getOrThrow();
			boolean roundTrip = decoded.positions().equals(source);
			boolean unchanged = !data.setPositions(List.copyOf(source)) && data.positions().equals(source);
			boolean changed = data.setPositions(source.subList(0, 2)) && data.positions().size() == 2;
			return roundTrip && unchanged && changed;
		} catch (RuntimeException exception) {
			return false;
		}
	}
}
