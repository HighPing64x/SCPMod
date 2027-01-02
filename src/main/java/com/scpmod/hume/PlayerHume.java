package com.scpmod.hume;

import com.scpmod.ScpMod;
import com.scpmod.util.PlayerStateStore;
import com.scpmod.util.PlayerStates;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** 玩家自身休谟（默认 100），持久化并同步给客户端。 */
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
		Double value = player.getAttached(VALUE);
		return value == null ? Hume.BASELINE : value;
	}

	/** 上次同步值，避免每次都发包。 */
	private static final PlayerStateStore<double[]> LAST_SYNCED = PlayerStates.create();

	public static void set(Player player, double hume) {
		double clamped = Double.isFinite(hume) ? Math.max(0.0D, Math.min(2000.0D, hume)) : Hume.BASELINE;
		player.setAttached(VALUE, clamped);
	}

	/** 服务端调用：把权威自身/环境值推给客户端（HUD 用）。 */
	public static void sync(net.minecraft.server.level.ServerPlayer player, double own, double ambient) {
		double reference = HumeField.fogReference(player.level());
		double[] last = LAST_SYNCED.get(player.getUUID());
		if (last != null && Math.abs(last[0] - own) < 0.05D && Math.abs(last[1] - ambient) < 0.05D
				&& Math.abs(last[2] - reference) < 0.01D) {
			return;
		}
		LAST_SYNCED.put(player.getUUID(), new double[] {own, ambient, reference});
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
				new HumeSyncPayload(own, ambient, reference));
	}

	private static double clientOwn = Hume.BASELINE;
	private static double clientAmbient = Hume.BASELINE;
	private static double clientReference = Hume.BASELINE;

	public static void setClientValues(double own, double ambient, double reference) {
		clientOwn = own;
		clientAmbient = ambient;
		clientReference = reference;
	}

	public static double getClientOwn() {
		return clientOwn;
	}

	public static double getClientAmbient() {
		return clientAmbient;
	}

	/** 雾色参考基准（维度自然基础值）。 */
	public static double getClientReference() {
		return clientReference;
	}

	/** 断开服务器/切换世界时清空客户端缓存，避免把上一个世界的读数带到新世界（HUD 与雾色）。 */
	public static void resetClientValues() {
		clientOwn = Hume.BASELINE;
		clientAmbient = Hume.BASELINE;
		clientReference = Hume.BASELINE;
	}

	public static void forgetSync(java.util.UUID uuid) {
		LAST_SYNCED.remove(uuid);
	}

	public static double getOrBaseline(Player player) {
		return get(player);
	}
}
