package com.scpmod.block.entity;

import com.scpmod.content.ModBlockEntities;
import com.scpmod.hume.Hume;
import com.scpmod.hume.HumeField;
import com.scpmod.hume.HumeSignal;
import com.scpmod.net.DetectorPanelPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Arrays;

/**
 * 固定式休谟探测器（Q29/Q30/Q33/Q34）。
 *
 * <p>持续测量所在位置的环境休谟：每秒记录一次（保留最近 {@link #HISTORY_SIZE} 条，重启后仍在），
 * 并据 {@link HumeSignal} 计算红石/比较器输出（0~1000 → 0~15，超过固定 15）。
 * 记录只保存在方块实体里，可在面板查看，不导出到物品。
 */
public class HumeDetectorBlockEntity extends BlockEntity {
	/** 采样间隔（tick）：1 秒一次。 */
	public static final int SAMPLE_INTERVAL_TICKS = 20;
	/** 历史记录条数：最近 60 秒。 */
	public static final int HISTORY_SIZE = 60;
	/** 历史值以「千分之一休谟」的整数存档，避免 ValueOutput 没有 double 数组接口。 */
	private static final double HISTORY_SCALE = 1000.0D;

	private final double[] history = new double[HISTORY_SIZE];
	private int historyCount;
	private double lastAmbient = Hume.BASELINE;
	private int signal;
	private int ticksSinceSample = SAMPLE_INTERVAL_TICKS;

	public HumeDetectorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.HUME_DETECTOR, pos, state);
	}

	/** 当前输出强度 0~15。 */
	public int signal() {
		return signal;
	}

	/** 最近一次采样的环境休谟。 */
	public double ambient() {
		return lastAmbient;
	}

	/** 近期记录（旧 → 新）。 */
	public double[] historySnapshot() {
		return Arrays.copyOf(history, historyCount);
	}

	/** 放置/加载后立即给出第一次读数，不等满一秒。 */
	public void primeIfNeeded(ServerLevel level) {
		if (ticksSinceSample >= SAMPLE_INTERVAL_TICKS) {
			sample(level);
		}
	}

	/** 由方块 ticker 每 tick 调用（仅服务端）。 */
	public static void serverTick(Level level, BlockPos pos, BlockState state, HumeDetectorBlockEntity detector) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		detector.ticksSinceSample++;
		if (detector.ticksSinceSample < SAMPLE_INTERVAL_TICKS) {
			return;
		}
		detector.sample(serverLevel);
	}

	private void sample(ServerLevel level) {
		ticksSinceSample = 0;
		double ambient = HumeField.sample(level, worldPosition).ambient();
		int newSignal = HumeSignal.toSignal(ambient);
		boolean signalChanged = newSignal != signal;
		lastAmbient = ambient;
		signal = newSignal;
		pushHistory(ambient);
		setChanged();
		if (signalChanged) {
			BlockState state = getBlockState();
			level.updateNeighborsAt(worldPosition, state.getBlock());
			level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
		}
	}

	private void pushHistory(double value) {
		if (historyCount < HISTORY_SIZE) {
			history[historyCount++] = value;
			return;
		}
		System.arraycopy(history, 1, history, 0, HISTORY_SIZE - 1);
		history[HISTORY_SIZE - 1] = value;
	}

	/** 生成面板/刷新用的数据包（实时采样当前环境值，历史取已记录的部分）。 */
	public DetectorPanelPayload buildPayload(ServerLevel level, boolean open) {
		double ambient = HumeField.sample(level, worldPosition).ambient();
		return new DetectorPanelPayload(worldPosition, ambient, HumeSignal.toSignal(ambient), historySnapshot(), open);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putDouble("ambient", lastAmbient);
		output.putInt("signal", signal);
		output.putInt("ticks", ticksSinceSample);
		int[] encoded = new int[historyCount];
		for (int i = 0; i < historyCount; i++) {
			encoded[i] = (int) Math.round(history[i] * HISTORY_SCALE);
		}
		output.putIntArray("history", encoded);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		lastAmbient = input.getDoubleOr("ambient", Hume.BASELINE);
		signal = Math.max(0, Math.min(HumeSignal.MAX_SIGNAL, input.getIntOr("signal", 0)));
		ticksSinceSample = input.getIntOr("ticks", SAMPLE_INTERVAL_TICKS);
		int[] encoded = input.getIntArray("history").orElse(null);
		historyCount = 0;
		if (encoded != null) {
			int length = Math.min(encoded.length, HISTORY_SIZE);
			for (int i = 0; i < length; i++) {
				history[historyCount++] = encoded[i] / HISTORY_SCALE;
			}
		}
	}
}
