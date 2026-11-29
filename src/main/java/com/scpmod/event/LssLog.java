package com.scpmod.event;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * LSS 控制面板里的记录。原文中斯克兰顿博士靠它留下五年多的日志，
 * 这些记录后来成为研究 SCP-3001 的基础。
 *
 * <p>右键面板按顺序播放下一条（每人对一份进度），播完循环。
 */
public final class LssLog {
	private static final Map<UUID, Integer> PROGRESS = new HashMap<>();

	/** 日志条目（按原文顺序精选）。 */
	private static final List<String> ENTRIES = List.of(
			"message.scpmod.lss.log.1",
			"message.scpmod.lss.log.2",
			"message.scpmod.lss.log.3",
			"message.scpmod.lss.log.4",
			"message.scpmod.lss.log.5",
			"message.scpmod.lss.log.6",
			"message.scpmod.lss.log.7");

	private LssLog() {
	}

	public static void forget(java.util.UUID uuid) {
		PROGRESS.remove(uuid);
	}

	/** 玩家已完整读完几轮日志。 */
	public static int cyclesCompleted(ServerPlayer player) {
		return PROGRESS.getOrDefault(player.getUUID(), 0) / ENTRIES.size();
	}

	public static void play(ServerPlayer player) {
		int index = PROGRESS.getOrDefault(player.getUUID(), 0);
		String key = ENTRIES.get(index % ENTRIES.size());
		player.sendSystemMessage(Component.literal("── LSS 记录 " + (index + 1) + " ──")
				.withStyle(ChatFormatting.GOLD));
		player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY));
		PROGRESS.put(player.getUUID(), index + 1);
	}
}
