package com.scpmod.hume;

import com.scpmod.ScpMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 服务端 → 客户端：同步玩家自身休谟（供 HUD 显示）。 */
public record HumeSyncPayload(double value) implements CustomPacketPayload {
	public static final Identifier ID = ScpMod.id("hume_sync");
	public static final StreamCodec<RegistryFriendlyByteBuf, HumeSyncPayload> CODEC =
			CustomPacketPayload.codec(HumeSyncPayload::write, HumeSyncPayload::new);
	public static final Type<HumeSyncPayload> TYPE = new Type<>(ID);

	public HumeSyncPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readDouble());
	}

	public void write(RegistryFriendlyByteBuf buf) {
		buf.writeDouble(value);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
