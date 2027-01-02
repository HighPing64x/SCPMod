package com.scpmod.net;

import com.scpmod.block.entity.HumeDetectorBlockEntity;
import com.scpmod.block.entity.ScrantonAnchorBlockEntity;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * 服务端网络注册与校验。
 *
 * <p>C2S 包只有「切换现实锚」与「请求探测器读数」两种，全部做距离校验（≤8 格）、
 * 维度校验（按玩家当前维度取方块实体）与类型校验，防止伪造任意坐标。
 */
public final class ServerNetworking {
	/** 允许交互的最大距离平方（8 格）。 */
	private static final double MAX_INTERACT_DISTANCE_SQ = 8.0D * 8.0D;

	private ServerNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(AnchorTogglePayload.TYPE, AnchorTogglePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DetectorRequestPayload.TYPE, DetectorRequestPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AnchorPanelPayload.TYPE, AnchorPanelPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DetectorPanelPayload.TYPE, DetectorPanelPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(AnchorTogglePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.level() instanceof ServerLevel level)) {
				return;
			}
			BlockPos pos = payload.pos();
			if (!withinReach(player, pos)) {
				return;
			}
			if (!(level.getBlockEntity(pos) instanceof ScrantonAnchorBlockEntity anchor)) {
				return;
			}
			boolean active = anchor.toggle();
			player.sendSystemMessage(Component.translatable(
					active ? "message.scpmod.anchor.on" : "message.scpmod.anchor.off"));
			level.playSound(null, pos, active ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
					SoundSource.BLOCKS, 1.0F, 1.0F);
			// 只广播给**同一维度**的在线玩家：开着同一面板的其他人会立刻看到最新状态
			// （客户端还会按「维度 + 坐标」匹配面板，open=false 不会给没打开的人弹窗）。
			// 不能发给其他维度的玩家：不同维度的同坐标可能是另一台现实锚。
			var server = level.getServer();
			if (server != null) {
				for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
					if (viewer.level().dimension().equals(level.dimension())) {
						ServerPlayNetworking.send(viewer, anchor.buildPanelPayload(viewer, false));
					}
				}
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(DetectorRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.level() instanceof ServerLevel level)) {
				return;
			}
			BlockPos pos = payload.pos();
			if (!withinReach(player, pos)) {
				return;
			}
			if (!(level.getBlockEntity(pos) instanceof HumeDetectorBlockEntity detector)) {
				return;
			}
			ServerPlayNetworking.send(player, detector.buildPayload(level, false));
		});
	}

	private static boolean withinReach(ServerPlayer player, BlockPos pos) {
		return player.distanceToSqr(Vec3.atCenterOf(pos)) <= MAX_INTERACT_DISTANCE_SQ;
	}
}
