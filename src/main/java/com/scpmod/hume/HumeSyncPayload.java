package com.scpmod.hume;

import com.scpmod.ScpMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 服务端 → 客户端：同步服务端权威的自身/环境休谟与雾色参考基准（HUD 与雾色只读这两个同步值）。
 */
public record HumeSyncPayload(double own, double ambient, double reference) implements CustomPacketPayload {
	public static final Identifier ID = ScpMod.id("hume_sync");
	public static final StreamCodec<RegistryFriendlyByteBuf, HumeSyncPayload> CODEC =
			CustomPacketPayload.codec(HumeSyncPayload::write, HumeSyncPayload::new);
	public static final Type<HumeSyncPayload> TYPE = new Type<>(ID);

	public HumeSyncPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readDouble(), buf.readDouble(), buf.readDouble());
	}

	public void write(RegistryFriendlyByteBuf buf) {
		buf.writeDouble(own);
		buf.writeDouble(ambient);
		buf.writeDouble(reference);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
