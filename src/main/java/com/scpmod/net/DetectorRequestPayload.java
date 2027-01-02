package com.scpmod.net;

import com.scpmod.ScpMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 客户端 → 服务端：探测面板打开期间每秒请求一次最新读数。 */
public record DetectorRequestPayload(BlockPos pos) implements CustomPacketPayload {
	public static final Identifier ID = ScpMod.id("detector_request");
	public static final StreamCodec<RegistryFriendlyByteBuf, DetectorRequestPayload> CODEC =
			CustomPacketPayload.codec(DetectorRequestPayload::write, DetectorRequestPayload::new);
	public static final Type<DetectorRequestPayload> TYPE = new Type<>(ID);

	public DetectorRequestPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readBlockPos());
	}

	public void write(RegistryFriendlyByteBuf buf) {
		buf.writeBlockPos(pos);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
