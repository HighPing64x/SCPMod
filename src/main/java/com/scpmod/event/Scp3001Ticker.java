package com.scpmod.event;

import com.scpmod.dimension.ModDimensions;
import com.scpmod.hume.PlayerHume;
import com.scpmod.util.PlayerStateStore;
import com.scpmod.util.PlayerStates;
import com.scpmod.util.PlayerTicker;
import com.scpmod.util.TickedHandler;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * SCP-3001 内的持续效果调度：物品腐坏 + 精神恶化 + 低休谟生理反应。
 *
 * <p>每 20 tick 一次。玩家离开该维度后停留计时自动清零。
 */
public final class Scp3001Ticker implements TickedHandler {
	/** 玩家在 SCP-3001 内已停留的 tick 数。 */
	private static final PlayerStateStore<Integer> INSIDE_TICKS = PlayerStates.create();

	@Override
	public String id() {
		return "scp3001_environment";
	}

	@Override
	public void tick(MinecraftServer server) {
		PlayerTicker.forEach(server, Scp3001Ticker::tickPlayer);
	}

	private static void tickPlayer(ServerPlayer player) {
		if (!player.level().dimension().equals(ModDimensions.SCP_3001)) {
			INSIDE_TICKS.remove(player.getUUID());
			return;
		}
		Scp3001Handler.decayTick(player);
		int inside = INSIDE_TICKS.computeIfAbsent(player.getUUID(), () -> 0) + 20;
		INSIDE_TICKS.put(player.getUUID(), inside);
		Scp3001Handler.ambientTick(player, inside);
		Scp3001Handler.lowHumeEffect(player, PlayerHume.get(player));
	}
}
