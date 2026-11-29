package com.scpmod.hume;

import com.scpmod.ScpMod;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import com.scpmod.util.PlayerStateStore;
import com.scpmod.util.PlayerStates;

import net.minecraft.world.entity.player.Player;

/** 玩家自身休谟（默认 100），持久化 + 同步到客户端（HUD 用）。 */
public final class PlayerHume {
	private PlayerHume() {
	}

	public static final AttachmentType<Double> VALUE =
			AttachmentRegistry.<Double>builder()
					.persistent(Codec.DOUBLE)
					.initializer(() -> Hume.BASELINE)
					.copyOnDeath()
					.syncWith(ByteBufCodecs.DOUBLE, AttachmentSyncPredicate.targetOnly())
					.buildAndRegister(ScpMod.id("hume"));

	public static double get(Player player) {
		return player.getAttachedOrCreate(VALUE, () -> Hume.BASELINE);
	}

	/** 上次同步的值，避免每 tick 重复推送。 */
	private static final PlayerStateStore<Double> LAST_SYNCED = PlayerStates.create();

	public static void set(Player player, double hume) {
		double clamped = Double.isFinite(hume)
				? Math.max(0.0D, Math.min(2000.0D, hume))
				: Hume.BASELINE;
		player.setAttached(VALUE, clamped);
		if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			Double last = LAST_SYNCED.get(serverPlayer.getUUID());
			// 变化超过 0.05 就强制同步一次，保证客户端 HUD 及时刷新
			if (last == null || Math.abs(last - clamped) > 0.05D) {
				LAST_SYNCED.put(serverPlayer.getUUID(), clamped);
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(serverPlayer,
						new HumeSyncPayload(clamped));
			}
		}
	}

	/** 客户端收到的休谟值（由 HumeSyncPayload 更新）。 */
	private static double clientValue = Hume.BASELINE;

	public static void setClientValue(double value) {
		clientValue = value;
	}

	public static double getClientValue() {
		return clientValue;
	}

	public static void forgetSync(java.util.UUID uuid) {
		LAST_SYNCED.remove(uuid);
	}

	/** 客户端只读（可能尚未同步）。 */
	public static double getOrBaseline(Player player) {
		Double value = player.getAttached(VALUE);
		return value == null ? Hume.BASELINE : value;
	}
}
