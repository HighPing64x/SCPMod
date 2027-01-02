package com.scpmod.net;

import com.scpmod.ScpMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 客户端 → 服务端：现实锚面板上的“切换开关”按钮。 */
public record AnchorTogglePayload(BlockPos pos) implements CustomPacketPayload {
	public static final Identifier ID = ScpMod.id("anchor_toggle");
	public static final StreamCodec<RegistryFriendlyByteBuf, AnchorTogglePayload> CODEC =
			CustomPacketPayload.codec(AnchorTogglePayload::write, AnchorTogglePayload::new);
	public static final Type<AnchorTogglePayload> TYPE = new Type<>(ID);

	public AnchorTogglePayload(RegistryFriendlyByteBuf buf) {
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
