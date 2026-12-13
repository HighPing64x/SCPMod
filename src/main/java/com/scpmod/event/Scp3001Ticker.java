package com.scpmod.event;

import com.scpmod.dimension.ModDimensions;
import com.scpmod.util.PlayerStateStore;
import com.scpmod.util.PlayerStates;
import com.scpmod.util.PlayerTicker;
import com.scpmod.util.TickedHandler;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** 红现实内的持续效果：仅存活的生存/冒险玩家受影响。 */
public final class Scp3001Ticker implements TickedHandler {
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
		Scp3001Handler.relocateIfStranded(player);
		if (!player.isAlive() || player.isSpectator() || player.isCreative()) {
			return;
		}
		Scp3001Handler.decayTick(player);
		int inside = INSIDE_TICKS.computeIfAbsent(player.getUUID(), () -> 0) + 20;
		INSIDE_TICKS.put(player.getUUID(), inside);
		Scp3001Handler.ambientTick(player, inside);
		Scp3001Handler.lowHumeEffect(player);
	}
}
