package com.scpmod.net;

import com.scpmod.ScpMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 服务端 → 客户端：现实锚面板的内容快照（Q48）。
 *
 * <p>携带方块所在的维度 ID：客户端必须同时匹配「维度 + 坐标」才更新面板，
 * 避免主世界与下界同坐标的两个现实锚互相串状态。
 *
 * <p>{@code open}：true 表示这是一次右键打开请求（客户端当前没有该面板时才新开面板）；
 * false 表示面板已打开后的刷新/切换回执 —— 只更新已存在的面板，不会把刚按 Esc 关闭的面板重新打开。
 */
public record AnchorPanelPayload(BlockPos pos, String dimension, double ambient, double own, boolean active, boolean open)
		implements CustomPacketPayload {
	public static final Identifier ID = ScpMod.id("anchor_panel");
	public static final StreamCodec<RegistryFriendlyByteBuf, AnchorPanelPayload> CODEC =
			CustomPacketPayload.codec(AnchorPanelPayload::write, AnchorPanelPayload::new);
	public static final Type<AnchorPanelPayload> TYPE = new Type<>(ID);

	public AnchorPanelPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readBlockPos(), buf.readUtf(), buf.readDouble(), buf.readDouble(), buf.readBoolean(), buf.readBoolean());
	}

	public void write(RegistryFriendlyByteBuf buf) {
		buf.writeBlockPos(pos);
		buf.writeUtf(dimension == null ? "" : dimension);
		buf.writeDouble(ambient);
		buf.writeDouble(own);
		buf.writeBoolean(active);
		buf.writeBoolean(open);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
