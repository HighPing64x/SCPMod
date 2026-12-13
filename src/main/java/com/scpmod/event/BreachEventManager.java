package com.scpmod.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

/** 收容事件停用。旧调用方可继续查询空闲状态，不会改变世界、统计或独立雕像。 */
public final class BreachEventManager {
	public enum Phase { IDLE, WARNING, BREACHED, CONTAINED }

	private BreachEventManager() {}

	public static void init() {}
	public static void tick() {}
	public static Phase phase() { return Phase.IDLE; }
	public static Identifier activeScp() { return null; }
	public static int ticksRemaining() { return 0; }
	public static int breachedSeconds() { return 0; }
	public static BlockPos origin() { return BlockPos.ZERO; }
	public static boolean start(Level level, BlockPos pos, String scpId) { return false; }
	public static boolean tryRecontain(Level level) { return false; }
	public static boolean stop() { return false; }
}
