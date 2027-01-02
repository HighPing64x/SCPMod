package com.scpmod.net;

import com.scpmod.ScpMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 服务端 → 客户端：固定式休谟探测器的读数与近期记录（Q29/Q33/Q34）。
 *
 * <p>{@code open}：true 只用于右键打开面板；每秒刷新回执为 false —— 刷新只更新已打开的
 * 同位置面板，不会在玩家按下 Esc 之后把面板重新打开（修复“Esc 有时关不掉”）。
 */
public record DetectorPanelPayload(BlockPos pos, double ambient, int signal, double[] history, boolean open)
		implements CustomPacketPayload {
	/** 接收端上限：与探测器历史上限一致（60），留余量防异常包。 */
	public static final int MAX_HISTORY = 256;

	public static final Identifier ID = ScpMod.id("detector_panel");
	public static final StreamCodec<RegistryFriendlyByteBuf, DetectorPanelPayload> CODEC =
			CustomPacketPayload.codec(DetectorPanelPayload::write, DetectorPanelPayload::new);
	public static final Type<DetectorPanelPayload> TYPE = new Type<>(ID);

	public DetectorPanelPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readBlockPos(), buf.readDouble(), buf.readVarInt(), readHistory(buf), buf.readBoolean());
	}

	private static double[] readHistory(RegistryFriendlyByteBuf buf) {
		int length = Math.max(0, Math.min(MAX_HISTORY, buf.readVarInt()));
		double[] values = new double[length];
		for (int i = 0; i < length; i++) {
			values[i] = buf.readDouble();
		}
		return values;
	}

	public void write(RegistryFriendlyByteBuf buf) {
		buf.writeBlockPos(pos);
		buf.writeDouble(ambient);
		buf.writeVarInt(signal);
		double[] values = history == null ? new double[0] : history;
		buf.writeVarInt(values.length);
		for (double value : values) {
			buf.writeDouble(value);
		}
		buf.writeBoolean(open);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
