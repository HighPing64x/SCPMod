package com.scpmod.util;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

/**
 * 遍历在线玩家的工具，消除各 Handler 里重复的 for 循环 + 模式过滤。
 */
public final class PlayerTicker {
	private PlayerTicker() {
	}

	/** 全部在线玩家（含创造/旁观）。 */
	public static void forEach(MinecraftServer server, Consumer<ServerPlayer> action) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			action.accept(player);
		}
	}

	/** 跳过旁观者（大多数「影响玩家」的逻辑用这个）。 */
	public static void forEachPlaying(MinecraftServer server, Consumer<ServerPlayer> action) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator()) {
				continue;
			}
			action.accept(player);
		}
	}

	/** 只处理生存/冒险模式（休谟等会改动属性的系统用这个）。 */
	public static void forEachSurvival(MinecraftServer server, Consumer<ServerPlayer> action) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || player.isCreative()) {
				continue;
			}
			action.accept(player);
		}
	}
}
